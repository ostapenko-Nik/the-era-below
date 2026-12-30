package com.lostworld.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** One of the four signs: 0 the root, 1 the moss, 2 the ember, 3 the tide. */
public class SignReliefBlock extends Block {
	public static final IntegerProperty SIGN = IntegerProperty.create("sign", 0, 3);

	public SignReliefBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(SIGN, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(SIGN);
	}
}
