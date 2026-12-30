package com.lostworld.block;

import com.lostworld.LostWorld;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Lava with a skin on it. In a few minutes it is rock, and in some of that rock is ore. */
public class CoolingLavaBlock extends Block {
	public CoolingLavaBlock(Properties properties) {
		super(properties);
	}

	@Override
	public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
		if (!entity.isSteppingCarefully() && entity instanceof LivingEntity && !(entity instanceof com.lostworld.entity.Boss)) {
			entity.hurt(level.damageSources().hotFloor(), 1);
		}
		super.stepOn(level, pos, state, entity);
	}

	@Override
	protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (random.nextInt(3) > 0) {
			return;
		}
		int luck = random.nextInt(100);
		level.setBlockAndUpdate(pos, (luck < 9 ? LostWorld.DEEPSLATE_AMBERITE_ORE : luck < 13 ? Blocks.DEEPSLATE_GOLD_ORE : luck < 18 ? Blocks.DEEPSLATE_IRON_ORE : luck < 20 ? Blocks.DEEPSLATE_DIAMOND_ORE
			: luck < 45 ? Blocks.BASALT : luck < 60 ? Blocks.BLACKSTONE : Blocks.SMOOTH_BASALT).defaultBlockState());
		level.playSound(null, pos, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.4F, 0.7F);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (random.nextInt(5) == 0 && level.isEmptyBlock(pos.above())) {
			level.addParticle(random.nextInt(4) == 0 ? ParticleTypes.LAVA : ParticleTypes.SMOKE, pos.getX() + random.nextDouble(), pos.getY() + 1.05, pos.getZ() + random.nextDouble(), 0, 0.02, 0);
		}
	}
}
