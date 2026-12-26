package com.koudesuk.photonfluxion.client.analyzer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.analyzer.MachineSettings;
import com.koudesuk.photonfluxion.beam.BeamEnd;
import com.koudesuk.photonfluxion.block.MachineBlock;
import com.koudesuk.photonfluxion.block.WrenchActions;
import com.koudesuk.photonfluxion.blockentity.MachineBlockEntity;
import com.koudesuk.photonfluxion.client.BeamGlow;
import com.koudesuk.photonfluxion.client.BeamRenderer;
import com.koudesuk.photonfluxion.menu.PhotonAnalyzerMenu;
import com.koudesuk.photonfluxion.network.AnalyzerSnapshotPayload;
import com.koudesuk.photonfluxion.network.AnalyzerSnapshotPayload.Beam;
import com.koudesuk.photonfluxion.network.AnalyzerSnapshotPayload.Machine;
import com.koudesuk.photonfluxion.network.AnalyzerSnapshotPayload.SceneBlock;
import com.koudesuk.photonfluxion.network.AnalyzerSnapshotPayload.Summary;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * What one tab of the Photon Analyzer view draws, rebuilt from every snapshot of it. Coordinates are relative to the root of
 * the tab (the chamber, or an Entangled Mirror), so the floats the renderer uses stay small. Machines are drawn like in the
 * world: the block model of their state, plus their block entity renderer (mirror and nozzle angles) fed by a throw-away
 * block entity loaded with the same client data the world would send. Beams glow in the Photon Detector's colours and end in its markers, but stand still.
 */
public final class AnalyzerScene {
    private static final int SELECTED = 0xFFFFFF;
    private static final BeamEnd[] ENDS = BeamEnd.values();
    /** How bright the end marker of a beam that carries nothing is. */
    private static final float GUIDE_LIGHT = 0.35F;
    private static final int[] NO_TINTS = new int[0];
    /** Beams and outlines stay at least this many GUI pixels wide, however far it zooms out. */
    private static final float MIN_PIXELS = 0.8F;

    /** One drawn block: its position relative to the root, its state and (for renderers) its block entity. */
    private record Entry(BlockPos world, BlockPos local, BlockState state, @Nullable BlockEntity blockEntity) {}

    private BlockPos origin = BlockPos.ZERO;
    private List<Entry> entries = List.of();
    private final Map<BlockPos, BlockEntity> blockEntities = new HashMap<>();
    private List<Beam> beams = List.of();
    private List<List<Vec3>> beamPoints = List.of();
    private List<List<Vec3>> lostPoints = List.of();
    private Map<BlockPos, Machine> machines = Map.of();
    private Summary summary = Summary.EMPTY;
    private boolean ready;
    private @Nullable AnalyzerSnapshotPayload last;
    private HolderLookup.@Nullable Provider registries;
    /** Unsaved settings of one machine: its copy (and so the view) shows them; the world does not. */
    private @Nullable BlockPos previewPos;
    private @Nullable MachineSettings preview;

    public void update(AnalyzerSnapshotPayload payload, HolderLookup.Provider registries) {
        this.last = payload;
        this.registries = registries;
        origin = payload.tab().root().pos();
        summary = payload.summary();
        List<Entry> next = new ArrayList<>(payload.blocks().size());
        Map<BlockPos, BlockEntity> kept = new HashMap<>();
        for (SceneBlock block : payload.blocks()) {
            BlockEntity blockEntity = blockEntity(block, registries);
            if (blockEntity != null) {
                kept.put(block.pos(), blockEntity);
            }
            next.add(new Entry(block.pos(), block.pos().subtract(origin), block.state(), blockEntity));
        }
        blockEntities.clear();
        blockEntities.putAll(kept);
        entries = next;

        Map<BlockPos, Machine> byPos = new HashMap<>();
        payload.machines().forEach(machine -> byPos.put(machine.pos(), machine));
        machines = byPos;

        beams = payload.beams();
        List<List<Vec3>> points = new ArrayList<>(beams.size());
        List<List<Vec3>> lost = new ArrayList<>(beams.size());
        for (Beam beam : beams) {
            points.add(local(beam.points()));
            lost.add(local(beam.lost()));
        }
        beamPoints = points;
        lostPoints = lost;
        ready = true;
        if (previewPos != null && preview != null && blockEntities.get(previewPos) instanceof MachineBlockEntity machine) {
            preview.applyTo(machine, true);
        }
    }

