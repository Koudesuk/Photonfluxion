package com.koudesuk.photonfluxion.block;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.FluidType;

/** Liquid Photon is light: it neither pushes, carries nor drowns anybody, and they walk and fall through it as through air. */
public class LiquidPhotonType extends FluidType {
    private static final float AIR_SPEED = 0.02F;
    private static final double AIR_DRAG = 0.91;
    private static final double FALL_DRAG = 0.98;

    public LiquidPhotonType() {
        super(Properties.create().lightLevel(15).canPushEntity(false).canSwim(false).canDrown(false)
                .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL).sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY));
    }

    /**
     * Without this nobody inside could move at all, not even fall: NeoForge only knows how to move in fluids that are
     * like water. These are the rules of moving through air, which {@link LivingEntity} keeps private.
     */
    @Override
    public boolean move(LivingEntity entity, Vec3 input, double gravity) {
        if (entity.isInWater() || entity.isInLava()) {
            return false; // touching both: vanilla's fluid decides
        }
        boolean grounded = entity.onGround();
        if (grounded && entity.isJumping() && entity.getFluidTypeHeight(this) > entity.getFluidJumpThreshold()) {
            entity.jumpFromGround(); // this deep in a fluid the game only tries to swim up, too weak to leave the ground
        }
        BlockPos floor = entity.getBlockPosBelowThatAffectsMyMovement();
        float friction = grounded ? entity.level().getBlockState(floor).getFriction(entity.level(), floor, entity) : 1.0F;
        entity.moveRelative(grounded ? entity.getSpeed() * 0.216F / (friction * friction * friction) : AIR_SPEED, input);
        entity.move(MoverType.SELF, entity.getDeltaMovement());
        Vec3 moved = entity.getDeltaMovement();
        double drag = friction * AIR_DRAG;
        entity.setDeltaMovement(moved.x * drag, (moved.y - gravity) * FALL_DRAG, moved.z * drag);
        return true;
    }
}
