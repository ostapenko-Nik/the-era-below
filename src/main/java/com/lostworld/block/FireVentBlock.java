package com.lostworld.block;

import com.lostworld.entity.Dinosaur;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;

/** A crack in the scorched land. Smokes, then hisses for a second and a half, then throws up a pillar of fire. */
public class FireVentBlock extends Block {
	private static final MapCodec<FireVentBlock> CODEC = simpleCodec(FireVentBlock::new);
	/** 0 asleep, 1 hissing, 2 burning. */
	public static final IntegerProperty HEAT = IntegerProperty.create("heat", 0, 2);
	private static final int HEIGHT = 6;

	public FireVentBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(HEAT, 0));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(HEAT);
	}

	@Override
	protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (state.getValue(HEAT) == 0 && level.getBlockState(pos.above()).isAir()) {
			level.setBlock(pos, state.setValue(HEAT, 1), 3);
			level.playSound(null, pos, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 1.2F, 0.5F);
			level.scheduleTick(pos, this, 30);
		}
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (state.getValue(HEAT) == 1) {
			level.setBlock(pos, state.setValue(HEAT, 2), 3);
			level.playSound(null, pos, SoundEvents.BLAZE_SHOOT, SoundSource.BLOCKS, 2F, 0.5F);
			level.scheduleTick(pos, this, 4);
		} else if (state.getValue(HEAT) == 2) {
			for (ServerPlayer player : level.players()) {
				if (player.distanceToSqr(pos.getX(), pos.getY(), pos.getZ()) < 80 * 80) {
					for (int k = 0; k < 4; k++) {
						level.sendParticles(player, k == 3 ? ParticleTypes.LAVA : ParticleTypes.FLAME, true, pos.getX() + 0.5, pos.getY() + 1.2 + k * 1.3, pos.getZ() + 0.5, 7, 0.22, 0.6, 0.22, 0.05);
					}
				}
			}
			for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(0.4, 0, 0.4).expandTowards(0, HEIGHT, 0), e -> !(e instanceof Dinosaur))) {
				if (victim.hurt(level.damageSources().inFire(), 4)) {
					victim.igniteForSeconds(4);
				}
			}
			if (random.nextInt(14) == 0) {
				level.setBlock(pos, state.setValue(HEAT, 0), 3);
			} else {
				level.scheduleTick(pos, this, 4);
			}
		}
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		int heat = state.getValue(HEAT);
		for (int i = 0; i <= heat * 3; i++) {
			level.addParticle(heat == 0 ? ParticleTypes.CAMPFIRE_COSY_SMOKE : ParticleTypes.LARGE_SMOKE, pos.getX() + 0.3 + random.nextDouble() * 0.4, pos.getY() + 1.1, pos.getZ() + 0.3 + random.nextDouble() * 0.4, 0, 0.06 + heat * 0.05, 0);
		}
	}
}
