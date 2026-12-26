package com.koudesuk.photonfluxion.client.sound;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.block.ChamberStructure;
import com.koudesuk.photonfluxion.block.MachineBlock;
import com.koudesuk.photonfluxion.blockentity.CollisionChamberBlockEntity;
import com.koudesuk.photonfluxion.blockentity.HardLightProjectorBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonActivatorBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonCondenserBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonLiquefierBlockEntity;
import com.koudesuk.photonfluxion.registry.ModSounds;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

/**
 * The running sounds of working machines, as seamless loops: a Collision Chamber hums while it generates, a Photon
 * Condenser runs while it emits, a Photon Activator's lasers hum while it works, and so do a Photon Liquefier and a Hard
 * Light Projector (their ACTIVE state). Only the nearest {@value #PER_KIND} of each kind within its range play (the distance
 * its sound fades out over, set in sounds.json), so a big array does not drown everything else; each fades in and out
 * instead of cutting, and rides out a short pause (an Activator waiting a moment for its next ingredients) without a break.
 */
public final class MachineLoops {
    private static final int PER_KIND = 4;
    /** The longest range of any kind: how far around the player to look. */
    private static final double SCAN_RANGE = 16.0;
    private static final int SCAN_INTERVAL = 10;

    /**
     * What loops for a kind of machine, how loud and how far it is heard. Kept far below everything else (a steady drone
     * soon wears on the ear and masks the other sounds): the chamber at about -34.5 dB RMS over 16 blocks, the
     * condenser at about -54.5 dB over 4, the activator at about -24 dB over 16 (as loud as its old one-shots). To the ear
     * (A-weighted) the first two are about as loud; the liquefier and the projector are 6 dB louder than those, over 8 blocks.
     */
    private enum Kind {
        CHAMBER(ModSounds.CHAMBER_HUM, 0.057F, 16.0),
        CONDENSER(ModSounds.CONDENSER_RUNNING, 0.0099F, 4.0),
        ACTIVATOR(ModSounds.ACTIVATOR_WORKING, 0.21F, 16.0),
        LIQUEFIER(ModSounds.LIQUEFIER_RUNNING, 0.018F, 8.0),
        PROJECTOR(ModSounds.PROJECTOR_RUNNING, 0.011F, 8.0);

        final Supplier<SoundEvent> sound;
        final float volume;
        final double range;

        Kind(Supplier<SoundEvent> sound, float volume, double range) {
            this.sound = sound;
            this.volume = volume;
            this.range = range;
        }
    }

    /** A machine that should be heard: where its sound comes from. */
    private record Source(BlockPos pos, Kind kind, Vec3 at) {}

    private static final Map<BlockPos, Loop> PLAYING = new HashMap<>();
    private static @Nullable ClientLevel playingIn;
    private static int ticks;

    /** Every client tick. */
    public static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level != playingIn) {
            // a new level (or none): the sound engine stopped the old one's sounds with it
            PLAYING.clear();
            playingIn = level;
        }
        PLAYING.values().removeIf(Loop::isStopped);
        if (level == null || minecraft.player == null || ticks++ % SCAN_INTERVAL != 0) {
            return;
        }
        Map<BlockPos, Source> heard = heard(level, minecraft.player.position());
        PLAYING.forEach((pos, loop) -> loop.heard(heard.containsKey(pos)));
        for (Source source : heard.values()) {
            if (!PLAYING.containsKey(source.pos())) {
                Loop loop = new Loop(source);
                PLAYING.put(source.pos(), loop);
                minecraft.getSoundManager().play(loop);
            }
        }
    }

    /** The working machines within their range of {@code ear}, the nearest few of each kind. */
    private static Map<BlockPos, Source> heard(ClientLevel level, Vec3 ear) {
        Map<Kind, List<Source>> byKind = new HashMap<>();
        int minX = SectionPos.blockToSectionCoord(ear.x - SCAN_RANGE);
        int maxX = SectionPos.blockToSectionCoord(ear.x + SCAN_RANGE);
        int minZ = SectionPos.blockToSectionCoord(ear.z - SCAN_RANGE);
        int maxZ = SectionPos.blockToSectionCoord(ear.z + SCAN_RANGE);
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
                    Source source = source(blockEntity);
                    if (source != null && source.at().distanceToSqr(ear) <= source.kind().range * source.kind().range) {
                        byKind.computeIfAbsent(source.kind(), k -> new ArrayList<>()).add(source);
                    }
                }
            }
        }
        Map<BlockPos, Source> heard = new HashMap<>();
        for (List<Source> sources : byKind.values()) {
            sources.stream()
                    .sorted(Comparator.comparingDouble(source -> source.at().distanceToSqr(ear)))
                    .limit(PER_KIND)
                    .forEach(source -> heard.put(source.pos(), source));
        }
        return heard;
    }

    private static @Nullable Source source(BlockEntity blockEntity) {
        BlockState state = blockEntity.getBlockState();
        if (!state.hasProperty(MachineBlock.ACTIVE) || !state.getValue(MachineBlock.ACTIVE)) {
            return null;
        }
        BlockPos pos = blockEntity.getBlockPos();
        if (blockEntity instanceof CollisionChamberBlockEntity) {
            return new Source(pos, Kind.CHAMBER, Vec3.atLowerCornerOf(pos).add(ChamberStructure.RECEIVER_OFFSET));
        }
        if (blockEntity instanceof PhotonCondenserBlockEntity) {
            return new Source(pos, Kind.CONDENSER, Vec3.atCenterOf(pos));
        }
        if (blockEntity instanceof PhotonActivatorBlockEntity) {
            return new Source(pos, Kind.ACTIVATOR, Vec3.atCenterOf(pos));
        }
        if (blockEntity instanceof PhotonLiquefierBlockEntity) {
            return new Source(pos, Kind.LIQUEFIER, Vec3.atCenterOf(pos));
        }
        if (blockEntity instanceof HardLightProjectorBlockEntity) {
            return new Source(pos, Kind.PROJECTOR, Vec3.atCenterOf(pos));
        }
        return null;
    }

    /**
     * One machine's loop: fades in while it is to be heard, fades out and stops once it has not been for
     * {@value #MISSES_TO_STOP} scans in a row (ACTIVE is a sample the server takes every 10 ticks, so one miss may be
     * a pause of a tick or two).
     */
    private static final class Loop extends AbstractTickableSoundInstance {
        private static final int FADE_TICKS = 10;
        private static final int MISSES_TO_STOP = 2;

        private final float full;
        private int missed;

        Loop(Source source) {
            super(source.kind().sound.get(), SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
            full = source.kind().volume;
            looping = true;
            delay = 0;
            volume = 0.0F;
            x = source.at().x;
            y = source.at().y;
            z = source.at().z;
        }

        void heard(boolean heard) {
            missed = heard ? 0 : missed + 1;
        }

        /** It starts silent and fades in. */
        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            boolean kept = missed < MISSES_TO_STOP;
            float step = full / FADE_TICKS;
            volume = kept ? Math.min(full, volume + step) : Math.max(0.0F, volume - step);
            if (!kept && volume <= 0.0F) {
                stop();
            }
        }
    }

    private MachineLoops() {}
}
