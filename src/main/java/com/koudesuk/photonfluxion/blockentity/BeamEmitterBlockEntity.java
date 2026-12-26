package com.koudesuk.photonfluxion.blockentity;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.beam.ActiveBeams;
import com.koudesuk.photonfluxion.beam.BeamCrossings;
import com.koudesuk.photonfluxion.beam.BeamDamage;
import com.koudesuk.photonfluxion.beam.BeamEnd;
import com.koudesuk.photonfluxion.beam.BeamKind;
import com.koudesuk.photonfluxion.beam.BeamNetwork;
import com.koudesuk.photonfluxion.beam.BeamPath;
import com.koudesuk.photonfluxion.beam.BeamReceiver;
import com.koudesuk.photonfluxion.beam.BeamTracer;
import com.koudesuk.photonfluxion.config.PhotonConfig;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** A machine that shoots one beam: owns the cached path, mirror bookkeeping, damage and delivery. */
public abstract class BeamEmitterBlockEntity extends MachineBlockEntity {
    /** The full path, as if no other beam crossed it. */
    private @Nullable BeamPath traced;
    /** What the beam really does: {@link #traced}, ended where it annihilated with a crossing beam. */
    private @Nullable BeamPath path;
    private double cut = Double.POSITIVE_INFINITY;
    private boolean pathDirty = true;
    private long emitted;

    protected BeamEmitterBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public abstract BeamKind beamKind();

    protected abstract Vec3 beamOrigin();

    protected abstract Vec3 beamDirection();

    protected abstract double beamRange();

    /** Whether it passes on the light it gets instead of making its own, and is not switched off. */
    protected boolean relays() {
        return false;
    }

    /** Whether its light comes out of an Entangled Mirror. */
    protected boolean isExit() {
        return false;
    }

    /** Where the beam currently starts (world space). */
    public Vec3 emissionOrigin() {
        return beamOrigin();
    }

    /** Unit direction the beam currently leaves in. */
    public Vec3 emissionDirection() {
        return beamDirection();
    }

    /** How far the beam currently reaches (blocks). */
    public double emissionRange() {
        return beamRange();
    }

    public @Nullable BeamPath path() {
        return path;
    }

    /** The full traced path, ignoring crossing beams; {@link BeamCrossings} finds the crossings from these. */
    public @Nullable BeamPath tracedPath() {
        return traced;
    }

    /** Set every tick by {@link BeamCrossings}: how far along its path this beam annihilates (infinity = it does not). */
    public void cutBeamAt(double distance) {
        cut = distance;
    }

    public long emittedFlux() {
        return emitted;
    }

    /** How bright the beam looks: what it carries, or would carry if the machines its light comes through did not stand still. */
    public long glow() {
        return emitted;
    }

    protected final void invalidatePath() {
        pathDirty = true;
    }

    /** A new facing (wrench, structure rotation) moves the beam: retrace on the next tick. */
    @Override
    public void setBlockState(BlockState state) {
        super.setBlockState(state);
        invalidatePath();
    }

    /** Emits {@code flux} this tick. Returns true when a receiver took it. */
    protected final boolean fire(ServerLevel level, long flux) {
        long time = level.getGameTime();
        if (traced == null || pathDirty || isDue(time, PhotonConfig.BEAM_RETRACE_INTERVAL.getAsInt())) {
            BeamPath now = BeamTracer.trace(level, worldPosition, beamOrigin(), beamDirection(), beamRange());
            // still the same way: what others worked out from the old path stays good
            traced = now.equals(traced) ? traced : now;
            pathDirty = false;
        }
        BeamPath before = path;
        boolean shone = emitted > 0L;
        path = traced.cutAt(cut);
        emitted = Math.max(0L, flux);
        if (!path.equals(before) || shone != emitted > 0L || time % BeamNetwork.REPORT_INTERVAL == 0) {
            report(level, path);
        }
        if (glow() == 0L) {
            return false;
        }
        BeamPath current = path;
        for (int i = 0; i < current.mirrors().size(); i++) {
            if (LoadedChunks.blockEntity(level, current.mirrors().get(i)) instanceof MirrorBlockEntity mirror) {
                mirror.onReflect(time);
            }
        }
        if (emitted == 0L) {
            return false;
        }
        if (time % PhotonConfig.BEAM_DAMAGE_INTERVAL.getAsInt() == 0 && BeamDamage.appliesTo(beamKind())) {
            BeamDamage.apply(level, current, owner());
        }
        if (current.end() == BeamEnd.RECEIVED && current.target() != null
                && LoadedChunks.blockEntity(level, current.target()) instanceof BeamReceiver receiver) {
            long delivered = BeamTracer.attenuate(emitted, current.mirrors().size());
            receiver.receiveBeam(beamKind(), delivered, current.finalDirection(), worldPosition);
            return true;
        }
        return false;
    }

    /** Tells the {@link BeamNetwork} where the beam goes, or would go if there were light for it. */
    private void report(ServerLevel level, BeamPath path) {
        BeamNetwork network = BeamNetwork.of(level);
        BeamPath way = path.end() != BeamEnd.UNLOADED ? path
                : BeamTracer.trace(level, worldPosition, beamOrigin(), beamDirection(), beamRange(), network.path(worldPosition));
        network.see(new BeamNetwork.Beam(worldPosition, way, emitted, relays(), isExit()));
    }

    /** 0 = no path yet, otherwise {@link BeamEnd} ordinal + 1 (menu encoding). */
    protected final int beamEndId() {
        return path == null ? 0 : path.end().ordinal() + 1;
    }

    protected final Component beamDiagnostic() {
        if (path == null) {
            return line("beam_none");
        }
        BlockPos target = path.target();
        return line("beam", path.end().component(), path.mirrors().size(), target == null ? "-" : target.toShortString());
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel) {
            ActiveBeams.add(level, this);
        }
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (level != null) {
            ActiveBeams.remove(level, this);
        }
    }

    @Override
    public void setRemoved() {
        if (level != null) {
            ActiveBeams.remove(level, this);
        }
        super.setRemoved();
    }
}
