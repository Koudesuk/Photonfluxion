package com.koudesuk.photonfluxion.client.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.analyzer.MachineSettings;
import com.koudesuk.photonfluxion.beam.BeamEnd;
import com.koudesuk.photonfluxion.blockentity.PhotonCondenserBlockEntity;
import com.koudesuk.photonfluxion.client.analyzer.AnalyzerScene;
import com.koudesuk.photonfluxion.client.analyzer.AnalyzerView;
import com.koudesuk.photonfluxion.client.analyzer.AnalyzerViewRenderer;
import com.koudesuk.photonfluxion.machine.Gimbal;
import com.koudesuk.photonfluxion.machine.MachineKind;
import com.koudesuk.photonfluxion.machine.MachineStatus;
import com.koudesuk.photonfluxion.machine.RedstoneMode;
import com.koudesuk.photonfluxion.menu.MenuValues;
import com.koudesuk.photonfluxion.menu.PhotonAnalyzerMenu;
import com.koudesuk.photonfluxion.network.AnalyzerActionPayload;
import com.koudesuk.photonfluxion.network.AnalyzerSnapshotPayload;
import com.koudesuk.photonfluxion.network.AnalyzerSnapshotPayload.Beam;
import com.koudesuk.photonfluxion.network.AnalyzerSnapshotPayload.Machine;
import com.koudesuk.photonfluxion.network.AnalyzerSnapshotPayload.Summary;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.PopupScreen;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Full-screen Photon Analyzer view on a dark gray background: the 3D view of the analyzed system on the left, the
 * numbers on the right. Left-drag turns the view, right-drag moves it, the wheel zooms, a click picks a machine or a
 * beam. A picked machine shows the rows of its own screen and every control its screen has (plus the wrench's turn).
 * Adjusting is a preview: the view shows the machine and its beams changed at once, the world only on Save. Leaving a
 * machine with unsaved changes (picking something else, Esc) asks first: save, discard or keep editing.
 */
public class PhotonAnalyzerScreen extends Screen implements MenuAccess<PhotonAnalyzerMenu> {
    private static final int BACKGROUND = 0xFF1F2124;
    private static final int VIEW_BACKGROUND = 0xFF26292D;
    private static final int PANEL_BACKGROUND = 0xFF2A2D31;
    private static final int FRAME = 0xFF3C4147;
    private static final int MUTED = 0xFF8D97A1;
    private static final int WARNING = 0xFFFF7A7A;
    private static final int PREVIEW = 0xFFFFD36A;

    private static final int MARGIN = 6;
    private static final int TOP = 22;
    private static final int BOTTOM = 16;
    private static final int ROW = 11;
    private static final int BUTTON_HEIGHT = 16;
    private static final int BUTTON_ROW = 18;
    private static final int STEP_GAP = 2;
    private static final double PICK_PIXELS = 4.0;
    private static final double CLICK_SLOP = 3.0;

    private record StepButton(Button button, int id, boolean yawAxis, float step) {}

    private final PhotonAnalyzerMenu menu;
    private final AnalyzerScene scene = new AnalyzerScene();
    private final AnalyzerView view = new AnalyzerView();
    private final List<StepButton> stepButtons = new ArrayList<>();
    private final List<Button> panelButtons = new ArrayList<>();
    /** Unsaved settings of the selected machine (null: nothing changed). */
    private @Nullable MachineSettings pending;
    /** Saved: the view keeps the new settings until a snapshot shows them for real. */
    private boolean awaitingSave;
    private @Nullable BlockPos chamber;
    private @Nullable BlockPos selectedMachine;
    private @Nullable BlockPos selectedBeam;
    private @Nullable BlockPos hoveredMachine;
    private int hoveredBeam = -1;
    private int dragButton = -1;
    private double dragDistance;
    private int panelX;
    private int panelY;
    private int panelWidth;
    private int panelHeight;
    private int scroll;
    /** How far the panel can scroll, as measured on the last frame. */
    private int maxScroll;
    private @Nullable Button resetButton;
    private @Nullable Button redstoneButton;
    private @Nullable Button turnButton;
    private @Nullable Button saveButton;
    private @Nullable Button discardButton;
    private @Nullable Button sourceButton;

    public PhotonAnalyzerScreen(PhotonAnalyzerMenu menu, Inventory inventory, Component title) {
        super(title);
        this.menu = menu;
    }

    @Override
    public PhotonAnalyzerMenu getMenu() {
        return menu;
    }

    /** Client handler of the snapshot: only the open screen of that menu takes it. */
    public static void handle(AnalyzerSnapshotPayload payload, IPayloadContext context) {
        if (Minecraft.getInstance().screen instanceof PhotonAnalyzerScreen screen && screen.menu.containerId == payload.containerId()) {
            screen.accept(payload);
        }
    }

    private void accept(AnalyzerSnapshotPayload payload) {
        if (minecraft == null || minecraft.level == null) {
            return;
        }
        scene.update(payload, minecraft.level.registryAccess());
        if (awaitingSave && !payload.preview()) {
            // the first snapshot after Save shows the machine as it now really is
            awaitingSave = false;
            scene.setPreview(null, null);
        }
        boolean newChamber = !payload.chamber().equals(chamber);
        chamber = payload.chamber();
        if (newChamber) {
            view.fit(scene.bounds(), scene.extent());
        } else {
            view.setExtent(scene.extent());
        }
        if (selectedMachine != null && scene.machine(selectedMachine) == null) {
            // the machine is gone: nothing left to save
            selectedMachine = null;
            pending = null;
            awaitingSave = false;
            scene.setPreview(null, null);
        }
        if (selectedBeam != null && scene.beamIndex(selectedBeam) < 0) {
            selectedBeam = null;
        }
    }

    // ---- layout and widgets ---------------------------------------------------------------------------------

    @Override
    protected void init() {
        panelWidth = Mth.clamp(width * 2 / 5, 168, 214);
        panelX = width - MARGIN - panelWidth;
        panelY = TOP;
        panelHeight = Math.max(20, height - TOP - BOTTOM);
        view.setViewport(MARGIN, TOP, Math.max(20, panelX - 2 * MARGIN), panelHeight);

        stepButtons.clear();
        panelButtons.clear();
        for (int axis = 0; axis < 2; axis++) {
            for (int i = 0; i < Gimbal.STEPS.length; i++) {
                int id = axis * Gimbal.STEPS.length + i;
                Button button = panelButton(Component.literal(MachineScreen.stepLabel(Gimbal.STEPS[i])), () -> press(id));
                stepButtons.add(new StepButton(button, id, axis == 0, Gimbal.STEPS[i]));
            }
        }
        resetButton = panelButton(Component.translatable("photonfluxion.gui.button.reset"), () -> press(Gimbal.BUTTON_RESET));
        redstoneButton = panelButton(Component.translatable("photonfluxion.gui.button.redstone"), () -> press(PhotonCondenserBlockEntity.BUTTON_REDSTONE));
        turnButton = panelButton(Component.translatable("photonfluxion.gui.analyzer.button.turn"), () -> press(PhotonAnalyzerMenu.TURN));
        saveButton = panelButton(Component.translatable("photonfluxion.gui.analyzer.button.save"), this::save);
        discardButton = panelButton(Component.translatable("photonfluxion.gui.analyzer.button.discard"), this::discard);
        sourceButton = panelButton(Component.translatable("photonfluxion.gui.analyzer.button.source"), this::selectBeamSource);

        int resetWidth = Math.min(80, view.width());
        addRenderableWidget(RoundedButton.create(Component.translatable("photonfluxion.gui.analyzer.button.reset_view"),
                b -> view.fit(scene.bounds(), scene.extent()), view.x() + view.width() - resetWidth, 3, resetWidth, BUTTON_HEIGHT));
    }

    private Button panelButton(Component label, Runnable action) {
        Button button = addRenderableWidget(RoundedButton.create(label, b -> action.run(), 0, 0, 40, BUTTON_HEIGHT));
        button.visible = false;
        panelButtons.add(button);
        return button;
    }

    /** Shows a panel button at content height {@code y} (already scrolled), only when it fits inside the panel. */
    private void place(Button button, int x, int y, int buttonWidth, boolean active) {
        button.setX(x);
        button.setY(y);
        button.setWidth(buttonWidth);
        button.active = active;
        button.visible = y >= panelY && y + BUTTON_HEIGHT <= panelY + panelHeight;
    }

    /** Lays {@code buttons} side by side over the panel's inner width. */
    private void placeRow(List<Button> buttons, List<Boolean> active, int left, int right, int y) {
        int count = buttons.size();
        int each = (right - left - (count - 1) * STEP_GAP) / count;
        for (int i = 0; i < count; i++) {
            place(buttons.get(i), left + i * (each + STEP_GAP), y, each, active.get(i));
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** Esc: with unsaved changes it asks first. */
    @Override
    public void onClose() {
        whenSettled(this::closeNow);
    }

    private void closeNow() {
        if (minecraft != null && minecraft.player != null) {
            minecraft.player.closeContainer();
        }
        super.onClose();
    }

    // ---- actions --------------------------------------------------------------------------------------------

    private void send(BlockPos machine, int op, MachineSettings settings) {
        ClientPacketDistributor.sendToServer(new AnalyzerActionPayload(menu.containerId, machine, op, settings));
    }

    /** One press of a control: the view shows the result at once, the server traces the beams that way. */
    private void press(int action) {
        if (selectedMachine == null) {
            return;
        }
        MachineSettings settings = scene.press(selectedMachine, action);
        if (settings != null) {
            pending = settings;
            awaitingSave = false;
            send(selectedMachine, PhotonAnalyzerMenu.PREVIEW, settings);
        }
    }

    private void save() {
        if (selectedMachine != null && pending != null) {
            send(selectedMachine, PhotonAnalyzerMenu.SAVE, pending);
            pending = null;
            awaitingSave = true;
        }
    }

    private void discard() {
        if (selectedMachine != null && pending != null) {
            send(selectedMachine, PhotonAnalyzerMenu.DISCARD, pending);
        }
        pending = null;
        awaitingSave = false;
        scene.setPreview(null, null);
    }

    /**
     * Runs {@code then} right away, or, while the selected machine has unsaved changes, after asking what to do with
     * them: Save or Discard and go on, or Keep editing (also Esc) and stay.
     */
    private void whenSettled(Runnable then) {
        Minecraft client = minecraft;
        if (pending == null || client == null) {
            then.run();
            return;
        }
        Component name = selectedMachine == null ? Component.literal("?") : blockName(selectedMachine);
        client.setScreen(new PopupScreen.Builder(this, Component.translatable("photonfluxion.gui.analyzer.unsaved.title"))
                .addMessage(Component.translatable("photonfluxion.gui.analyzer.unsaved.message", name))
                .addButton(Component.translatable("photonfluxion.gui.analyzer.button.save"), popup -> {
                    save();
                    client.setScreen(this);
                    then.run();
                })
                .addButton(Component.translatable("photonfluxion.gui.analyzer.button.discard"), popup -> {
                    discard();
                    client.setScreen(this);
                    then.run();
                })
                .addButton(Component.translatable("photonfluxion.gui.analyzer.button.keep_editing"), popup -> client.setScreen(this))
                .build());
    }

    private void selectMachine(@Nullable BlockPos pos) {
        if (pos != null && pos.equals(selectedMachine)) {
            return;
        }
        whenSettled(() -> {
            selectedMachine = pos;
            selectedBeam = null;
        });
    }

    private void selectBeam(BlockPos source) {
        whenSettled(() -> {
            selectedMachine = null;
            selectedBeam = source;
        });
    }

    private void selectBeamSource() {
        if (selectedBeam != null) {
            selectMachine(selectedBeam);
        }
    }

    private void pick(double mouseX, double mouseY) {
        int beam = scene.pickBeam(view, mouseX, mouseY, PICK_PIXELS);
        if (beam >= 0) {
            selectBeam(scene.beams().get(beam).source());
            return;
        }
        Vec3[] ray = view.ray(mouseX, mouseY);
        selectMachine(scene.pickMachine(ray[0], ray[1]));
    }

    // ---- input ----------------------------------------------------------------------------------------------

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        if (scene.ready() && view.contains(event.x(), event.y()) && (event.button() == 0 || event.button() == 1)) {
            dragButton = event.button();
            dragDistance = 0.0;
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragButton >= 0) {
            dragDistance += Math.abs(dx) + Math.abs(dy);
            if (dragButton == 0) {
                view.rotate(dx, dy);
            } else {
                view.pan(dx, dy);
            }
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (dragButton >= 0 && event.button() == dragButton) {
            if (dragButton == 0 && dragDistance < CLICK_SLOP) {
                pick(event.x(), event.y());
            }
            dragButton = -1;
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (scene.ready() && view.contains(x, y)) {
            view.zoom(scrollY, x, y);
            return true;
        }
        if (x >= panelX && x < panelX + panelWidth && y >= panelY && y < panelY + panelHeight) {
            // clamped right here: never one frame past either end
            scroll = Mth.clamp(scroll - (int) Math.round(scrollY * ROW * 2), 0, maxScroll);
            return true;
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    // ---- drawing --------------------------------------------------------------------------------------------

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        graphics.fill(0, 0, width, height, BACKGROUND);
        Component heading = chamber == null ? title : Component.translatable("photonfluxion.gui.analyzer.title", chamber.toShortString());
        graphics.text(font, heading, MARGIN, 7, MachineScreen.ACCENT, false);
        List<FormattedCharSequence> hint = font.split(Component.translatable("photonfluxion.gui.analyzer.hint"), width - 2 * MARGIN);
        if (!hint.isEmpty()) {
            graphics.text(font, hint.getFirst(), MARGIN, height - BOTTOM + 4, MUTED, false);
        }
        extractViewport(graphics, mouseX, mouseY);
        extractPanel(graphics);
    }

    private void extractViewport(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int x0 = view.x();
        int y0 = view.y();
        int x1 = x0 + view.width();
        int y1 = y0 + view.height();
        graphics.fill(x0 - 1, y0 - 1, x1 + 1, y1 + 1, FRAME);
        graphics.fill(x0, y0, x1, y1, VIEW_BACKGROUND);
        if (!scene.ready()) {
            graphics.centeredText(font, Component.translatable("photonfluxion.gui.analyzer.waiting"), (x0 + x1) / 2, (y0 + y1) / 2 - 4, MUTED);
            return;
        }
        hoveredBeam = -1;
        hoveredMachine = null;
        if (dragButton < 0 && view.contains(mouseX, mouseY)) {
            hoveredBeam = scene.pickBeam(view, mouseX, mouseY, PICK_PIXELS);
            if (hoveredBeam < 0) {
                Vec3[] ray = view.ray(mouseX, mouseY);
                hoveredMachine = scene.pickMachine(ray[0], ray[1]);
            }
        }
        ScreenRectangle scissor = graphics.peekScissorStack();
        ScreenRectangle bounds = PictureInPictureRenderState.getBounds(x0, y0, x1, y1, scissor);
        if (bounds != null) {
            int beam = selectedBeam == null ? -1 : scene.beamIndex(selectedBeam);
            graphics.submitPictureInPictureRenderState(new AnalyzerViewRenderer.State(scene, view.camera(), selectedMachine, beam,
                    hoveredBeam, x0, y0, x1, y1, scissor, bounds));
        }
    }

    private void extractPanel(GuiGraphicsExtractor graphics) {
        graphics.fill(panelX - 1, panelY - 1, panelX + panelWidth + 1, panelY + panelHeight + 1, FRAME);
        graphics.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, PANEL_BACKGROUND);
        panelButtons.forEach(button -> button.visible = false);
        int left = panelX + 5;
        int right = panelX + panelWidth - 5;
        graphics.enableScissor(panelX, panelY, panelX + panelWidth, panelY + panelHeight);
        scroll = Mth.clamp(scroll, 0, maxScroll);
        int y = panelY + 5 - scroll;
        y = extractSystem(graphics, left, right, y);
        y += 6;
        Machine machine = selectedMachine == null ? null : scene.machine(selectedMachine);
        int beam = selectedBeam == null ? -1 : scene.beamIndex(selectedBeam);
        if (machine != null) {
            y = extractMachine(graphics, machine, left, right, y);
        } else if (beam >= 0) {
            y = extractBeam(graphics, scene.beams().get(beam), left, right, y);
        } else {
            y = header(graphics, Component.translatable("photonfluxion.gui.analyzer.selection"), left, right, y);
            y = wrapped(graphics, Component.translatable("photonfluxion.gui.analyzer.select_hint"), left, right, y, MUTED);
        }
        graphics.disableScissor();
        int content = y + scroll - panelY + 5;
        maxScroll = Math.max(0, content - panelHeight);
        scroll = Mth.clamp(scroll, 0, maxScroll);
    }

    private int extractSystem(GuiGraphicsExtractor graphics, int left, int right, int y) {
        y = header(graphics, Component.translatable("photonfluxion.gui.analyzer.system"), left, right, y);
        if (!scene.ready()) {
            return y;
        }
        Summary s = scene.summary();
        MachineStatus analyzer = MachineStatus.byId(s.analyzerStatus());
        Component status = analyzer == MachineStatus.ANALYZING ? MachineStatus.byId(s.chamberStatus()).component() : analyzer.component();
        y = row(graphics, "status", status, left, right, y);
        y = row(graphics, "beams", Component.translatable("photonfluxion.gui.value.beams", s.condensedBeams(), s.weakBeams()), left, right, y);
        y = row(graphics, "power", MachineScreen.unit("photon_rate", s.input()), left, right, y);
        y = row(graphics, "collided", MachineScreen.unit("photon_rate", s.collided()), left, right, y);
        y = row(graphics, "efficiency", s.input() > 0 ? percent(100.0 * s.collided() / s.input()) : none(), left, right, y);
        y = row(graphics, "loss", s.emitted() > 0 ? loss(s.lost(), s.emitted()) : none(), left, right, y);
        y = row(graphics, "generation", MachineScreen.unit("fe_rate", s.generated()), left, right, y);
        y = row(graphics, "average", MachineScreen.unit("fe_rate", s.averageGeneration()), left, right, y);
        y = row(graphics, "stability", s.stability() < 0 ? none() : percent(s.stability() / 10.0), left, right, y);
        y = row(graphics, "energy", MachineScreen.unit("fe_stored", s.energy(), s.capacity()), left, right, y);
        if (pending != null || scene.preview()) {
            y = wrapped(graphics, Component.translatable("photonfluxion.gui.analyzer.preview_banner"), left, right, y + 2, PREVIEW);
        }
        return y;
    }

    private int extractMachine(GuiGraphicsExtractor graphics, Machine machine, int left, int right, int y) {
        BlockState state = scene.state(machine.pos());
        Component name = state == null ? Component.literal("?") : state.getBlock().getName();
        y = header(graphics, name, left, right, y);
        graphics.text(font, Component.literal(machine.pos().toShortString()), left, y, MUTED, false);
        y += ROW;
        MachineKind kind = MachineKind.values()[Mth.clamp(machine.kind(), 0, MachineKind.values().length - 1)];
        MachineScreen.Steering steering = MachineScreen.steering(kind);
        MenuValues values = values(machine, steering);
        for (MachineScreen.Row row : MachineScreen.rows(kind)) {
            y = valueRow(graphics, Component.translatable("photonfluxion.gui." + row.label()), row.value().apply(values), left, right, y);
        }
        y += 4;
        if (!machine.editable()) {
            return wrapped(graphics, Component.translatable("photonfluxion.gui.analyzer.no_permission"), left, right, y, WARNING);
        }
        if (steering != null) {
            y = extractSteering(graphics, values, steering, left, right, y);
        }
        List<Button> buttons = new ArrayList<>();
        List<Boolean> active = new ArrayList<>();
        if (steering != null && resetButton != null) {
            double yaw = values.value(steering.yaw()) / 10.0;
            double pitch = values.value(steering.pitch()) / 10.0;
            boolean redstoneDefault = steering.redstone() < 0 || values.value(steering.redstone()) == RedstoneMode.IGNORED.ordinal();
            buttons.add(resetButton);
            active.add(!(steering.limits().isDefault(yaw, pitch) && redstoneDefault));
        }
        if (kind == MachineKind.CONDENSER && redstoneButton != null) {
            buttons.add(redstoneButton);
            active.add(true);
        }
        if (machine.turnable() && turnButton != null) {
            buttons.add(turnButton);
            active.add(true);
        }
        if (buttons.isEmpty()) {
            return wrapped(graphics, Component.translatable("photonfluxion.gui.analyzer.nothing_to_adjust"), left, right, y, MUTED);
        }
        placeRow(buttons, active, left, right, y);
        y += BUTTON_ROW + 2;
        boolean changed = pending != null;
        if (changed) {
            y = wrapped(graphics, Component.translatable("photonfluxion.gui.analyzer.preview_hint"), left, right, y, PREVIEW);
        }
        if (saveButton != null && discardButton != null) {
            placeRow(List.of(saveButton, discardButton), List.of(changed, changed), left, right, y);
            y += BUTTON_ROW;
        }
        return y;
    }

    /** The machine's screen values; while it is previewed, its settings come from the copy that shows them. */
    private MenuValues values(Machine machine, MachineScreen.@Nullable Steering steering) {
        boolean previewed = (pending != null || awaitingSave) && machine.pos().equals(selectedMachine);
        if (steering == null || !previewed) {
            return machine::value;
        }
        return index -> {
            if (index == steering.yaw() || index == steering.pitch() || index == steering.redstone()) {
                Integer copy = scene.copyValue(machine.pos(), index);
                if (copy != null) {
                    return copy;
                }
            }
            return machine.value(index);
        };
    }

    /** Yaw and pitch rows of step buttons, greyed out exactly where the machine's own screen greys them out. */
    private int extractSteering(GuiGraphicsExtractor graphics, MenuValues values, MachineScreen.Steering steering, int left, int right, int y) {
        Component yawLabel = Component.translatable("photonfluxion.gui.yaw");
        Component pitchLabel = Component.translatable("photonfluxion.gui.pitch");
        int labelWidth = Math.max(font.width(yawLabel), font.width(pitchLabel)) + 4;
        int steps = Gimbal.STEPS.length;
        int stepWidth = Math.max(12, (right - left - labelWidth - (steps - 1) * STEP_GAP) / steps);
        double yaw = values.value(steering.yaw()) / 10.0;
        double pitch = values.value(steering.pitch()) / 10.0;
        for (int axis = 0; axis < 2; axis++) {
            int rowY = y + axis * BUTTON_ROW;
            graphics.text(font, axis == 0 ? yawLabel : pitchLabel, left, rowY + 4, MachineScreen.LABEL, false);
            for (StepButton step : stepButtons) {
                if (step.yawAxis() == (axis == 0)) {
                    int index = step.id() % steps;
                    boolean can = steering.limits().canStep(step.yawAxis(), step.yawAxis() ? yaw : pitch, step.step());
                    place(step.button(), left + labelWidth + index * (stepWidth + STEP_GAP), rowY, stepWidth, can);
                }
            }
        }
        return y + 2 * BUTTON_ROW;
    }

    private int extractBeam(GuiGraphicsExtractor graphics, Beam beam, int left, int right, int y) {
        y = header(graphics, Component.translatable(beam.condensed() ? "photonfluxion.gui.analyzer.beam_condensed" : "photonfluxion.gui.analyzer.beam_weak"),
                left, right, y);
        y = row(graphics, "from", blockName(beam.source()), left, right, y);
        y = row(graphics, "to", beam.target() == null ? none() : blockName(beam.target()), left, right, y);
        y = row(graphics, "emitted", MachineScreen.unit("photon_rate", beam.emitted()), left, right, y);
        y = row(graphics, "delivered", MachineScreen.unit("photon_rate", beam.delivered()), left, right, y);
        y = row(graphics, "loss", beam.emitted() > 0 ? loss(beam.emitted() - beam.delivered(), beam.emitted()) : none(), left, right, y);
        y = row(graphics, "reflections", Component.literal(Integer.toString(beam.mirrors())), left, right, y);
        BeamEnd[] ends = BeamEnd.values();
        y = row(graphics, "end", beam.end() >= 0 && beam.end() < ends.length ? ends[beam.end()].component() : none(), left, right, y);
        if (beam.collided() >= 0) {
            y = row(graphics, "beam_collided", MachineScreen.unit("photon_rate", beam.collided()), left, right, y);
        }
        y = row(graphics, "margin", beam.margin() < 0 ? none() : percent(beam.margin() / 10.0), left, right, y);
        y = wrapped(graphics, Component.translatable("photonfluxion.gui.analyzer.margin_hint"), left, right, y + 2, MUTED);
        if (sourceButton != null) {
            place(sourceButton, left, y + 2, right - left, scene.machine(beam.source()) != null);
            y += BUTTON_ROW + 2;
        }
        return y;
    }

    private Component blockName(BlockPos pos) {
        BlockState state = scene.state(pos);
        return state == null ? Component.literal(pos.toShortString()) : state.getBlock().getName();
    }

    private int header(GuiGraphicsExtractor graphics, Component text, int left, int right, int y) {
        graphics.text(font, text, left, y, MachineScreen.ACCENT, false);
        graphics.fill(left, y + 10, right, y + 11, FRAME);
        return y + 14;
    }

    private int row(GuiGraphicsExtractor graphics, String label, Component value, int left, int right, int y) {
        return valueRow(graphics, Component.translatable("photonfluxion.gui.analyzer." + label), value, left, right, y);
    }

    /** Label on the left, value on the right; a value too wide for the line goes on the next one. */
    private int valueRow(GuiGraphicsExtractor graphics, Component label, Component value, int left, int right, int y) {
        graphics.text(font, label, left, y, MachineScreen.LABEL, false);
        if (font.width(label) + font.width(value) + 6 > right - left) {
            y += ROW;
        }
        graphics.text(font, value, right - font.width(value), y, MachineScreen.VALUE, false);
        return y + ROW;
    }

    private int wrapped(GuiGraphicsExtractor graphics, Component text, int left, int right, int y, int color) {
        for (FormattedCharSequence line : font.split(text, right - left)) {
            graphics.text(font, line, left, y, color, false);
            y += ROW - 1;
        }
        return y + 2;
    }

    private static Component percent(double value) {
        return Component.translatable("photonfluxion.gui.analyzer.value.percent", String.format(Locale.ROOT, "%.1f", value));
    }

    private static Component loss(long lost, long emitted) {
        return Component.translatable("photonfluxion.gui.analyzer.value.loss", lost,
                String.format(Locale.ROOT, "%.1f", 100.0 * lost / emitted));
    }

    private static Component none() {
        return Component.translatable("photonfluxion.gui.value.none");
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        if (dragButton >= 0 || !scene.ready() || !view.contains(mouseX, mouseY)) {
            return;
        }
        List<Component> lines = new ArrayList<>();
        if (hoveredBeam >= 0 && hoveredBeam < scene.beams().size()) {
            Beam beam = scene.beams().get(hoveredBeam);
            lines.add(Component.translatable(beam.condensed() ? "photonfluxion.gui.analyzer.beam_condensed" : "photonfluxion.gui.analyzer.beam_weak")
                    .withStyle(ChatFormatting.AQUA));
            lines.add(Component.translatable("photonfluxion.gui.analyzer.tooltip.flow", beam.emitted(), beam.delivered()));
            BeamEnd[] ends = BeamEnd.values();
            if (beam.end() >= 0 && beam.end() < ends.length) {
                lines.add(ends[beam.end()].component().copy().withStyle(ChatFormatting.GRAY));
            }
        } else if (hoveredMachine != null) {
            Machine machine = scene.machine(hoveredMachine);
            lines.add(blockName(hoveredMachine).copy().withStyle(ChatFormatting.AQUA));
            if (machine != null) {
                lines.add(MachineStatus.byId(machine.value(0)).component());
            }
            lines.add(Component.literal(hoveredMachine.toShortString()).withStyle(ChatFormatting.GRAY));
        }
        if (!lines.isEmpty()) {
            graphics.setTooltipForNextFrame(font, lines, Optional.empty(), mouseX, mouseY);
        }
    }
}
