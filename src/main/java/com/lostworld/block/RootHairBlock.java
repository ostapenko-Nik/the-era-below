package com.lostworld.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.world.level.block.Block;

/** Fine roots that hang in the air. One can climb them. */
public class RootHairBlock extends Block {
	private static final MapCodec<RootHairBlock> CODEC = simpleCodec(RootHairBlock::new);

	public RootHairBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}
}
