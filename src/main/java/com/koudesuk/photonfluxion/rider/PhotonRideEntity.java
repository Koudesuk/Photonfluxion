package com.koudesuk.photonfluxion.rider;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.registry.ModEntities;
import com.koudesuk.photonfluxion.registry.ModSounds;
import com.koudesuk.photonfluxion.registry.ModTicketTypes;
import com.koudesuk.photonfluxion.registry.ModTriggers;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.neoforged.neoforge.entity.IEntityWithComplexSpawn;
import net.neoforged.neoforge.event.entity.EntityInvulnerabilityCheckEvent;

/**
 * Carries one player along the beams as a ball of light ({@link RidePath}). Being a passenger keeps the server from
 * questioning the speed, and the player from moving. The ride always goes to its end: sneaking does not stop it, and one who
 * logs out on the way finishes it after logging in again. What it looks like is up to the client ({@code client.RiderOrbs}).
 * <p>
 * It crosses terrain that is not loaded. The server reads only the chunks the rider passes through, just before they get
 * there, and keeps none. Their client is sent an entity only together with the terrain around it, which cannot keep up with
 * this speed, so it carries the ride on by itself in between ({@link #again}, {@code client.RiderView}).
 */
public class PhotonRideEntity extends Entity implements IEntityWithComplexSpawn {
    /** Most lights of the trail left behind in one tick. */
    private static final int MAX_TRAIL = 40;
    /** Lights drawn into the ball in every tick in which the player turns into it. */
    private static final int GATHERING_LIGHTS = 4;
    /** About how far an end rod particle gets for every block per tick it starts with. */
    private static final double PARTICLE_REACH = 11.0;
    private static final int LANDING_LIGHTS = 16;
    private static final float ARRIVAL_VOLUME = 0.7F;
    /** Ticks before the rider gets to a chunk in which it is read. */
    private static final int READ_AHEAD = 60;
    /** Chunks around the landing that are read too, so that there is something to stand on. */
    private static final int LANDING_RADIUS = 3;
    /** Most ticks a rider who has arrived is held until their client knows the ground there. */
    private static final int LANDING_PATIENCE = 100;

    /** Null only for one that was not made by {@link #carry}: it goes away at once. */
    private @Nullable RidePath path;
    private int age;
    /** How many players set off together: on the beam their lights are one. */
    private int riders = 1;
    /** Server: up to which tick of the ride the chunks have been asked for. */
    private int read;
    private int waited;
    /** Set when the rider got off, and not only the ride was taken away under them. */
    private boolean over;

    public PhotonRideEntity(EntityType<? extends PhotonRideEntity> type, Level level) {
        super(type, level);
    }

    /** Sends the player on that ride, as one of {@code riders}. Returns false when they cannot take it. */
    public static boolean carry(ServerPlayer player, RidePath path, int riders) {
        if (player.containerMenu != player.inventoryMenu) {
            player.closeContainer();
        }
        PhotonRideEntity ride = new PhotonRideEntity(ModEntities.PHOTON_RIDE.get(), player.level());
        ride.path = path;
        ride.riders = riders;
        ride.setPos(path.start());
        return player.level().addFreshEntity(ride) && player.startRiding(ride, true, true);
    }

    /** Nothing harms a rider, the beam least of all. */
    public static void protectRiders(EntityInvulnerabilityCheckEvent event) {
        if (event.getEntity().getVehicle() instanceof PhotonRideEntity && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            event.setInvulnerable(true);
        }
    }

    /** Whether somebody on a ride is looking or moving: the machines their beam goes through do not stand in their way. */
    public static boolean carries(CollisionContext context) {
        return context instanceof EntityCollisionContext of && of.getEntity() != null && of.getEntity().getVehicle() instanceof PhotonRideEntity;
    }

    public @Nullable RidePath path() {
        return path;
    }

    public int riders() {
        return riders;
    }

    /** How long the ride has been going on, for {@link RidePath}: {@code partialTick} of the way from the last tick to this one. */
    public double time(double partialTick) {
        return age - 1 + partialTick;
    }

    public boolean landed() {
        return path == null || age >= path.ticks();
    }

    /** Whether the rider got off. If they did not and it is gone, their client only lost sight of it. */
    public boolean isOver() {
        return over;
    }

    @Override
    protected void addPassenger(Entity passenger) {
        super.addPassenger(passenger);
        over = false;
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        over |= !isRemoved();
    }

    /** Client: this ride once more, to go on with after the server took it away on the way. */
    public PhotonRideEntity again() {
        PhotonRideEntity again = new PhotonRideEntity(ModEntities.PHOTON_RIDE.get(), level());
        // what the server says about the ride goes for this one
        again.setId(getId());
        again.setUUID(getUUID());
        again.setPos(position());
        again.goOnFrom(this);
        return again;
    }

    /** Client: no step back when the server sends a ride again that went on here in the meantime. */
    public void goOnFrom(PhotonRideEntity before) {
        path = before.path;
        riders = before.riders;
        age = Math.max(age, before.age);
    }

    @Override
    public void tick() {
        if (level() instanceof ServerLevel level) {
            serverTick(level);
        } else if (path != null && !landed()) {
            Vec3 before = path.light(age);
            advance(path);
            shine(path, before);
        }
    }