    /**
     * Shows unsaved settings on one machine (null: none). Dropping them reloads the last snapshot at once, so the
     * machine looks as it really is again.
     */
    public void setPreview(@Nullable BlockPos pos, @Nullable MachineSettings settings) {
        boolean dropped = previewPos != null && (pos == null || settings == null);
        previewPos = settings == null ? null : pos;
        preview = pos == null ? null : settings;
        if (dropped && last != null && registries != null) {
            update(last, registries);
        } else if (previewPos != null && preview != null && blockEntities.get(previewPos) instanceof MachineBlockEntity machine) {
            preview.applyTo(machine, true);
        }
    }

    /**
     * One press on a machine's control, worked out on its copy with the machine's own code (its screen button ids,
     * or {@link PhotonAnalyzerMenu#TURN} for the wrench turn): the settings it would have afterwards. The copy keeps
     * them, so the view shows them at once. Null when there is no such machine.
     */
    public @Nullable MachineSettings press(BlockPos pos, int action) {
        if (!(blockEntities.get(pos) instanceof MachineBlockEntity machine)) {
            return null;
        }
        if (action == PhotonAnalyzerMenu.TURN) {
            machine.setBlockState(WrenchActions.turned(machine.getBlockState()));
        } else {
            machine.handleMenuButton(action);
        }
        MachineSettings settings = MachineSettings.of(machine);
        previewPos = pos;
        preview = settings;
        return settings;
    }

    /** A screen value of a machine's copy (shows unsaved settings), or null when the machine has no copy. */
    public @Nullable Integer copyValue(BlockPos pos, int index) {
        return blockEntities.get(pos) instanceof MachineBlockEntity machine ? machine.menuValue(index) : null;
    }

    public boolean preview() {
        return last != null && last.preview();
    }

