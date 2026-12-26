package com.koudesuk.photonfluxion.item;

import com.koudesuk.photonfluxion.block.RiderStructure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;

/**
 * Places the platform around the clicked cell. Clicked on the side of a block, the platform moves out by one, so that its
 * edge touches that block: that is how it goes next to a Condenser or a Mirror.
 */
public class PhotonRiderItem extends MultiblockItem {
    public PhotonRiderItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public BlockPos controller(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        boolean beside = face.getAxis().isHorizontal() && !context.replacingClickedOnBlock();
        return beside ? context.getClickedPos().relative(face) : context.getClickedPos();
    }

    @Override
    public AABB room(BlockPos controller) {
        return RiderStructure.room(controller);
    }
}