    private void serverTick(ServerLevel level) {
        if (path == null || getPassengers().isEmpty()) {
            discard();
            return;
        }
        // holding the sneak key would get them off
        if (getFirstPassenger() instanceof Player player) {
            player.setShiftKeyDown(false);
        }
        if (landed()) {
            if (seesLanding(level) || ++waited > LANDING_PATIENCE) {
                land(level, path);
            }
            return;
        }
        readAhead(level, path);
        advance(path);
        if (getFirstPassenger() instanceof ServerPlayer player) {
            // the chunks that tick go with the player, but by themselves only as fast as their client sends word
            positionRider(player);
            level.getChunkSource().move(player);
        }
    }

    /** Has the chunks on the way read in time: a player who gets to one that is not there holds up the whole server. */
    private void readAhead(ServerLevel level, RidePath path) {
        int until = Math.min(age + READ_AHEAD, path.ticks());
        for (int tick = Math.max(read, age) + 1; tick <= until; tick++) {
            level.getChunkSource().addTicketWithRadius(ModTicketTypes.PHOTON_RIDE.get(),
                    ChunkPos.containing(BlockPos.containing(path.feet(tick))), tick == path.ticks() ? LANDING_RADIUS : 0);
        }
        read = until;
    }

    private boolean seesLanding(ServerLevel level) {
        return !(getFirstPassenger() instanceof ServerPlayer player)
                || level.getChunkSource().chunkMap.isChunkTracked(player, chunkPosition().x(), chunkPosition().z());
    }

    /** The rider is themselves again and gets off, with a sound; together those of all who arrive now are as loud as one. */
    private void land(ServerLevel level, RidePath path) {
        if (getFirstPassenger() instanceof ServerPlayer player) {
            ModTriggers.PHOTON_RIDE.get().trigger(player, RidePath.length(path.beam()));
        }
        ejectPassengers();
        Vec3 at = path.end();
        level.playSound(null, at.x, at.y, at.z, ModSounds.RIDER_ARRIVE.get(), SoundSource.BLOCKS, ARRIVAL_VOLUME / riders, 1.0F);
    }

    private void advance(RidePath path) {
        age++;
        setPos(path.feet(age));
    }

    // ---- lights ----------------------------------------------------------------------------------------------------------

    /** Lights that gather where the rider turns into light, a trail along the beam, and a burst where they land. */
    private void shine(RidePath path, Vec3 before) {
        Vec3 now = path.light(age);
        if (age <= path.morph() / 2) {
            for (int i = 0; i < GATHERING_LIGHTS; i++) {
                Vec3 off = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
                light(now.add(off), off.scale(-1.0 / PARTICLE_REACH));
            }
        } else if (age <= path.offBeam()) {
            int lights = Mth.clamp(Mth.ceil(before.distanceTo(now)), 1, MAX_TRAIL);
            for (int i = 0; i < lights; i++) {
                Vec3 off = new Vec3(random.triangle(0.0, 0.2), random.triangle(0.0, 0.2), random.triangle(0.0, 0.2));
                light(before.lerp(now, (i + random.nextDouble()) / lights).add(off), Vec3.ZERO);
            }
        } else if (age == Mth.ceil(path.offBeam() + path.morph() / 2.0)) {
            for (int i = 0; i < LANDING_LIGHTS; i++) {
                double angle = i * Mth.TWO_PI / LANDING_LIGHTS;
                light(now, new Vec3(Math.cos(angle), 0.0, Math.sin(angle)).scale(1.5 / PARTICLE_REACH));
            }
        }
    }

    private void light(Vec3 at, Vec3 speed) {
        level().addParticle(ParticleTypes.END_ROD, at.x, at.y, at.z, speed.x, speed.y, speed.z);
    }

    // ---- riding --------------------------------------------------------------------------------------------------------

    /** The rider's feet are where the ride is, whatever the usual seat height. */
    @Override
    protected void positionRider(Entity passenger, MoveFunction moveFunction) {
        moveFunction.accept(passenger, getX(), getY(), getZ());
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        return path == null ? super.getDismountLocationForPassenger(passenger) : path.end();
    }

    @Override
    public boolean shouldRiderSit() {
        return false;
    }

    /** Like a player: the ride may be ahead of the chunks that tick entities. */
    @Override
    public boolean isAlwaysTicking() {
        return true;
    }

    // ---- being nothing else ----------------------------------------------------------------------------------------------

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    @Override
    public boolean isIgnoringBlockTriggers() {
        return true;
    }

    @Override
    public PushReaction getPistonPushReaction() {
        return PushReaction.IGNORE;
    }

    // ---- data ------------------------------------------------------------------------------------------------------------

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder entityData) {}

    /** Saved with a player who logs out on the way (the server also refuses to seat players on what cannot be saved). */
    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        path = input.read("path", RidePath.CODEC).orElse(null);
        age = input.getIntOr("age", 0);
        riders = Math.max(1, input.getIntOr("riders", 1));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.storeNullable("path", RidePath.CODEC, path);
        output.putInt("age", age);
        output.putInt("riders", riders);
    }

    @Override
    public void writeSpawnData(RegistryFriendlyByteBuf buffer) {
        buffer.writeNullable(path, RidePath.STREAM_CODEC);
        buffer.writeVarInt(age);
        buffer.writeVarInt(riders);
    }

    @Override
    public void readSpawnData(RegistryFriendlyByteBuf buffer) {
        path = buffer.readNullable(RidePath.STREAM_CODEC);
        age = Math.max(age, buffer.readVarInt());
        riders = buffer.readVarInt();
    }
}
