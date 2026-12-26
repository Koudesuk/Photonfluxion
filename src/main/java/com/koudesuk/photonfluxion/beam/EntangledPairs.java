package com.koudesuk.photonfluxion.beam;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.mojang.serialization.Codec;

import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Where the crystals of every entangled pair are, as far as they are in Entangled Mirrors, in all dimensions and whether
 * those are loaded or not. So a mirror can tell a crystal that is in no mirror from one that is only not loaded, and knows
 * where to look for it. Saved with the overworld; server thread only.
 */
public final class EntangledPairs extends SavedData {
    public static final Codec<EntangledPairs> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, GlobalPos.CODEC.listOf())
            .fieldOf("pairs").codec().xmap(EntangledPairs::new, EntangledPairs::toMap);
    private static final SavedDataType<EntangledPairs> TYPE = new SavedDataType<>(Photonfluxion.id("entangled_pairs"), EntangledPairs::new, CODEC);

    private final Map<UUID, Set<GlobalPos>> mirrors = new HashMap<>();

    public EntangledPairs() {}

    private EntangledPairs(Map<UUID, List<GlobalPos>> saved) {
        saved.forEach((pair, at) -> mirrors.put(pair, new LinkedHashSet<>(at)));
    }

    private Map<UUID, List<GlobalPos>> toMap() {
        Map<UUID, List<GlobalPos>> map = new HashMap<>();
        mirrors.forEach((pair, at) -> map.put(pair, List.copyOf(at)));
        return map;
    }

    public static EntangledPairs of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    /** The mirror at {@code mirror} holds a crystal of that pair. */
    public void add(UUID pair, GlobalPos mirror) {
        if (mirrors.computeIfAbsent(pair, p -> new LinkedHashSet<>()).add(mirror)) {
            setDirty();
        }
    }

    public void remove(UUID pair, GlobalPos mirror) {
        Set<GlobalPos> at = mirrors.get(pair);
        if (at != null && at.remove(mirror)) {
            if (at.isEmpty()) {
                mirrors.remove(pair);
            }
            setDirty();
        }
    }

    /** The mirrors that hold a crystal of that pair, except for the one at {@code mirror}. */
    public List<GlobalPos> others(UUID pair, GlobalPos mirror) {
        List<GlobalPos> others = new ArrayList<>(mirrors.getOrDefault(pair, Set.of()));
        others.remove(mirror);
        return others;
    }
}
