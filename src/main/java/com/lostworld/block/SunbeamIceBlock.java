package com.lostworld.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

public class SunbeamIceBlock extends BaseEntityBlock {
	private static final MapCodec<SunbeamIceBlock> CODEC = simpleCodec(SunbeamIceBlock::new);

	public SunbeamIceBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(SunlitIceBlock.LOOK, 0));
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return CODEC;
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new SunbeamIceBlockEntity(pos, state);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(SunlitIceBlock.LOOK);
	}
}
