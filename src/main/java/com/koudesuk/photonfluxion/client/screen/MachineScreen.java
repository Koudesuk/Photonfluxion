package com.koudesuk.photonfluxion.client.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.beam.BeamEnd;
import com.koudesuk.photonfluxion.blockentity.CollisionChamberBlockEntity;
import com.koudesuk.photonfluxion.blockentity.MirrorBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonCollectorBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonCondenserBlockEntity;
import com.koudesuk.photonfluxion.machine.Gimbal;
import com.koudesuk.photonfluxion.machine.MachineKind;
import com.koudesuk.photonfluxion.machine.MachineStatus;
import com.koudesuk.photonfluxion.machine.RedstoneMode;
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
 * an energy tank for machines with an FE buffer, and yaw/pitch step buttons for steerable machines.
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

    static final int BORDER = 0xFF577B98;
    static final int BACKGROUND = 0xF01B3857;
    static final int ACCENT = 0xFF4AE8F2;
    static final int LABEL = 0xFFA7CBDD;
    static final int VALUE = 0xFFDEE8EF;
    static final int TANK_EMPTY = 0xFF3A4048;
    static final int TANK_FILL = 0xFF3FCF5C;
    static final int TANK_SHINE = 0xFF8AF0A0;

    record Row(String label, Function<MenuValues, Component> value) {}

    /** FE buffer shown as a tank; {@code details} are the extra tooltip lines. */
    private record Tank(int amount, int capacity, Function<MenuValues, List<Component>> details) {}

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

    private final List<Row> rows;
    private final @Nullable Tank tank;
    private final @Nullable Steering steering;
    private final List<Axis> axes;
    private final List<StepButton> stepButtons = new ArrayList<>();
    private @Nullable Button resetButton;

    public MachineScreen(MachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, height(menu.kind()));
        this.rows = rows(menu.kind());
        this.tank = tank(menu.kind());
        this.steering = steering(menu.kind());
        this.axes = axes(steering);
    }

    static @Nullable Steering steering(MachineKind kind) {
        return switch (kind) {
            case CONDENSER -> new Steering(PhotonCondenserBlockEntity.YAW_X10, PhotonCondenserBlockEntity.PITCH_X10,
                    PhotonCondenserBlockEntity.LIMITS, PhotonCondenserBlockEntity.REDSTONE, -1, -1);
            case MIRROR -> new Steering(MirrorBlockEntity.YAW_X10, MirrorBlockEntity.PITCH_X10, MirrorBlockEntity.LIMITS, -1,
                    MirrorBlockEntity.YAW_STEP_X10, MirrorBlockEntity.PITCH_STEP_X10);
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
        return TOP + rows(kind).size() * ROW + buttonsHeight(axes(steering(kind))) + 8;
    }

    @Override
    protected void init() {
        super.init();
        stepButtons.clear();
        resetButton = null;
        if (axes.isEmpty()) {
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
        if (menu.kind() == MachineKind.CONDENSER) {
            addRenderableWidget(RoundedButton.create(Component.translatable("photonfluxion.gui.button.redstone"),
                    b -> press(PhotonCondenserBlockEntity.BUTTON_REDSTONE), leftPos + 78, last, imageWidth - 86, 16));
        }
        updateButtons();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        updateButtons();
    }

    /**
     * Buttons that cannot do their full job are disabled (drawn dark, not clickable): steps that would go past
     * a limit, and Reset when everything is already at its default.
     */
    private void updateButtons() {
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
        if (tank != null) {
            extractTank(graphics, tank);
        }
    }

    /** Vertical tank: gray when empty, filling up with green towards the capacity; quarter marks on the side. */
    private void extractTank(GuiGraphicsExtractor graphics, Tank tank) {
        int x0 = tankX();
        int y0 = tankY();
        int x1 = x0 + TANK_WIDTH;
        int y1 = y0 + tankHeight();
        graphics.fill(x0 - 1, y0 - 1, x1 + 1, y1 + 1, BORDER);
        graphics.fill(x0, y0, x1, y1, TANK_EMPTY);
        int amount = menu.value(tank.amount());
        int capacity = menu.value(tank.capacity());
        int filled = capacity <= 0 ? 0 : (int) Math.round((double) tankHeight() * Math.clamp(amount, 0, capacity) / capacity);
        if (filled > 0) {
            graphics.fill(x0, y1 - filled, x1, y1, TANK_FILL);
            graphics.fill(x0 + 1, y1 - filled, x0 + 2, y1, TANK_SHINE);
        }
        for (int quarter = 1; quarter < 4; quarter++) {
            int markY = y1 - tankHeight() * quarter / 4;
            graphics.fill(x1 - 3, markY, x1, markY + 1, BORDER);
        }
    }

    private int tankX() {
        return leftPos + imageWidth - 8 - TANK_WIDTH;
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
        if (tank != null && mouseX >= tankX() - 1 && mouseX < tankX() + TANK_WIDTH + 1
                && mouseY >= tankY() - 1 && mouseY < tankY() + tankHeight() + 1) {
            graphics.setTooltipForNextFrame(font, tankTooltip(tank), Optional.empty(), mouseX, mouseY);
        }
    }

    private List<Component> tankTooltip(Tank tank) {
        int amount = menu.value(tank.amount());
        int capacity = menu.value(tank.capacity());
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("photonfluxion.gui.energy").withStyle(ChatFormatting.AQUA));
        lines.add(unit("fe_stored", amount, capacity));
        lines.add(Component.translatable("photonfluxion.gui.tank.percent",
                String.format(Locale.ROOT, "%.1f", capacity <= 0 ? 0.0 : 100.0 * amount / capacity)).withStyle(ChatFormatting.GRAY));
        tank.details().apply(menu).forEach(line -> lines.add(line.copy().withStyle(ChatFormatting.GRAY)));
        return lines;
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.text(font, title, 8, 7, ACCENT, false);
        int valueRight = imageWidth - 8 - (tank != null ? TANK_WIDTH + 6 : 0);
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
    }

    // ---- per machine tables ---------------------------------------------------------------------------------

    private static @Nullable Tank tank(MachineKind kind) {
        return switch (kind) {
            case CONDENSER -> new Tank(PhotonCondenserBlockEntity.ENERGY, PhotonCondenserBlockEntity.ENERGY_CAPACITY, m -> List.of(
                    Component.translatable("photonfluxion.gui.tank.condenser_use", m.value(PhotonCondenserBlockEntity.ENERGY_USE)),
                    Component.translatable(m.value(PhotonCondenserBlockEntity.POWERED) == 1
                            ? "photonfluxion.gui.value.powered" : "photonfluxion.gui.value.unpowered", m.value(PhotonCondenserBlockEntity.RANGE))));
            case CHAMBER -> new Tank(CollisionChamberBlockEntity.ENERGY, CollisionChamberBlockEntity.ENERGY_CAPACITY, m -> List.of(
                    Component.translatable("photonfluxion.gui.tank.chamber_generation", m.value(CollisionChamberBlockEntity.GENERATED)),
                    chamberOutput(m.value(CollisionChamberBlockEntity.MAX_OUTPUT))));
            default -> null;
        };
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
            case MIRROR -> List.of(
                    status(MirrorBlockEntity.STATUS),
                    new Row("yaw", m -> unit("degrees", tenths(m.value(MirrorBlockEntity.YAW_X10)))),
                    new Row("pitch", m -> unit("degrees", tenths(m.value(MirrorBlockEntity.PITCH_X10)))),
                    new Row("yaw_redstone", m -> unit("step", signedTenths(m.value(MirrorBlockEntity.YAW_STEP_X10)),
                            m.value(MirrorBlockEntity.YAW_SIGNAL))),
                    new Row("pitch_redstone", m -> unit("step", signedTenths(m.value(MirrorBlockEntity.PITCH_STEP_X10)),
                            m.value(MirrorBlockEntity.PITCH_SIGNAL))),
                    new Row("reflections", m -> number(m.value(MirrorBlockEntity.REFLECTIONS))));
            case CHAMBER -> List.of(
                    status(CollisionChamberBlockEntity.STATUS),
                    new Row("beams", m -> Component.translatable("photonfluxion.gui.value.beams",
                            m.value(CollisionChamberBlockEntity.CONDENSED_BEAMS), m.value(CollisionChamberBlockEntity.WEAK_BEAMS))),
                    new Row("input", m -> unit("photon_rate", m.value(CollisionChamberBlockEntity.INPUT))),
                    new Row("collided", m -> unit("photon_rate", m.value(CollisionChamberBlockEntity.COLLIDED))),
                    new Row("generation", m -> unit("fe_rate", m.value(CollisionChamberBlockEntity.GENERATED))));
            // has slots, so its own menu and screen (PhotonActivatorScreen); never opened here
            case ACTIVATOR -> List.of();
            // its own full-screen view (AnalyzerScreen); never opened here
            case ANALYZER -> List.of();
        };
    }

    private static Row status(int index) {
        return new Row("status", m -> MachineStatus.byId(m.value(index)).component());
    }

    private static Row beam(int index) {
        return new Row("beam", m -> {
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