    /** The cached block entity of this block, reloaded with the new data (or a new one when the type changed). */
    private @Nullable BlockEntity blockEntity(SceneBlock block, HolderLookup.Provider registries) {
        if (!block.state().hasBlockEntity() || !(block.state().getBlock() instanceof EntityBlock entityBlock)) {
            return null;
        }
        BlockEntity blockEntity = blockEntities.get(block.pos());
        if (blockEntity == null || !blockEntity.getType().isValid(block.state())) {
            blockEntity = entityBlock.newBlockEntity(block.pos(), block.state());
            if (blockEntity == null) {
                return null;
            }
        } else {
            blockEntity.setBlockState(block.state());
        }
        if (!block.tag().isEmpty()) {
            blockEntity.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, registries, block.tag()));
        }
        return blockEntity;
    }

    private List<Vec3> local(List<Vec3> points) {
        List<Vec3> local = new ArrayList<>(points.size());
        for (Vec3 point : points) {
            local.add(point.subtract(origin.getX(), origin.getY(), origin.getZ()));
        }
        return local;
    }

    public boolean ready() {
        return ready;
    }

    /** Whether there is no machine to draw. */
    public boolean empty() {
        return entries.isEmpty();
    }

    public BlockPos origin() {
        return origin;
    }

    public Summary summary() {
        return summary;
    }

    public List<Beam> beams() {
        return beams;
    }

    public @Nullable Machine machine(BlockPos pos) {
        return machines.get(pos);
    }

    public @Nullable BlockState state(BlockPos pos) {
        for (Entry entry : entries) {
            if (entry.world().equals(pos)) {
                return stateOf(entry);
            }
        }
        return null;
    }

    /** The state drawn for a block: the unsaved one while it is previewed. */
    private BlockState stateOf(Entry entry) {
        if (preview == null || !entry.world().equals(previewPos) || !preview.fits(entry.state())) {
            return entry.state();
        }
        return preview.state().setValue(MachineBlock.ACTIVE, entry.state().getValue(MachineBlock.ACTIVE));
    }

    public int beamIndex(BlockPos source) {
        for (int i = 0; i < beams.size(); i++) {
            if (beams.get(i).source().equals(source)) {
                return i;
            }
        }
        return -1;
    }

    /** The machines, relative to the root: what the view frames (beams may run on far beyond them). */
    public AABB bounds() {
        AABB box = new AABB(-1.0, -1.0, -1.0, 2.0, 2.0, 2.0);
        for (Entry entry : entries) {
            box = box.minmax(outline(entry));
        }
        return box;
    }

    /** Everything drawn: the machines and every beam point (the depth the view must hold). */
    public AABB extent() {
        AABB box = bounds();
        for (List<List<Vec3>> lines : List.of(beamPoints, lostPoints)) {
            for (List<Vec3> points : lines) {
                for (Vec3 point : points) {
                    box = box.minmax(new AABB(point, point));
                }
            }
        }
        return box;
    }

    /** The selection box of a block: its shape's bounds (the whole 3x3x3 model for the chamber). */
    private AABB outline(Entry entry) {
        VoxelShape shape = stateOf(entry).getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        AABB box = shape.isEmpty() ? new AABB(BlockPos.ZERO) : shape.bounds();
        return box.move(entry.local());
    }

    // ---- picking --------------------------------------------------------------------------------------------

    /** The machine whose shape the ray meets first, or null. */
    public @Nullable BlockPos pickMachine(Vec3 from, Vec3 to) {
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Entry entry : entries) {
            if (!machines.containsKey(entry.world())) {
                continue;
            }
            VoxelShape shape = stateOf(entry).getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
            BlockHitResult hit = shape.clip(from, to, entry.local());
            if (hit != null && hit.getType() != HitResult.Type.MISS) {
                double distance = from.distanceToSqr(hit.getLocation());
                if (distance < bestDistance) {
                    bestDistance = distance;
                    best = entry.world();
                }
            }
        }
        return best;
    }

    /** The beam drawn closest to the mouse, within {@code maxPixels}; -1 for none. */
    public int pickBeam(AnalyzerView view, double mouseX, double mouseY, double maxPixels) {
        Quaternionf rotation = view.camera().rotation();
        int best = -1;
        double bestDistance = maxPixels;
        for (int i = 0; i < beams.size(); i++) {
            double distance = Math.min(screenDistance(view, rotation, beamPoints.get(i), mouseX, mouseY),
                    screenDistance(view, rotation, lostPoints.get(i), mouseX, mouseY));
            if (distance <= bestDistance) {
                bestDistance = distance;
                best = i;
            }
        }
        return best;
    }

    private static double screenDistance(AnalyzerView view, Quaternionf rotation, List<Vec3> points, double mx, double my) {
        double best = Double.MAX_VALUE;
        for (int i = 0; i + 1 < points.size(); i++) {
            float[] a = view.toScreen(points.get(i), rotation);
            float[] b = view.toScreen(points.get(i + 1), rotation);
            double dx = b[0] - a[0];
            double dy = b[1] - a[1];
            double lengthSqr = dx * dx + dy * dy;
            double t = lengthSqr < 1.0E-6 ? 0.0 : Math.clamp(((mx - a[0]) * dx + (my - a[1]) * dy) / lengthSqr, 0.0, 1.0);
            double px = a[0] + t * dx - mx;
            double py = a[1] + t * dy - my;
            best = Math.min(best, Math.sqrt(px * px + py * py));
        }
        return best;
    }

    // ---- drawing --------------------------------------------------------------------------------------------

    /**
     * Submits the whole scene; the pose already maps scene coordinates to the texture. {@code view}: the axis the view
     * looks along, in scene coordinates (beams turn their glow to face it).
     */
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, float zoom, Vec3 view, @Nullable BlockPos selectedMachine,
            int selectedBeam, int hoveredBeam) {
        Minecraft minecraft = Minecraft.getInstance();
        RandomSource random = RandomSource.create(0L);
        CameraRenderState camera = new CameraRenderState();
        List<BlockStateModelPart> parts = new ArrayList<>();
        for (Entry entry : entries) {
            poseStack.pushPose();
            poseStack.translate(entry.local().getX(), entry.local().getY(), entry.local().getZ());
            BlockState state = stateOf(entry);
            if (state.getRenderShape() == RenderShape.MODEL) {
                BlockStateModel model = minecraft.getModelManager().getBlockStateModelSet().get(state);
                parts.clear();
                model.collectParts(BlockAndTintGetter.EMPTY, entry.world(), state, random, parts);
                boolean translucent = model.hasMaterialFlag(BlockAndTintGetter.EMPTY, entry.world(), state, BakedQuad.FLAG_TRANSLUCENT);
                collector.submitMultiLayerBlockModel(poseStack, List.copyOf(parts), translucent, NO_TINTS,
                        LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
            }
            if (entry.blockEntity() != null) {
                submitBlockEntity(entry.blockEntity(), poseStack, collector, camera);
            }
            poseStack.popPose();
        }

        float minRadius = MIN_PIXELS / Math.max(zoom, 1.0E-3F);
        Entry selected = selectedMachine == null ? null : entries.stream().filter(e -> e.world().equals(selectedMachine)).findFirst().orElse(null);
        BeamGlow.Viewer viewer = BeamGlow.along(view);
        collector.submitCustomGeometry(poseStack, RenderTypes.lightning(), (pose, buffer) -> {
            for (int i = 0; i < beams.size(); i++) {
                beam(pose, buffer, beams.get(i), beamPoints.get(i), lostPoints.get(i), viewer, minRadius, i == selectedBeam,
                        i == hoveredBeam);
            }
            if (selected != null) {
                outlineBox(pose, buffer, outline(selected), Math.max(0.02F, minRadius), 0xE0 << 24 | SELECTED);
            }
        });
    }

    /**
     * One beam: bright while it delivers, dim otherwise (and bright again while picked), white while selected; the rest
     * of a path that a crossing beam cut off in red; a marker where it ends.
     */
    private static void beam(PoseStack.Pose pose, com.mojang.blaze3d.vertex.VertexConsumer buffer, Beam beam, List<Vec3> points,
            List<Vec3> lost, BeamGlow.Viewer viewer, float minRadius, boolean selected, boolean hovered) {
        boolean delivering = beam.end() == BeamEnd.RECEIVED.ordinal() && beam.emitted() > 0;
        BeamGlow.Section rest = BeamGlow.beam(beam.condensed(), 1.0F, delivering);
        float size = Math.max(1.0F, minRadius / rest.core());
        rest = rest.scaled(size);
        BeamGlow.Section section = selected || hovered ? rest.pulsed(1.0F) : rest;
        BeamGlow.line(pose, buffer, viewer, points, selected ? section.tinted(SELECTED) : section);
        BeamGlow.Section red = BeamGlow.beam(beam.condensed(), 1.0F, true).scaled(size * 0.7F).dimmed(0.55F);
        BeamGlow.line(pose, buffer, viewer, lost, red.tinted(BeamGlow.WASTED));
        int end = beam.end();
        if (end >= 0 && end < ENDS.length && points.size() >= 2) {
            Vec3 at = points.getLast();
            Vec3 arriving = at.subtract(points.get(points.size() - 2)).normalize();
            BeamGlow.marker(pose, buffer, viewer, ENDS[end], beam.condensed(), at, arriving, 0.0, size,
                    beam.emitted() > 0 ? 1.0F : GUIDE_LIGHT);
        }
    }

    /** The 12 edges of a box, drawn like beams. */
    private static void outlineBox(PoseStack.Pose pose, com.mojang.blaze3d.vertex.VertexConsumer buffer, AABB box, float radius, int color) {
        double[] xs = {box.minX, box.maxX};
        double[] ys = {box.minY, box.maxY};
        double[] zs = {box.minZ, box.maxZ};
        for (int a = 0; a < 2; a++) {
            for (int b = 0; b < 2; b++) {
                BeamRenderer.segment(pose, buffer, new Vec3(xs[0], ys[a], zs[b]), new Vec3(xs[1], ys[a], zs[b]), radius, color);
                BeamRenderer.segment(pose, buffer, new Vec3(xs[a], ys[0], zs[b]), new Vec3(xs[a], ys[1], zs[b]), radius, color);
                BeamRenderer.segment(pose, buffer, new Vec3(xs[a], ys[b], zs[0]), new Vec3(xs[a], ys[b], zs[1]), radius, color);
            }
        }
    }

    /**
     * The block entity renderer of a world block, called directly: the throw-away block entity has no level (so it is
     * lit full bright), which the dispatcher's own extraction would refuse.
     */
    private static <E extends BlockEntity, S extends BlockEntityRenderState> void submitBlockEntity(E blockEntity, PoseStack poseStack,
            SubmitNodeCollector collector, CameraRenderState camera) {
        BlockEntityRenderer<E, S> renderer = Minecraft.getInstance().getBlockEntityRenderDispatcher().getRenderer(blockEntity);
        if (renderer == null) {
            return;
        }
        S state = renderer.createRenderState();
        renderer.extractRenderState(blockEntity, state, 0.0F, Vec3.ZERO, null);
        renderer.submit(state, poseStack, collector, camera);
    }
}
