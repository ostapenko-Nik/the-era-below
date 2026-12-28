package com.lostworld.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Steams and bubbles in the hot springs. Whoever bathes near it slowly heals. */
public class SteamVentBlock extends Block {
	private static final MapCodec<SteamVentBlock> CODEC = simpleCodec(SteamVentBlock::new);

	public SteamVentBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		double x = pos.getX() + random.nextDouble();
		double z = pos.getZ() + random.nextDouble();
		if (level.getFluidState(pos.above()).is(FluidTags.WATER)) {
			for (int i = 0; i < 3; i++) {
				level.addParticle(ParticleTypes.BUBBLE_COLUMN_UP, x, pos.getY() + 1.1, z, 0, 0.04, 0);
			}
			level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, x, pos.getY() + 2.1, z, 0, 0.05, 0);
			if (random.nextInt(12) == 0) {
				level.playLocalSound(x, pos.getY(), z, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.BLOCKS, 0.5F, 0.8F, false);
			}
		} else if (random.nextInt(3) == 0) {
			level.addParticle(ParticleTypes.CLOUD, x, pos.getY() + 1.1, z, 0, 0.09, 0);
		}
	}

	/** Called every other second for each player. */
	public static void bathe(Player player) {
		if (!player.isInWater()) {
			return;
		}
		for (BlockPos pos : BlockPos.betweenClosed(player.blockPosition().offset(-6, -4, -6), player.blockPosition().offset(6, 2, 6))) {
			if (player.level().getBlockState(pos).getBlock() instanceof SteamVentBlock) {
				player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 0, true, true, true));
				return;
			}
		}
	}
}
