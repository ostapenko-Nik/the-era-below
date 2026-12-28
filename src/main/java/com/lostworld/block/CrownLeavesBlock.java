package com.lostworld.block;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Leaves of the giant crowns. Where two blocks touch only one of the two faces is drawn, which saves almost half of a forest. */
public class CrownLeavesBlock extends LeavesBlock {
	public CrownLeavesBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected boolean skipRendering(BlockState state, BlockState neighbour, Direction side) {
		return neighbour.is(this) && side.getAxisDirection() == Direction.AxisDirection.NEGATIVE || super.skipRendering(state, neighbour, side);
	}
}
