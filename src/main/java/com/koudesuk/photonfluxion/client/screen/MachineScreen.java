package com.koudesuk.photonfluxion.client.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.beam.BeamEnd;
import com.koudesuk.photonfluxion.blockentity.CollisionChamberBlockEntity;
import com.koudesuk.photonfluxion.blockentity.EntangledMirrorBlockEntity;
import com.koudesuk.photonfluxion.blockentity.HardLightProjectorBlockEntity;
import com.koudesuk.photonfluxion.blockentity.MirrorBlockEntity;
import com.koudesuk.photonfluxion.blockentity.OpticalShutterBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonCollectorBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonCondenserBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonLiquefierBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonReleaserBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonRiderBlockEntity;
import com.koudesuk.photonfluxion.item.EntangledCrystalItem;
import com.koudesuk.photonfluxion.machine.FaceMask;
import com.koudesuk.photonfluxion.machine.Gimbal;
import com.koudesuk.photonfluxion.machine.MachineKind;
import com.koudesuk.photonfluxion.machine.MachineStatus;
import com.koudesuk.photonfluxion.machine.RedstoneMode;
import com.koudesuk.photonfluxion.machine.SideConfig.Face;
import com.koudesuk.photonfluxion.menu.MachineMenu;
import com.koudesuk.photonfluxion.menu.MenuValues;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * One data-driven screen for every machine: a table of rows (label + value read from the synced menu values),
 * a tank for everything a machine stores, yaw/pitch step buttons for steerable machines, rows of action buttons for
 * everything else a machine lets the player change, and on the right the faces it takes things in through.
 * Drawn procedurally with the model palette; buttons use the mod's rounded sprite.
 */
public class MachineScreen extends AbstractContainerScreen<MachineMenu> {
    private static final int WIDTH = 232;
    private static final int TOP = 24;
    private static final int ROW = 12;
    private static final int BUTTON_ROW = 20;
    private static final int STEP_X = 44;
    private static final int STEP_WIDTH = 28;
    private static final int STEP_GAP = 2;
    private static final int TANK_WIDTH = 10;
    private static final int TANK_STEP = TANK_WIDTH + 6;
    /** The faces: how much wider they make the screen, and where each cross and its label go in there. */
    private static final int PANEL_WIDTH = 64;
    private static final int CROSS_X = 10;
    private static final int CROSS_Y = 11;
    private static final int CROSS_STEP = 56;

    static final int BORDER = 0xFF577B98;
    static final int BACKGROUND = 0xF01B3857;
    static final int ACCENT = 0xFF4AE8F2;
    static final int LABEL = 0xFFA7CBDD;
    static final int VALUE = 0xFFDEE8EF;
    static final int TANK_EMPTY = 0xFF3A4048;
    static final int TANK_FILL = 0xFF3FCF5C;
    static final int TANK_SHINE = 0xFF8AF0A0;
    static final int LIQUID_FILL = 0xFFF7C933;
    static final int LIQUID_SHINE = 0xFFFFF0A6;

    record Row(String label, Function<MenuValues, Component> value) {}

    /** What a machine holds, shown as a tank; {@code details} are the extra tooltip lines. */
    private record Tank(String name, String unit, int fill, int shine, int amount, int capacity, Function<MenuValues, List<Component>> details) {
        static Tank energy(int amount, int capacity, Function<MenuValues, List<Component>> details) {
            return new Tank("energy", "fe_stored", TANK_FILL, TANK_SHINE, amount, capacity, details);
        }

        static Tank liquid(int amount, int capacity) {
            return new Tank("liquid", "mb_stored", LIQUID_FILL, LIQUID_SHINE, amount, capacity, m -> List.of());
        }
    }

    /**
     * The faces that take one thing in, laid out like those of the Photon Activator: the {@link FaceMask} among the menu
     * values, the first of its buttons, and what an open face does. The front, in the middle, never takes anything.
     */
    private record Cross(String label, int faces, int firstButton, int color, String use) {}

    /** A button of the machine's own: its menu button id, and when pressing it would change anything. */
    private record Action(Component label, int id, Predicate<MenuValues> enabled) {}

    /** One line of equally wide action buttons behind a label. */
    private record ActionRow(String label, List<Action> actions) {}

