package com.koudesuk.photonfluxion.client.screen;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.analyzer.MachineSettings;
import com.koudesuk.photonfluxion.beam.BeamEnd;
import com.koudesuk.photonfluxion.blockentity.EntangledMirrorBlockEntity;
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
import com.koudesuk.photonfluxion.network.AnalyzerSnapshotPayload.Tab;
import com.koudesuk.photonfluxion.network.AnalyzerTabPayload;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.PopupScreen;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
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
 * <p>
 * What stands behind an Entangled Mirror in another dimension, or far away, has a tab of its own ({@link AnalyzerTabs}) that
 * works just like the chamber's and keeps its camera and its selection while another one is open.
 */
public class PhotonAnalyzerScreen extends Screen implements MenuAccess<PhotonAnalyzerMenu> {
    private static final int BACKGROUND = 0xFF1F2124;
    static final int VIEW_BACKGROUND = 0xFF26292D;
    private static final int PANEL_BACKGROUND = 0xFF2A2D31;
    static final int FRAME = 0xFF3C4147;
    static final int MUTED = 0xFF8D97A1;
    static final int WARNING = 0xFFFF7A7A;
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
    private final AnalyzerTabs strip = new AnalyzerTabs();
    private final Map<GlobalPos, Sheet> sheets = new HashMap<>();
    private List<Tab> tabs = List.of();
    /** The root of the open tab; null until the first snapshot. */
    private @Nullable GlobalPos open;
    private Sheet sheet = new Sheet();
    private final List<StepButton> stepButtons = new ArrayList<>();
    private final List<Button> panelButtons = new ArrayList<>();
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
    private @Nullable Button otherEndButton;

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
        tabs = payload.tabs();
        List<GlobalPos> roots = tabs.stream().map(Tab::root).toList();
        sheets.keySet().retainAll(roots);
        GlobalPos root = payload.tab().root();
        if (open == null) {
            open = root;
            sheets.put(root, sheet);
        } else if (!roots.contains(open)) {
            // the tab is gone, unsaved changes and all: the server shows the chamber's own then
            turnTo(root);
        }
        Sheet shown = sheets.computeIfAbsent(root, r -> new Sheet());
        layout();
        shown.accept(payload, minecraft.level.registryAccess());
    }

    /** One tab, as it was left: what it shows, how it is looked at and what is picked. */
    private static final class Sheet {
        private final AnalyzerScene scene = new AnalyzerScene();
        private final AnalyzerView view = new AnalyzerView();
        /** Whether the view was fitted to the machines; there may be none at first. */
        private boolean framed;
        private @Nullable BlockPos machine;
        private @Nullable BlockPos beam;
        /** Unsaved settings of the selected machine (null: nothing changed). */
        private @Nullable MachineSettings pending;
        /** Saved: the view keeps the new settings until a snapshot shows them for real. */
        private boolean awaitingSave;

        private void accept(AnalyzerSnapshotPayload payload, HolderLookup.Provider registries) {
            scene.update(payload, registries);
            if (awaitingSave && !payload.preview()) {
                // the first snapshot after Save shows the machine as it now really is
                awaitingSave = false;
                scene.setPreview(null, null);
            }
            if (framed) {
                view.setExtent(scene.extent());
            } else {
                view.fit(scene.bounds(), scene.extent());
            }
            framed = !scene.empty();
            if (machine != null && scene.machine(machine) == null) {
                // the machine is gone: nothing left to save
                machine = null;
                pending = null;
                awaitingSave = false;
                scene.setPreview(null, null);
            }
            if (beam != null && scene.beamIndex(beam) < 0) {
                beam = null;
            }
        }
    }

    // ---- tabs -----------------------------------------------------------------------------------------------

    /** Shows this tab as it was left, and lets the server know what to send. */
    private void turnTo(GlobalPos root) {
        open = root;
        sheet = sheets.computeIfAbsent(root, r -> new Sheet());
        dragButton = -1;
        scroll = 0;
        layout();
        strip.reveal();
        ClientPacketDistributor.sendToServer(new AnalyzerTabPayload(menu.containerId, root));
    }

    private int openIndex() {
        for (int i = 0; i < tabs.size(); i++) {
            if (tabs.get(i).root().equals(open)) {
                return i;
            }
        }
        return 0;
    }

    /** The open tab when it is a part of the system that is shown by itself, null for the chamber's own. */
    private @Nullable Tab openPart() {
        Tab tab = tabs.isEmpty() ? null : tabs.get(openIndex());
        return tab == null || tab.exit() == null ? null : tab;
    }

    /** Where the other half of a pair of Entangled Mirrors is: the root of its tab, and its position. */
    private record OtherEnd(GlobalPos tab, BlockPos machine) {}

    /** The other half of the pair that the machine at {@code pos} in the open tab belongs to; null when no tab shows it. */
    private @Nullable OtherEnd otherEnd(BlockPos pos) {
        Machine machine = sheet.scene.machine(pos);
        if (open == null || machine == null || machine.kind() != MachineKind.ENTANGLED_MIRROR.ordinal()) {
            return null;
        }
        GlobalPos here = GlobalPos.of(open.dimension(), pos);
        for (Tab tab : tabs) {
            if (here.equals(tab.exit())) {
                return new OtherEnd(tab.root(), tab.root().pos());
            }
            if (here.equals(tab.root()) && tab.exit() != null && tab.parent() >= 0 && tab.parent() < tabs.size()) {
                return new OtherEnd(tabs.get(tab.parent()).root(), tab.exit().pos());
            }
        }
        BlockPos twin = new BlockPos(machine.value(EntangledMirrorBlockEntity.LINK_X), machine.value(EntangledMirrorBlockEntity.LINK_Y),
                machine.value(EntangledMirrorBlockEntity.LINK_Z));
        boolean sameView = machine.value(EntangledMirrorBlockEntity.LINK) == EntangledMirrorBlockEntity.LINK_HERE && sheet.scene.machine(twin) != null;
        return sameView ? new OtherEnd(open, twin) : null;
    }

    /** From an Entangled Mirror to the other half of its pair, in whichever tab that is. */
    private void selectOtherEnd() {
        OtherEnd end = sheet.machine == null ? null : otherEnd(sheet.machine);
        if (end == null) {
            return;
        }
        whenSettled(() -> {
            if (!end.tab().equals(open)) {
                turnTo(end.tab());
            }
            sheet.machine = end.machine();
            sheet.beam = null;
        });
    }

    // ---- layout and widgets ---------------------------------------------------------------------------------

    @Override
    protected void init() {
        panelWidth = Mth.clamp(width * 2 / 5, 168, 214);
        panelX = width - MARGIN - panelWidth;
        panelY = TOP;
        panelHeight = Math.max(20, height - TOP - BOTTOM);
        layout();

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
        otherEndButton = panelButton(Component.translatable("photonfluxion.gui.analyzer.button.other_end"), this::selectOtherEnd);

        int resetWidth = Math.min(80, sheet.view.width());
        addRenderableWidget(RoundedButton.create(Component.translatable("photonfluxion.gui.analyzer.button.reset_view"),
                b -> sheet.view.fit(sheet.scene.bounds(), sheet.scene.extent()),
                sheet.view.x() + sheet.view.width() - resetWidth, 3, resetWidth, BUTTON_HEIGHT));
    }

    /** The view takes the space the panel leaves, less the row of tabs once there is one. */
    private void layout() {
        strip.set(tabs, openIndex());
        int viewWidth = Math.max(20, panelX - 2 * MARGIN);
        strip.place(MARGIN - 1, TOP - 1, viewWidth + 2);
        int row = strip.shown() ? AnalyzerTabs.HEIGHT : 0;
        int viewHeight = Math.max(20, panelHeight - row);
        // the first sheet is not in the map until the first snapshot names its tab
        Stream.concat(Stream.of(sheet), sheets.values().stream()).forEach(each -> each.view.setViewport(MARGIN, TOP + row, viewWidth, viewHeight));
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
        if (open != null) {
            ClientPacketDistributor.sendToServer(new AnalyzerActionPayload(menu.containerId, GlobalPos.of(open.dimension(), machine), op, settings));
        }
    }

    /** One press of a control: the view shows the result at once, the server traces the beams that way. */
    private void press(int action) {
        if (sheet.machine == null) {
            return;
        }
        MachineSettings settings = sheet.scene.press(sheet.machine, action);
        if (settings != null) {
            sheet.pending = settings;
            sheet.awaitingSave = false;
            send(sheet.machine, PhotonAnalyzerMenu.PREVIEW, settings);
        }
    }

    private void save() {
        if (sheet.machine != null && sheet.pending != null) {
            send(sheet.machine, PhotonAnalyzerMenu.SAVE, sheet.pending);
            sheet.pending = null;
            sheet.awaitingSave = true;
        }
    }

    private void discard() {
        if (sheet.machine != null && sheet.pending != null) {
            send(sheet.machine, PhotonAnalyzerMenu.DISCARD, sheet.pending);
        }
        sheet.pending = null;
        sheet.awaitingSave = false;
        sheet.scene.setPreview(null, null);
    }

    /**
     * Runs {@code then} right away, or, while the selected machine has unsaved changes, after asking what to do with
     * them: Save or Discard and go on, or Keep editing (also Esc) and stay.
     */
    private void whenSettled(Runnable then) {
        Minecraft client = minecraft;
        if (sheet.pending == null || client == null) {
            then.run();
            return;
        }
        Component name = sheet.machine == null ? Component.literal("?") : blockName(sheet.machine);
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
        if (pos != null && pos.equals(sheet.machine)) {
            return;
        }
        whenSettled(() -> {
            sheet.machine = pos;
            sheet.beam = null;
        });
    }

    private void selectBeam(BlockPos source) {
        whenSettled(() -> {
            sheet.machine = null;
            sheet.beam = source;
        });
    }

    private void selectBeamSource() {
        if (sheet.beam != null) {
            selectMachine(sheet.beam);
        }
    }

    private void pick(double mouseX, double mouseY) {
        int beam = sheet.scene.pickBeam(sheet.view, mouseX, mouseY, PICK_PIXELS);
        if (beam >= 0) {
            selectBeam(sheet.scene.beams().get(beam).source());
            return;
        }
        Vec3[] ray = sheet.view.ray(mouseX, mouseY);
        selectMachine(sheet.scene.pickMachine(ray[0], ray[1]));
    }

    // ---- input ----------------------------------------------------------------------------------------------

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        int tab = strip.at(event.x(), event.y());
        if (tab >= 0 && event.button() == 0) {
            GlobalPos root = tabs.get(tab).root();
            if (!root.equals(open)) {
                AbstractWidget.playButtonClickSound(Minecraft.getInstance().getSoundManager());
                whenSettled(() -> turnTo(root));
            }
            return true;
        }
        if (sheet.scene.ready() && sheet.view.contains(event.x(), event.y()) && (event.button() == 0 || event.button() == 1)) {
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
                sheet.view.rotate(dx, dy);
            } else {
                sheet.view.pan(dx, dy);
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
        if (sheet.scene.ready() && sheet.view.contains(x, y)) {
            sheet.view.zoom(scrollY, x, y);
            return true;
        }
        if (strip.scroll(x, y, scrollY)) {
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
        Component heading = tabs.isEmpty() ? title
                : Component.translatable("photonfluxion.gui.analyzer.title", tabs.getFirst().root().pos().toShortString());
        graphics.text(font, heading, MARGIN, 7, MachineScreen.ACCENT, false);
        List<FormattedCharSequence> hint = font.split(Component.translatable("photonfluxion.gui.analyzer.hint"), width - 2 * MARGIN);
        if (!hint.isEmpty()) {
            graphics.text(font, hint.getFirst(), MARGIN, height - BOTTOM + 4, MUTED, false);
        }
        extractViewport(graphics, mouseX, mouseY);
        if (strip.shown()) {
            strip.extract(graphics, font, mouseX, mouseY);
        }
        extractPanel(graphics);
    }

    private void extractViewport(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int x0 = sheet.view.x();
        int y0 = sheet.view.y();
        int x1 = x0 + sheet.view.width();
        int y1 = y0 + sheet.view.height();
        graphics.fill(x0 - 1, y0 - 1, x1 + 1, y1 + 1, FRAME);
        graphics.fill(x0, y0, x1, y1, VIEW_BACKGROUND);
        hoveredBeam = -1;
        hoveredMachine = null;
        boolean asleep = sheet.scene.ready() && sheet.scene.empty() && openPart() != null;
        if (!sheet.scene.ready() || asleep) {
            Component why = Component.translatable(asleep ? "photonfluxion.gui.analyzer.asleep" : "photonfluxion.gui.analyzer.waiting");
            graphics.centeredText(font, why, (x0 + x1) / 2, (y0 + y1) / 2 - 4, MUTED);
            return;
        }
        if (dragButton < 0 && sheet.view.contains(mouseX, mouseY)) {
            hoveredBeam = sheet.scene.pickBeam(sheet.view, mouseX, mouseY, PICK_PIXELS);
            if (hoveredBeam < 0) {
                Vec3[] ray = sheet.view.ray(mouseX, mouseY);
                hoveredMachine = sheet.scene.pickMachine(ray[0], ray[1]);
            }
        }
        ScreenRectangle scissor = graphics.peekScissorStack();
        ScreenRectangle bounds = PictureInPictureRenderState.getBounds(x0, y0, x1, y1, scissor);
        if (bounds != null) {
            int beam = sheet.beam == null ? -1 : sheet.scene.beamIndex(sheet.beam);
            graphics.submitPictureInPictureRenderState(new AnalyzerViewRenderer.State(sheet.scene, sheet.view.camera(), sheet.machine, beam,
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
        Tab part = openPart();
        y = part == null ? extractSystem(graphics, left, right, y) : extractPart(graphics, part, left, right, y);
        y += 6;
        Machine machine = sheet.machine == null ? null : sheet.scene.machine(sheet.machine);
        int beam = sheet.beam == null ? -1 : sheet.scene.beamIndex(sheet.beam);
        if (machine != null) {
            y = extractMachine(graphics, machine, left, right, y);
        } else if (beam >= 0) {
            y = extractBeam(graphics, sheet.scene.beams().get(beam), left, right, y);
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
        if (!sheet.scene.ready()) {
            return y;
        }
        Summary s = sheet.scene.summary();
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
        return previewBanner(graphics, left, right, y);
    }

    /** A tab of its own: where it is, where its light goes on, and how much comes in there. */
    private int extractPart(GuiGraphicsExtractor graphics, Tab part, int left, int right, int y) {
        y = header(graphics, Component.translatable("photonfluxion.gui.analyzer.part"), left, right, y);
        y = row(graphics, "status", MachineStatus.byId(part.status()).component(), left, right, y);
        y = row(graphics, "dimension", AnalyzerTabs.dimension(part.root()), left, right, y);
        y = row(graphics, "entrance", Component.literal(part.root().pos().toShortString()), left, right, y);
        if (part.exit() != null) {
            y = row(graphics, "exit", AnalyzerTabs.place(part.exit()), left, right, y);
        }
        Machine entrance = sheet.scene.machine(part.root().pos());
        Summary s = sheet.scene.summary();
        y = row(graphics, "power", entrance == null ? none() : MachineScreen.unit("photon_rate", entrance.value(EntangledMirrorBlockEntity.INPUT)),
                left, right, y);
        y = row(graphics, "loss", s.emitted() > 0 ? loss(s.lost(), s.emitted()) : none(), left, right, y);
        return previewBanner(graphics, left, right, y);
    }

    private int previewBanner(GuiGraphicsExtractor graphics, int left, int right, int y) {
        if (sheet.pending == null && !sheet.scene.preview()) {
            return y;
        }
        return wrapped(graphics, Component.translatable("photonfluxion.gui.analyzer.preview_banner"), left, right, y + 2, PREVIEW);
    }

    private int extractMachine(GuiGraphicsExtractor graphics, Machine machine, int left, int right, int y) {
        BlockState state = sheet.scene.state(machine.pos());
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
        if (otherEndButton != null && otherEnd(machine.pos()) != null) {
            place(otherEndButton, left, y, right - left, true);
            y += BUTTON_ROW + 2;
        }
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
        boolean changed = sheet.pending != null;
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
        boolean previewed = (sheet.pending != null || sheet.awaitingSave) && machine.pos().equals(sheet.machine);
        if (steering == null || !previewed) {
            return machine::value;
        }
        return index -> {
            if (index == steering.yaw() || index == steering.pitch() || index == steering.redstone()) {
                Integer copy = sheet.scene.copyValue(machine.pos(), index);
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
            place(sourceButton, left, y + 2, right - left, sheet.scene.machine(beam.source()) != null);
            y += BUTTON_ROW + 2;
        }
        return y;
    }

    private Component blockName(BlockPos pos) {
        BlockState state = sheet.scene.state(pos);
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
        int tab = strip.at(mouseX, mouseY);
        if (tab >= 0) {
            graphics.setTooltipForNextFrame(font, AnalyzerTabs.tooltip(tabs.get(tab)), Optional.empty(), mouseX, mouseY);
            return;
        }
        if (dragButton >= 0 || !sheet.scene.ready() || !sheet.view.contains(mouseX, mouseY)) {
            return;
        }
        List<Component> lines = new ArrayList<>();
        if (hoveredBeam >= 0 && hoveredBeam < sheet.scene.beams().size()) {
            Beam beam = sheet.scene.beams().get(hoveredBeam);
            lines.add(Component.translatable(beam.condensed() ? "photonfluxion.gui.analyzer.beam_condensed" : "photonfluxion.gui.analyzer.beam_weak")
                    .withStyle(ChatFormatting.AQUA));
            lines.add(Component.translatable("photonfluxion.gui.analyzer.tooltip.flow", beam.emitted(), beam.delivered()));
            BeamEnd[] ends = BeamEnd.values();
            if (beam.end() >= 0 && beam.end() < ends.length) {
                lines.add(ends[beam.end()].component().copy().withStyle(ChatFormatting.GRAY));
            }
        } else if (hoveredMachine != null) {
            Machine machine = sheet.scene.machine(hoveredMachine);
            lines.add(blockName(hoveredMachine).copy().withStyle(ChatFormatting.AQUA));
            if (machine != null) {
                lines.add(MachineStatus.byId(machine.value(0)).component());
            }
            lines.add(Component.literal(hoveredMachine.toShortString()).withStyle(ChatFormatting.GRAY));
            OtherEnd end = otherEnd(hoveredMachine);
            if (end != null && !end.tab().equals(open)) {
                lines.add(Component.translatable("photonfluxion.gui.analyzer.tooltip.other_end",
                        AnalyzerTabs.place(GlobalPos.of(end.tab().dimension(), end.machine()))).withStyle(ChatFormatting.LIGHT_PURPLE));
            }
        }
        if (!lines.isEmpty()) {
            graphics.setTooltipForNextFrame(font, lines, Optional.empty(), mouseX, mouseY);
        }
    }
}
