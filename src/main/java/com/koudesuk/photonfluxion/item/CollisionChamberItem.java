package com.koudesuk.photonfluxion.item;

import com.koudesuk.photonfluxion.block.ChamberStructure;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;

/** Places the chamber so the clicked cell becomes its bottom center and the controller sits one block above. */
public class CollisionChamberItem extends MultiblockItem {
    public CollisionChamberItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public BlockPos controller(BlockPlaceContext context) {
        return context.getClickedPos().above();
    }

    @Override
    public AABB room(BlockPos controller) {
        return ChamberStructure.room(controller);
    }
}