    /**
     * Menu value indices of a steerable machine and the limits its gimbal enforces on the server. {@code redstone} is
     * the redstone mode (-1: none); {@code yawStep}/{@code pitchStep} are the Mirror's redstone steps (-1: none).
     */
    record Steering(int yaw, int pitch, Gimbal.Limits limits, int redstone, int yawStep, int pitchStep) {}

    /** Whether a step button can make its whole step from {@code current}, exactly as the server would. */
    @FunctionalInterface
    interface StepCheck {
        boolean canStep(double current, double step);
    }

    /**
     * One row of {@link Gimbal#STEPS} buttons: its label, the x10 menu value it changes, the id of its first button and
     * its range. A {@code header} line, if any, is drawn above it.
     */
    private record Axis(@Nullable String header, String label, int value, int firstButton, StepCheck check) {}

    private record StepButton(Button button, Axis axis, float step) {}

    private record ActionButton(Button button, Action action) {}

    private record FaceButton(Button button, Cross cross, Face face) {}

    private final List<Row> rows;
    /** From the right edge of the rows to the left. */
    private final List<Tank> tanks;
    private final List<Cross> crosses;
    /** Width of everything but the faces. */
    private final int rowsWidth;
    private final @Nullable Steering steering;
    private final List<Axis> axes;
    private final List<ActionRow> actionRows;
    private final List<StepButton> stepButtons = new ArrayList<>();
    private final List<ActionButton> actionButtons = new ArrayList<>();
    private final List<FaceButton> faceButtons = new ArrayList<>();
    private @Nullable Button resetButton;

