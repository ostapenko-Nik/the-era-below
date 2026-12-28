package com.lostworld.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** A chimney on the floor of the Abyss: hot black water pours out of it. */
public class SmokerBlock extends Block {
	public SmokerBlock(Properties properties) {
		super(properties);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (level.getBlockState(pos.above()).isSolidRender(level, pos.above())) {
			return;
		}
		double x = pos.getX() + 0.5;
		double z = pos.getZ() + 0.5;
		for (int i = 0; i < 3; i++) {
			level.addAlwaysVisibleParticle(i == 0 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.SQUID_INK, x + (random.nextDouble() - 0.5) * 0.5, pos.getY() + 1 + random.nextDouble() * 1.5, z + (random.nextDouble() - 0.5) * 0.5,
				(random.nextDouble() - 0.5) * 0.03, 0.12 + random.nextDouble() * 0.08, (random.nextDouble() - 0.5) * 0.03);
		}
		level.addParticle(ParticleTypes.BUBBLE_COLUMN_UP, x, pos.getY() + 1.1, z, 0, 0.1, 0);
		if (random.nextInt(60) == 0) {
			level.playLocalSound(pos, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.BLOCKS, 0.7F, 0.5F, false);
		}
	}
}
