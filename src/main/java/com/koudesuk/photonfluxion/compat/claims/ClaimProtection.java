package com.koudesuk.photonfluxion.compat.claims;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.Photonfluxion;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.fml.ModList;

/**
 * Asks every installed claim mod whether a machine owner may affect a position. The claim mods are optional
 * (compile only): each checker class is only loaded when its mod is present.
 */
public final class ClaimProtection {
    /** One claim mod. */
    public interface Checker {
        boolean mayAffect(ServerLevel level, UUID owner, BlockPos pos);
    }

    private static @Nullable List<Checker> checkers;

    /** True when nothing forbids it; machines without an owner (placed before owners were recorded) are free. */
    public static boolean mayAffect(ServerLevel level, @Nullable UUID owner, BlockPos pos) {
        if (owner == null) {
            return true;
        }
        for (Checker checker : checkers()) {
            if (!checker.mayAffect(level, owner, pos)) {
                return false;
            }
        }
        return true;
    }

    private static List<Checker> checkers() {
        if (checkers == null) {
            List<Checker> found = new ArrayList<>();
            if (ModList.get().isLoaded("ftbchunks")) {
                found.add(new FtbChunksChecker());
            }
            if (ModList.get().isLoaded("openpartiesandclaims")) {
                found.add(new OpenPacChecker());
            }
            if (!found.isEmpty()) {
                Photonfluxion.LOGGER.info("Photon beams respect claims of {} claim mod(s)", found.size());
            }
            checkers = List.copyOf(found);
        }
        return checkers;
    }

    private ClaimProtection() {}
}
