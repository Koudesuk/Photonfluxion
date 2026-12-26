package com.koudesuk.photonfluxion.beam;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.block.RiderStructure;
import com.koudesuk.photonfluxion.compat.claims.ClaimProtection;
import com.koudesuk.photonfluxion.config.PhotonConfig;
import com.koudesuk.photonfluxion.registry.ModDamageTypes;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Burns living entities whose hitbox actually intersects a beam segment (not merely nearby).
 * Item entities are never touched. Each entity is hit at most once per beam per application;
 * stacking of several beams is bounded by vanilla's hurt invulnerability window. Entities standing in a claim
 * the machine's owner has no access to (FTB Chunks, Open Parties and Claims) are spared.
 */
public final class BeamDamage {
    public static boolean appliesTo(BeamKind kind) {
        return PhotonConfig.BEAM_DAMAGE_ENABLED.getAsBoolean()
                && (kind == BeamKind.CONDENSED || PhotonConfig.BEAM_WEAK_DAMAGE.getAsBoolean());
    }

    public static void apply(ServerLevel level, BeamPath path, @Nullable UUID owner) {
        Set<Entity> done = new HashSet<>();
        List<Vec3> points = path.points();

        for (int i = 0; i + 1 < points.size(); i++) {
            Vec3 a = points.get(i);
            Vec3 b = points.get(i + 1);
            // the box around a long slanting leg is mostly not beam: what the beam misses is out before anything else is asked
            for (Entity entity : level.getEntities((Entity) null, new AABB(a, b).inflate(0.5),
                    e -> e instanceof LivingEntity && e.getBoundingBox().clip(a, b).isPresent() && burnable(e))) {
                if (mayBurn(level, entity, owner) && done.add(entity)) {
                    burn(level, entity);
                }
            }
        }
    }

    /**
     * Sparks of two beams annihilating at {@code center} ({@link BeamCrossings}): burns the living entities whose
     * hitbox is within {@code radius}, when the owners of both beams may affect them.
     */
    public static void burst(ServerLevel level, Vec3 center, double radius, @Nullable UUID ownerA, @Nullable UUID ownerB) {
        for (Entity entity : level.getEntities((Entity) null, new AABB(center, center).inflate(radius), BeamDamage::burnable)) {
            if (entity.getBoundingBox().distanceToSqr(center) <= radius * radius
                    && mayBurn(level, entity, ownerA) && mayBurn(level, entity, ownerB)) {
                burn(level, entity);
            }
        }
    }

    /** Living things, unless they stand on a Photon Rider: the beam that leaves from there crosses the platform. */
    private static boolean burnable(Entity entity) {
        return entity instanceof LivingEntity && entity.isAlive() && !RiderStructure.shelters(entity.level(), entity.blockPosition());
    }

    private static boolean mayBurn(ServerLevel level, Entity entity, @Nullable UUID owner) {
        boolean allowed = entity instanceof Player ? PhotonConfig.BEAM_DAMAGE_PLAYERS.getAsBoolean() : PhotonConfig.BEAM_DAMAGE_MOBS.getAsBoolean();
        return allowed && ClaimProtection.mayAffect(level, owner, entity.blockPosition());
    }

    private static void burn(ServerLevel level, Entity entity) {
        int ignite = PhotonConfig.BEAM_IGNITE_SECONDS.getAsInt();
        if (entity.hurtServer(level, level.damageSources().source(ModDamageTypes.PHOTON_BEAM), PhotonConfig.BEAM_DAMAGE.get().floatValue())
                && ignite > 0) {
            entity.igniteForSeconds(ignite);
        }
    }

    private BeamDamage() {}
}
