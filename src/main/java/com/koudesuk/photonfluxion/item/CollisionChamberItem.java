package com.koudesuk.photonfluxion.item;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;

/** Places the chamber so the clicked cell becomes its bottom center and the controller sits one block above. */
public class CollisionChamberItem extends BlockItem {
    public CollisionChamberItem(Block block, Properties properties) {
        super(block, properties);
    }

    /** The controller cell a placement with this context uses, the center of the 3x3x3 cube. */
    public static BlockPos controller(BlockPlaceContext context) {
        return context.getClickedPos().above();
    }

    @Override
    public @Nullable BlockPlaceContext updatePlacementContext(BlockPlaceContext context) {
        BlockPos controller = controller(context);
        if (!context.getLevel().getBlockState(controller).canBeReplaced(context)) {
            return null;
        }
        return BlockPlaceContext.at(context, controller, context.getClickedFace());
    }

    /**
     * Whether placing with this context finds room for the whole chamber: the same checks {@link BlockItem#place}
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
