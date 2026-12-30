package com.lostworld.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Stone full of holes, with a wind in it that carries gliders and flyers up to the islands. */
public class WindVentBlock extends Block {
	private static final MapCodec<WindVentBlock> CODEC = simpleCodec(WindVentBlock::new);

	public WindVentBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (!level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()) {
			return;
		}
		double x = pos.getX() + random.nextDouble();
		double z = pos.getZ() + random.nextDouble();
		level.addParticle(ParticleTypes.CLOUD, x, pos.getY() + 1.1 + random.nextInt(14), z, 0, 0.5 + random.nextDouble() * 0.4, 0);
		level.addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, x, pos.getY() + 1.2, z, 0, 0.16, 0);
		if (random.nextInt(14) == 0) {
			level.playLocalSound(x, pos.getY(), z, SoundEvents.ELYTRA_FLYING, SoundSource.BLOCKS, 0.12F, 1.5F, false);
		}
	}
}
