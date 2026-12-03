package com.koudesuk.photonfluxion.blockentity;

import java.util.List;

import com.koudesuk.photonfluxion.beam.BeamKind;
import com.koudesuk.photonfluxion.beam.BeamMath;
import com.koudesuk.photonfluxion.block.PhotonCollectorBlock;
import com.koudesuk.photonfluxion.config.PhotonConfig;
import com.koudesuk.photonfluxion.light.LightScanner;
import com.koudesuk.photonfluxion.light.LightSourceLedger;
import com.koudesuk.photonfluxion.machine.MachineKind;
import com.koudesuk.photonfluxion.machine.MachineStatus;
import com.koudesuk.photonfluxion.registry.ModBlockEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Gathers photons from visible light sources into its buffer and sends them through a weak beam out of its front.
 * Photons are only taken from the buffer when a receiver actually accepts the beam.
 */
public class PhotonCollectorBlockEntity extends BeamEmitterBlockEntity {
    public static final int STATUS = 0, SOURCES = 1, RATE_X10 = 2, BUFFER = 3, CAPACITY = 4, OUTPUT = 5, BEAM_END = 6, SHARED = 7;

    private long buffer;
    private double carry;
    private double rate;
    private int sources;
    private boolean shared;

    public PhotonCollectorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PHOTON_COLLECTOR.get(), pos, state);
    }

    @Override
    public MachineKind kind() {
        return MachineKind.COLLECTOR;
    }

    @Override
    public BeamKind beamKind() {
        return BeamKind.WEAK;
    }

    private double facingYaw() {
        return BeamMath.facingYaw(getBlockState().getValue(PhotonCollectorBlock.FACING));
    }

    @Override
    protected Vec3 beamOrigin() {
        return Vec3.atCenterOf(worldPosition).add(beamDirection().scale(0.5));
    }

    @Override
    protected Vec3 beamDirection() {
        return BeamMath.direction(facingYaw(), 0.0);
    }

    @Override
    protected double beamRange() {
        return PhotonConfig.COLLECTOR_BEAM_RANGE.getAsInt();
    }

    @Override
    public void serverTick(ServerLevel level) {
        LightSourceLedger ledger = LightSourceLedger.of(level);
        long time = level.getGameTime();
        int interval = PhotonConfig.COLLECTOR_SCAN_INTERVAL.getAsInt();
        if ((time + Math.floorMod(worldPosition.hashCode(), interval)) % interval == 0) {
            ledger.update(worldPosition, LightScanner.scan(level, worldPosition));
        }
        sources = ledger.sourceCount(worldPosition);
        shared = ledger.isShared(worldPosition);
        rate = Math.min(PhotonConfig.COLLECTOR_MAX_RATE.getAsInt(), ledger.rate(worldPosition) * PhotonConfig.COLLECTOR_EFFICIENCY.get());

        long capacity = PhotonConfig.COLLECTOR_BUFFER.getAsInt();
        long before = buffer;
        carry += rate;
        long gained = (long) carry;
        carry -= gained;
        buffer = Math.min(capacity, buffer + gained);
        long out = Math.min(buffer, PhotonConfig.COLLECTOR_MAX_OUTPUT.getAsInt());
        if (fire(level, out)) {
            buffer -= out;
        }

        status = sources == 0 ? MachineStatus.NO_LIGHT
                : rate <= 0.0 ? MachineStatus.IDLE
                : buffer >= capacity ? MachineStatus.BUFFER_FULL
                : MachineStatus.COLLECTING;
        if (buffer != before) {
            setChanged();
        }
        if (time % 10 == 0) {
            // working = photons still flowing in; a full buffer with nowhere to send them is idle
            updateActive(status == MachineStatus.COLLECTING);
        }
    }

    @Override
    public int menuValue(int index) {
        return switch (index) {
            case STATUS -> status.ordinal();
            case SOURCES -> sources;
            case RATE_X10 -> (int) Math.round(rate * 10.0);
            case BUFFER -> BeamMath.clampToInt(buffer);
            case CAPACITY -> PhotonConfig.COLLECTOR_BUFFER.getAsInt();
            case OUTPUT -> BeamMath.clampToInt(emittedFlux());
            case BEAM_END -> beamEndId();
            case SHARED -> shared ? 1 : 0;
            default -> 0;
        };
    }

    /** Buffer fill, like a container. The buffer only drains while a receiver takes the beam, so full = beam lost. */
    @Override
    public int comparatorSignal() {
        int capacity = PhotonConfig.COLLECTOR_BUFFER.getAsInt();
        return capacity > 0 ? Mth.lerpDiscrete((float) buffer / capacity, 0, 15) : 0;
    }

    @Override
    public List<Component> diagnostics() {
        return List.of(
                line("status", status.component()),
                line(shared ? "sources_shared" : "sources", sources),
                line("rate", tenths(menuValue(RATE_X10))),
                line("buffer", buffer, PhotonConfig.COLLECTOR_BUFFER.getAsInt()),
                line("output", emittedFlux()),
                beamDiagnostic());
    }

    @Override
    public List<Component> storedContents() {
        return List.of(line("buffer", buffer, PhotonConfig.COLLECTOR_BUFFER.getAsInt()));
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        forgetSources();
    }

    @Override
    public void setRemoved() {
        forgetSources();
        super.setRemoved();
    }

    private void forgetSources() {
        if (level instanceof ServerLevel) {
            LightSourceLedger.of(level).remove(worldPosition);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        buffer = Math.max(0L, input.getLongOr("buffer", 0L));
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putLong("buffer", buffer);
    }
}
