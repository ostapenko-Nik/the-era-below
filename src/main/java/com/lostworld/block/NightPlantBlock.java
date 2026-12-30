package com.lostworld.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** A plant that begins to shine after dusk, one here and one there, and goes out again in the morning. */
public class NightPlantBlock extends LostPlantBlock {
	public static final BooleanProperty LIT = BlockStateProperties.LIT;

	public NightPlantBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(LIT, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(LIT);
	}

	@Override
	protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (state.getValue(LIT) != level.isNight()) {
			level.setBlock(pos, state.setValue(LIT, level.isNight()), UPDATE_CLIENTS);
		}
	}
}