    public MachineScreen(MachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, rowsWidth(menu.kind()) + (crosses(menu.kind()).isEmpty() ? 0 : PANEL_WIDTH), height(menu.kind()));
        this.rows = rows(menu.kind());
        this.tanks = tanks(menu.kind());
        this.crosses = crosses(menu.kind());
        this.rowsWidth = rowsWidth(menu.kind());
        this.steering = steering(menu.kind());
        this.axes = axes(steering);
        this.actionRows = actionRows(menu.kind());
    }

    static @Nullable Steering steering(MachineKind kind) {
        return switch (kind) {
            case CONDENSER -> new Steering(PhotonCondenserBlockEntity.YAW_X10, PhotonCondenserBlockEntity.PITCH_X10,
                    PhotonCondenserBlockEntity.LIMITS, PhotonCondenserBlockEntity.REDSTONE, -1, -1);
            case MIRROR, ENTANGLED_MIRROR -> new Steering(MirrorBlockEntity.YAW_X10, MirrorBlockEntity.PITCH_X10, MirrorBlockEntity.LIMITS, -1,
                    MirrorBlockEntity.YAW_STEP_X10, MirrorBlockEntity.PITCH_STEP_X10);
            case SHUTTER -> new Steering(OpticalShutterBlockEntity.YAW_X10, OpticalShutterBlockEntity.PITCH_X10, OpticalShutterBlockEntity.LIMITS, -1, -1, -1);
            default -> null;
        };
    }

    /** The button rows: yaw and pitch, then the Mirror's redstone steps under their own header. */
    private static List<Axis> axes(@Nullable Steering steering) {
        if (steering == null) {
            return List.of();
        }
        List<Axis> axes = new ArrayList<>(List.of(
                new Axis(null, "yaw", steering.yaw(), 0, (current, step) -> steering.limits().canStep(true, current, step)),
                new Axis(null, "pitch", steering.pitch(), Gimbal.STEPS.length,
                        (current, step) -> steering.limits().canStep(false, current, step))));
        if (steering.yawStep() >= 0) {
            axes.add(new Axis("redstone_step", "yaw", steering.yawStep(), MirrorBlockEntity.BUTTON_YAW_STEP, MirrorBlockEntity::canStepRedstone));
            axes.add(new Axis(null, "pitch", steering.pitchStep(), MirrorBlockEntity.BUTTON_PITCH_STEP, MirrorBlockEntity::canStepRedstone));
        }
        return axes;
    }

    /** Button area: a gap, each axis (and its header), then the Reset row; nothing for machines that do not steer. */
    private static int buttonsHeight(List<Axis> axes) {
        if (axes.isEmpty()) {
            return 0;
        }
        int height = 4 + BUTTON_ROW;
        for (Axis axis : axes) {
            height += BUTTON_ROW + (axis.header() != null ? ROW : 0);
        }
        return height;
    }

    private static int height(MachineKind kind) {
        List<ActionRow> actions = actionRows(kind);
        int rows = rows(kind).size() * ROW + buttonsHeight(axes(steering(kind))) + (actions.isEmpty() ? 0 : 4 + actions.size() * BUTTON_ROW);
        return TOP + Math.max(rows, crosses(kind).size() * CROSS_STEP) + 8;
    }

    /** Next to the faces the rows are only as wide as their longest text. */
    private static int rowsWidth(MachineKind kind) {
        return kind == MachineKind.PROJECTOR ? 212 : WIDTH;
    }

    /** Top of the action buttons, below everything else. */
    private int actionsY() {
        return TOP + rows.size() * ROW + buttonsHeight(axes) + 4;
    }

    @Override
    protected void init() {
        super.init();
        initActions();
        initFaces();
        stepButtons.clear();
        resetButton = null;
        if (axes.isEmpty()) {
            updateButtons();
            return;
        }
        int y = topPos + TOP + rows.size() * ROW + 4;
        for (Axis axis : axes) {
            if (axis.header() != null) {
                y += ROW;
            }
            for (int step = 0; step < Gimbal.STEPS.length; step++) {
                int id = axis.firstButton() + step;
                int x = leftPos + STEP_X + step * (STEP_WIDTH + STEP_GAP);
                Button button = addRenderableWidget(RoundedButton.create(Component.literal(stepLabel(Gimbal.STEPS[step])), b -> press(id),
                        x, y, STEP_WIDTH, 16));
                stepButtons.add(new StepButton(button, axis, Gimbal.STEPS[step]));
            }
            y += BUTTON_ROW;
        }
        int last = y;
        resetButton = addRenderableWidget(RoundedButton.create(Component.translatable("photonfluxion.gui.button.reset"),
                b -> press(Gimbal.BUTTON_RESET), leftPos + 8, last, 64, 16));
        Action besideReset = besideReset(menu.kind());
        if (besideReset != null) {
            Button button = addRenderableWidget(RoundedButton.create(besideReset.label(), b -> press(besideReset.id()),
                    leftPos + 78, last, rowsWidth - 86, 16));
            actionButtons.add(new ActionButton(button, besideReset));
        }
        updateButtons();
    }

    private void initActions() {
        actionButtons.clear();
        int y = topPos + actionsY();
        for (ActionRow row : actionRows) {
            int count = row.actions().size();
            int left = Math.max(STEP_X, 12 + font.width(Component.translatable("photonfluxion.gui." + row.label())));
            int width = (rowsWidth - 8 - left - (count - 1) * STEP_GAP) / count;
            for (int i = 0; i < count; i++) {
                Action action = row.actions().get(i);
                Button button = addRenderableWidget(RoundedButton.create(action.label(), b -> press(action.id()),
                        leftPos + left + i * (width + STEP_GAP), y, width, 16));
                actionButtons.add(new ActionButton(button, action));
            }
            y += BUTTON_ROW;
        }
    }

    private void initFaces() {
        faceButtons.clear();
        int y = topPos + TOP + CROSS_Y;
        for (Cross cross : crosses) {
            for (Face face : Face.ALL) {
                Button button = addRenderableWidget(SideButton.create(
                        b -> press(PhotonActivatorScreen.faceId(face, cross.firstButton(), cross.firstButton() + FaceMask.CLEAR)),
                        () -> face == Face.FRONT ? PhotonLiquefierScreen.LOCKED : takes(cross, face) ? cross.color() : PhotonActivatorScreen.NONE,
                        leftPos + rowsWidth + CROSS_X + PhotonActivatorScreen.column(face) * PhotonActivatorScreen.CELL_STEP,
                        y + PhotonActivatorScreen.row(face) * PhotonActivatorScreen.CELL_STEP,
                        PhotonActivatorScreen.CELL, PhotonActivatorScreen.CELL));
                faceButtons.add(new FaceButton(button, cross, face));
            }
            y += CROSS_STEP;
        }
    }

    private boolean takes(Cross cross, Face face) {
        return FaceMask.has(menu.value(cross.faces()), face);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        updateButtons();
    }

    /**
     * Buttons that cannot do their full job are disabled (drawn dark, not clickable): steps that would go past
     * a limit, Reset when everything is already at its default, and actions that would change nothing.
     */
    private void updateButtons() {
        for (ActionButton action : actionButtons) {
            action.button().active = action.action().enabled().test(menu);
        }
        if (steering == null) {
            return;
        }
        for (StepButton step : stepButtons) {
            step.button().active = step.axis().check().canStep(menu.value(step.axis().value()) / 10.0, step.step());
        }
        if (resetButton != null) {
            double yaw = menu.value(steering.yaw()) / 10.0;
            double pitch = menu.value(steering.pitch()) / 10.0;
            boolean redstoneDefault = steering.redstone() < 0 || menu.value(steering.redstone()) == RedstoneMode.IGNORED.ordinal();
            boolean stepsDefault = steering.yawStep() < 0
                    || menu.value(steering.yawStep()) == 0 && menu.value(steering.pitchStep()) == 0;
            resetButton.active = !(steering.limits().isDefault(yaw, pitch) && redstoneDefault && stepsDefault);
        }
    }

    static String stepLabel(float step) {
        return step == Math.rint(step)
                ? String.format(Locale.ROOT, "%+d", (int) step)
                : String.format(Locale.ROOT, "%+.1f", step);
    }

    private void press(int id) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        int x = leftPos;
        int y = topPos;
        graphics.fill(x, y, x + imageWidth, y + imageHeight, BORDER);
        graphics.fill(x + 1, y + 1, x + imageWidth - 1, y + imageHeight - 1, BACKGROUND);
        graphics.fill(x + 6, y + 18, x + imageWidth - 6, y + 19, ACCENT);
        if (!crosses.isEmpty()) {
            graphics.fill(x + rowsWidth - 2, y + 22, x + rowsWidth - 1, y + imageHeight - 6, BORDER);
        }
        for (int i = 0; i < tanks.size(); i++) {
            extractTank(graphics, tanks.get(i), tankX(i));
        }
    }

    /** Vertical tank: gray when empty, filling up with its colour towards the capacity; quarter marks on the side. */
    private void extractTank(GuiGraphicsExtractor graphics, Tank tank, int x0) {
        int y0 = tankY();
        int x1 = x0 + TANK_WIDTH;
        int y1 = y0 + tankHeight();
        graphics.fill(x0 - 1, y0 - 1, x1 + 1, y1 + 1, BORDER);
        graphics.fill(x0, y0, x1, y1, TANK_EMPTY);
        int amount = menu.value(tank.amount());
        int capacity = menu.value(tank.capacity());
        int filled = capacity <= 0 ? 0 : (int) Math.round((double) tankHeight() * Math.clamp(amount, 0, capacity) / capacity);
        if (filled > 0) {
            graphics.fill(x0, y1 - filled, x1, y1, tank.fill());
            graphics.fill(x0 + 1, y1 - filled, x0 + 2, y1, tank.shine());
        }
        for (int quarter = 1; quarter < 4; quarter++) {
            int markY = y1 - tankHeight() * quarter / 4;
            graphics.fill(x1 - 3, markY, x1, markY + 1, BORDER);
        }
    }

    private int tankX(int index) {
        return leftPos + rowsWidth - 8 - TANK_WIDTH - index * TANK_STEP;
    }

    private int tankY() {
        return topPos + TOP;
    }

    private int tankHeight() {
        return rows.size() * ROW - 3;
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractTooltip(graphics, mouseX, mouseY);
        for (int i = 0; i < tanks.size(); i++) {
            if (mouseX >= tankX(i) - 1 && mouseX < tankX(i) + TANK_WIDTH + 1
                    && mouseY >= tankY() - 1 && mouseY < tankY() + tankHeight() + 1) {
                graphics.setTooltipForNextFrame(font, tankTooltip(tanks.get(i)), Optional.empty(), mouseX, mouseY);
            }
        }
        for (FaceButton button : faceButtons) {
            if (button.button().isHovered()) {
                graphics.setTooltipForNextFrame(font, faceTooltip(button.cross(), button.face()), Optional.empty(), mouseX, mouseY);
            }
        }
    }

    private List<Component> faceTooltip(Cross cross, Face face) {
        if (face == Face.FRONT) {
            return List.of(Component.translatable("photonfluxion.gui.port.input_locked", Component.translatable("photonfluxion.gui.port.projector_front")));
        }
        return List.of(
                Component.translatable("photonfluxion.gui.port.input", face.component(),
                        Component.translatable(takes(cross, face) ? "options.on" : "options.off")),
                Component.translatable("photonfluxion.gui.port." + cross.use()).withStyle(ChatFormatting.GRAY),
                Component.translatable("photonfluxion.gui.side.click").withStyle(ChatFormatting.GRAY));
    }

    private List<Component> tankTooltip(Tank tank) {
        int amount = menu.value(tank.amount());
        int capacity = menu.value(tank.capacity());
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("photonfluxion.gui." + tank.name()).withStyle(ChatFormatting.AQUA));
        lines.add(unit(tank.unit(), amount, capacity));
        lines.add(Component.translatable("photonfluxion.gui.tank.percent",
                String.format(Locale.ROOT, "%.1f", capacity <= 0 ? 0.0 : 100.0 * amount / capacity)).withStyle(ChatFormatting.GRAY));
        tank.details().apply(menu).forEach(line -> lines.add(line.copy().withStyle(ChatFormatting.GRAY)));
        return lines;
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.text(font, title, 8, 7, ACCENT, false);
        int valueRight = rowsWidth - 8 - tanks.size() * TANK_STEP;
        int y = TOP;
        for (Row row : rows) {
            graphics.text(font, Component.translatable("photonfluxion.gui." + row.label()), 8, y, LABEL, false);
            Component value = row.value().apply(menu);
            graphics.text(font, value, valueRight - font.width(value), y, VALUE, false);
            y += ROW;
        }
        int buttons = TOP + rows.size() * ROW + 4;
        for (Axis axis : axes) {
            if (axis.header() != null) {
                graphics.text(font, Component.translatable("photonfluxion.gui." + axis.header()), 8, buttons + 2, ACCENT, false);
                buttons += ROW;
            }
            graphics.text(font, Component.translatable("photonfluxion.gui." + axis.label()), 8, buttons + 4, LABEL, false);
            buttons += BUTTON_ROW;
        }
        int actions = actionsY();
        for (ActionRow row : actionRows) {
            graphics.text(font, Component.translatable("photonfluxion.gui." + row.label()), 8, actions + 4, LABEL, false);
            actions += BUTTON_ROW;
        }
        for (int i = 0; i < crosses.size(); i++) {
            graphics.text(font, Component.translatable("photonfluxion.gui.port." + crosses.get(i).label()), rowsWidth + 3, TOP + i * CROSS_STEP, LABEL, false);
        }
    }

    // ---- per machine tables ---------------------------------------------------------------------------------

    private static List<Tank> tanks(MachineKind kind) {
        return switch (kind) {
            case CONDENSER -> List.of(Tank.energy(PhotonCondenserBlockEntity.ENERGY, PhotonCondenserBlockEntity.ENERGY_CAPACITY, m -> List.of(
                    Component.translatable("photonfluxion.gui.tank.condenser_use", m.value(PhotonCondenserBlockEntity.ENERGY_USE)),
                    Component.translatable(m.value(PhotonCondenserBlockEntity.POWERED) == 1
                            ? "photonfluxion.gui.value.powered" : "photonfluxion.gui.value.unpowered", m.value(PhotonCondenserBlockEntity.RANGE)))));
            case CHAMBER -> List.of(Tank.energy(CollisionChamberBlockEntity.ENERGY, CollisionChamberBlockEntity.ENERGY_CAPACITY, m -> List.of(
                    Component.translatable("photonfluxion.gui.tank.chamber_generation", m.value(CollisionChamberBlockEntity.GENERATED)),
                    chamberOutput(m.value(CollisionChamberBlockEntity.MAX_OUTPUT)))));
            case PROJECTOR -> List.of(
                    Tank.energy(HardLightProjectorBlockEntity.ENERGY, HardLightProjectorBlockEntity.ENERGY_CAPACITY, m -> List.of()),
                    Tank.liquid(HardLightProjectorBlockEntity.LIQUID, HardLightProjectorBlockEntity.LIQUID_CAPACITY));
            default -> List.of();
        };
    }

    private static List<Cross> crosses(MachineKind kind) {
        return switch (kind) {
            case PROJECTOR -> List.of(
                    new Cross("liquid_title", HardLightProjectorBlockEntity.LIQUID_FACES, HardLightProjectorBlockEntity.BUTTON_LIQUID,
                            PhotonActivatorScreen.INPUT, "input_liquid"),
                    new Cross("energy_title", HardLightProjectorBlockEntity.ENERGY_FACES, HardLightProjectorBlockEntity.BUTTON_ENERGY,
                            TANK_FILL, "input_energy"));
            default -> List.of();
        };
    }

    /** The wide button next to Reset. */
    private static @Nullable Action besideReset(MachineKind kind) {
        return switch (kind) {
            case CONDENSER -> new Action(Component.translatable("photonfluxion.gui.button.redstone"), PhotonCondenserBlockEntity.BUTTON_REDSTONE, m -> true);
            case SHUTTER -> new Action(Component.translatable("photonfluxion.gui.button.align"), OpticalShutterBlockEntity.BUTTON_ALIGN,
                    m -> m.value(OpticalShutterBlockEntity.BEAMS) > 0);
            default -> null;
        };
    }

    private static List<ActionRow> actionRows(MachineKind kind) {
        return switch (kind) {
            case RELEASER -> List.of(new ActionRow("output", releaserSteps()), redstoneMode(PhotonReleaserBlockEntity.BUTTON_REDSTONE));
            case PROJECTOR -> List.of(redstoneMode(HardLightProjectorBlockEntity.BUTTON_REDSTONE));
            default -> List.of();
        };
    }

    private static ActionRow redstoneMode(int button) {
        return new ActionRow("redstone", List.of(new Action(Component.translatable("photonfluxion.gui.button.redstone"), button, m -> true)));
    }

    /** The Releaser's output steps, greyed out once the output is at the end they lead to. */
    private static List<Action> releaserSteps() {
        List<Action> actions = new ArrayList<>();
        for (int id = 0; id < PhotonReleaserBlockEntity.STEPS.length; id++) {
            int step = PhotonReleaserBlockEntity.STEPS[id];
            String label = step % 1_000 == 0 ? String.format(Locale.ROOT, "%+dk", step / 1_000) : String.format(Locale.ROOT, "%+d", step);
            actions.add(new Action(Component.literal(label), id, m -> step < 0
                    ? m.value(PhotonReleaserBlockEntity.SETTING) > 0
                    : m.value(PhotonReleaserBlockEntity.SETTING) < m.value(PhotonReleaserBlockEntity.MAX_SETTING)));
        }
        return actions;
    }

    /** The config's no-limit default (Integer.MAX_VALUE) reads as words, not as 2147483647. */
    private static Component chamberOutput(int maxOutput) {
        return maxOutput == Integer.MAX_VALUE
                ? Component.translatable("photonfluxion.gui.tank.chamber_output_unlimited")
                : Component.translatable("photonfluxion.gui.tank.chamber_output", maxOutput);
    }

    static List<Row> rows(MachineKind kind) {
        return switch (kind) {
            case COLLECTOR -> List.of(
                    status(PhotonCollectorBlockEntity.STATUS),
                    new Row("sources", m -> m.value(PhotonCollectorBlockEntity.SHARED) == 1
                            ? Component.translatable("photonfluxion.gui.value.shared", m.value(PhotonCollectorBlockEntity.SOURCES))
                            : number(m.value(PhotonCollectorBlockEntity.SOURCES))),
                    new Row("rate", m -> unit("photon_rate", tenths(m.value(PhotonCollectorBlockEntity.RATE_X10)))),
                    new Row("buffer", m -> unit("photons_stored", m.value(PhotonCollectorBlockEntity.BUFFER), m.value(PhotonCollectorBlockEntity.CAPACITY))),
                    new Row("output", m -> unit("photon_rate", m.value(PhotonCollectorBlockEntity.OUTPUT))),
                    beam(PhotonCollectorBlockEntity.BEAM_END));
            case CONDENSER -> List.of(
                    status(PhotonCondenserBlockEntity.STATUS),
                    new Row("input", m -> Component.translatable("photonfluxion.gui.value.input",
                            m.value(PhotonCondenserBlockEntity.INPUT), m.value(PhotonCondenserBlockEntity.INPUT_BEAMS))),
                    new Row("output", m -> unit("photon_rate", m.value(PhotonCondenserBlockEntity.OUTPUT))),
                    new Row("range", m -> Component.translatable(m.value(PhotonCondenserBlockEntity.POWERED) == 1
                            ? "photonfluxion.gui.value.powered" : "photonfluxion.gui.value.unpowered", m.value(PhotonCondenserBlockEntity.RANGE))),
                    new Row("yaw", m -> unit("degrees", tenths(m.value(PhotonCondenserBlockEntity.YAW_X10)))),
                    new Row("pitch", m -> unit("degrees", tenths(m.value(PhotonCondenserBlockEntity.PITCH_X10)))),
                    new Row("redstone", m -> RedstoneMode.byId(m.value(PhotonCondenserBlockEntity.REDSTONE)).component()),
                    beam(PhotonCondenserBlockEntity.BEAM_END));
            case MIRROR -> mirrorRows(new Row("reflections", m -> number(m.value(MirrorBlockEntity.REFLECTIONS))));
            case ENTANGLED_MIRROR -> mirrorRows(
                    new Row("entangled_with", MachineScreen::otherMirror),
                    new Row("entangled_flux", m -> Component.translatable("photonfluxion.gui.value.entangled_flux",
                            m.value(EntangledMirrorBlockEntity.INPUT), m.value(EntangledMirrorBlockEntity.OUTPUT))));
            case CHAMBER -> List.of(
                    status(CollisionChamberBlockEntity.STATUS),
                    new Row("beams", m -> Component.translatable("photonfluxion.gui.value.beams",
                            m.value(CollisionChamberBlockEntity.CONDENSED_BEAMS), m.value(CollisionChamberBlockEntity.WEAK_BEAMS))),
                    new Row("input", m -> unit("photon_rate", m.value(CollisionChamberBlockEntity.INPUT))),
                    new Row("collided", m -> unit("photon_rate", m.value(CollisionChamberBlockEntity.COLLIDED))),
                    new Row("generation", m -> unit("fe_rate", m.value(CollisionChamberBlockEntity.GENERATED))));
            // shown by its own screen (PhotonLiquefierScreen) and by the Photon Analyzer
            case LIQUEFIER -> List.of(
                    status(PhotonLiquefierBlockEntity.STATUS),
                    new Row("mode", m -> PhotonLiquefierBlockEntity.modeComponent(m.value(PhotonLiquefierBlockEntity.RESTORING) == 1)),
                    new Row("input", m -> Component.translatable("photonfluxion.gui.value.input",
                            m.value(PhotonLiquefierBlockEntity.INPUT), m.value(PhotonLiquefierBlockEntity.INPUT_BEAMS))),
                    new Row("output", m -> m.value(PhotonLiquefierBlockEntity.RESTORING) == 1
                            ? unit("photon_rate", m.value(PhotonLiquefierBlockEntity.RATE))
                            : unit("mb_rate", tenths(m.value(PhotonLiquefierBlockEntity.RATE)))),
                    new Row("liquid", m -> unit("mb_stored", m.value(PhotonLiquefierBlockEntity.LIQUID), m.value(PhotonLiquefierBlockEntity.LIQUID_CAPACITY))),
                    new Row("releasers", m -> number(m.value(PhotonLiquefierBlockEntity.RELEASERS))));
            case RELEASER -> List.of(
                    status(PhotonReleaserBlockEntity.STATUS),
                    new Row("buffer", m -> unit("photons_stored", m.value(PhotonReleaserBlockEntity.PHOTONS), m.value(PhotonReleaserBlockEntity.PHOTON_CAPACITY))),
                    new Row("output_limit", m -> unit("photon_rate", m.value(PhotonReleaserBlockEntity.SETTING))),
                    new Row("output", m -> unit("photon_rate", m.value(PhotonReleaserBlockEntity.OUTPUT))),
                    new Row("redstone", m -> RedstoneMode.byId(m.value(PhotonReleaserBlockEntity.REDSTONE)).component()),
                    beam(PhotonReleaserBlockEntity.BEAM_END));
            case SHUTTER -> List.of(
                    status(OpticalShutterBlockEntity.STATUS),
                    new Row("yaw", m -> unit("degrees", tenths(m.value(OpticalShutterBlockEntity.YAW_X10)))),
                    new Row("pitch", m -> unit("degrees", tenths(m.value(OpticalShutterBlockEntity.PITCH_X10)))),
                    new Row("beams", m -> Component.translatable("photonfluxion.gui.value.aligned_beams",
                            m.value(OpticalShutterBlockEntity.BEAMS), m.value(OpticalShutterBlockEntity.ALIGNED_BEAMS))));
            case PROJECTOR -> List.of(
                    status(HardLightProjectorBlockEntity.STATUS),
                    new Row("road", m -> unit("blocks", tenths(m.value(HardLightProjectorBlockEntity.ROAD_X10)))),
                    end("road_end", HardLightProjectorBlockEntity.ROAD_END),
                    new Row("liquid_use", m -> unit("mb_rate", String.format(Locale.ROOT, "%.2f",
                            m.value(HardLightProjectorBlockEntity.LIQUID_USE_X100) / 100.0))),
                    new Row("energy_use", m -> unit("fe_rate", m.value(HardLightProjectorBlockEntity.ENERGY_USE))),
                    new Row("redstone", m -> RedstoneMode.byId(m.value(HardLightProjectorBlockEntity.REDSTONE)).component()));
            case RIDER -> List.of(
                    status(PhotonRiderBlockEntity.STATUS),
                    new Row("rider_link", m -> m.value(PhotonRiderBlockEntity.LINKED) == 0 ? Component.translatable("photonfluxion.gui.value.none")
                            : Component.literal(m.value(PhotonRiderBlockEntity.LINK_X) + ", " + m.value(PhotonRiderBlockEntity.LINK_Y)
                                    + ", " + m.value(PhotonRiderBlockEntity.LINK_Z))),
                    new Row("ride_length", m -> m.value(PhotonRiderBlockEntity.LINKED) == 0 ? Component.translatable("photonfluxion.gui.value.none")
                            : unit("blocks", tenths(m.value(PhotonRiderBlockEntity.LENGTH_X10)))),
                    new Row("riders", m -> number(m.value(PhotonRiderBlockEntity.RIDERS))));
            // has slots, so its own menu and screen (PhotonActivatorScreen); never opened here
            case ACTIVATOR -> List.of();
            // its own full-screen view (AnalyzerScreen); never opened here
            case ANALYZER -> List.of();
            // a list of stations, so its own menu and screen (RiderControllerScreen)
            case RIDER_CONTROLLER -> List.of();
        };
    }

    /** What both kinds of mirror show, and then what only one of them does. */
    private static List<Row> mirrorRows(Row... own) {
        List<Row> rows = new ArrayList<>(List.of(
                status(MirrorBlockEntity.STATUS),
                new Row("yaw", m -> unit("degrees", tenths(m.value(MirrorBlockEntity.YAW_X10)))),
                new Row("pitch", m -> unit("degrees", tenths(m.value(MirrorBlockEntity.PITCH_X10)))),
                new Row("yaw_redstone", m -> unit("step", signedTenths(m.value(MirrorBlockEntity.YAW_STEP_X10)),
                        m.value(MirrorBlockEntity.YAW_SIGNAL))),
                new Row("pitch_redstone", m -> unit("step", signedTenths(m.value(MirrorBlockEntity.PITCH_STEP_X10)),
                        m.value(MirrorBlockEntity.PITCH_SIGNAL)))));
        rows.addAll(List.of(own));
        return rows;
    }

    /** Where the other mirror of the pair is; while there is none, which crystal to look for. */
    private static Component otherMirror(MenuValues menu) {
        int code = menu.value(EntangledMirrorBlockEntity.PAIR);
        int link = menu.value(EntangledMirrorBlockEntity.LINK);
        if (link == EntangledMirrorBlockEntity.LINK_NONE) {
            return code < 0 ? Component.translatable("photonfluxion.gui.value.none")
                    : Component.translatable("photonfluxion.gui.value.crystal", EntangledCrystalItem.label(code));
        }
        String at = menu.value(EntangledMirrorBlockEntity.LINK_X) + ", " + menu.value(EntangledMirrorBlockEntity.LINK_Y) + ", "
                + menu.value(EntangledMirrorBlockEntity.LINK_Z);
        return link == EntangledMirrorBlockEntity.LINK_HERE ? Component.literal(at)
                : Component.translatable("photonfluxion.gui.value.other_dimension", at);
    }

    private static Row status(int index) {
        return new Row("status", m -> MachineStatus.byId(m.value(index)).component());
    }

    private static Row beam(int index) {
        return end("beam", index);
    }

    private static Row end(String label, int index) {
        return new Row(label, m -> {
            int id = m.value(index);
            return id <= 0 || id > BeamEnd.values().length
                    ? Component.translatable("photonfluxion.gui.value.none")
                    : BeamEnd.values()[id - 1].component();
        });
    }

    static Component unit(String unit, Object... args) {
        return Component.translatable("photonfluxion.gui.unit." + unit, args);
    }

    private static Component number(int value) {
        return Component.literal(Integer.toString(value));
    }

    static String tenths(int valueTimesTen) {
        return String.format(Locale.ROOT, "%.1f", valueTimesTen / 10.0);
    }

    private static String signedTenths(int valueTimesTen) {
        return String.format(Locale.ROOT, "%+.1f", valueTimesTen / 10.0);
    }
}
