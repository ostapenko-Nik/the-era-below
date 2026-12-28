package com.lostworld.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** Lights the cavern without giving itself away: it wears the look of whatever ice lies around it. */
public class SunlitIceBlock extends Block {
	/** 0 ancient ice, 1 packed ice, 2 blue ice. */
	public static final IntegerProperty LOOK = IntegerProperty.create("look", 0, 2);

	public SunlitIceBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(LOOK, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(LOOK);
	}
}
