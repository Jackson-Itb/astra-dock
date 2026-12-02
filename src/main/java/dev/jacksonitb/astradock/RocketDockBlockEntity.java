package dev.jacksonitb.astradock;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Create only opens a fluid pipe toward a neighbor that has a block entity.
 * The dock itself stores nothing. The entity exists so pipes will attach.
 */
public class RocketDockBlockEntity extends BlockEntity {
    public RocketDockBlockEntity(BlockPos pos, BlockState state) {
        super(AstraDock.ROCKET_DOCK_BE.get(), pos, state);
    }
}
