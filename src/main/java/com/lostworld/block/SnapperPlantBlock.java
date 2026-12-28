package com.lostworld.block;

import com.lostworld.entity.Dinosaur;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The carnivorous plant: holds on to whatever walks in and bites it. */
public class SnapperPlantBlock extends LostPlantBlock {
	private static final MapCodec<SnapperPlantBlock> CODEC = simpleCodec(SnapperPlantBlock::new);

	public SnapperPlantBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected MapCodec<? extends BushBlock> codec() {
		return CODEC;
	}

	@Override
	protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
		if (entity instanceof LivingEntity && !(entity instanceof Dinosaur)) {
			entity.makeStuckInBlock(state, new Vec3(0.4, 0.75, 0.4));
			if (!level.isClientSide) {
				entity.hurt(level.damageSources().sweetBerryBush(), 2F);
			}
		}
	}
}
