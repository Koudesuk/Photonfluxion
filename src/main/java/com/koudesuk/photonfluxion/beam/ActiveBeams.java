package com.koudesuk.photonfluxion.beam;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import com.koudesuk.photonfluxion.blockentity.BeamEmitterBlockEntity;

import net.minecraft.world.level.Level;

/** Server-side index of loaded beam emitters per level, used to build detector snapshots. Server thread only. */
public final class ActiveBeams {
    private static final Map<Level, Set<BeamEmitterBlockEntity>> EMITTERS = new WeakHashMap<>();

    public static void add(Level level, BeamEmitterBlockEntity emitter) {
        EMITTERS.computeIfAbsent(level, l -> new LinkedHashSet<>()).add(emitter);
    }

    public static void remove(Level level, BeamEmitterBlockEntity emitter) {
        Set<BeamEmitterBlockEntity> set = EMITTERS.get(level);
        if (set != null) {
            set.remove(emitter);
        }
    }

    public static Collection<BeamEmitterBlockEntity> in(Level level) {
        return EMITTERS.getOrDefault(level, Collections.emptySet());
    }

    private ActiveBeams() {}
}
