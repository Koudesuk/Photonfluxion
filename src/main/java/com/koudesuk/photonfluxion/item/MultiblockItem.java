package com.koudesuk.photonfluxion.item;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;

/** Places a machine larger than one block, by its controller. */
public abstract class MultiblockItem extends BlockItem {
    protected MultiblockItem(Block block, Properties properties) {
        super(block, properties);
    }

    /** The controller cell a placement with this context uses. */
    public abstract BlockPos controller(BlockPlaceContext context);

    /** The box the whole machine around that controller takes up. */
    public abstract AABB room(BlockPos controller);

    @Override
    public @Nullable BlockPlaceContext updatePlacementContext(BlockPlaceContext context) {
        BlockPos controller = controller(context);
        if (!context.getLevel().getBlockState(controller).canBeReplaced(context)) {
            return null;
        }
        return BlockPlaceContext.at(context, controller, context.getClickedFace());
    }

    /**
     * Whether placing with this context finds room for the whole machine: the same checks {@link BlockItem#place}
     * runs before it places anything (the placement preview shows the answer).
     */
    public boolean fits(BlockPlaceContext context) {
        if (!context.canPlace()) {
            return false;
        }
        BlockPlaceContext placed = updatePlacementContext(context);
        return placed != null && getPlacementState(placed) != null;
    }
}
