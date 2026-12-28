package com.lostworld.block;

import com.lostworld.entity.Dinosaur;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Cracked rock that gives way a moment after it has been stepped on. Sneaking is safe. */
public class CrumblingBasaltBlock extends Block {
	private static final MapCodec<CrumblingBasaltBlock> CODEC = simpleCodec(CrumblingBasaltBlock::new);

	public CrumblingBasaltBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
		if (!level.isClientSide && entity instanceof LivingEntity && !(entity instanceof Dinosaur) && !entity.isSteppingCarefully()
			&& !level.getBlockTicks().hasScheduledTick(pos, this)) {
			level.playSound(null, pos, SoundEvents.BASALT_BREAK, SoundSource.BLOCKS, 1F, 0.6F);
			level.scheduleTick(pos, this, 14);
		}
		super.stepOn(level, pos, state, entity);
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (FallingBlock.isFree(level.getBlockState(pos.below()))) {
			FallingBlockEntity.fall(level, pos, state).disableDrop();
		} else {
			level.destroyBlock(pos, false);
		}
	}
}
