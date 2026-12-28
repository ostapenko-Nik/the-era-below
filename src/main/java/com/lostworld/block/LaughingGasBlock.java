package com.lostworld.block;

import com.lostworld.LostWorld;
import com.lostworld.entity.Dinosaur;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AirBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Spore fog on the chasm floor. A pathfinder hood keeps it out. */
public class LaughingGasBlock extends AirBlock {
	private static final MapCodec<LaughingGasBlock> CODEC = simpleCodec(LaughingGasBlock::new);

	public LaughingGasBlock(Properties properties) {
		super(properties);
	}

	@Override
	@SuppressWarnings({"unchecked", "rawtypes"})
	public MapCodec codec() {
		return CODEC;
	}

	@Override
	protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
		if (level.isClientSide || level.getGameTime() % 20 != 0 || !(entity instanceof LivingEntity living) || entity instanceof Dinosaur) {
			return;
		}
		if (living.getItemBySlot(EquipmentSlot.HEAD).is(LostWorld.PATHFINDER_HELMET)) {
			return;
		}
		living.addEffect(new MobEffectInstance(MobEffects.POISON, 60));
		living.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 80));
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (random.nextInt(5) == 0) {
			level.addParticle(ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, 0.36F, 0.62F, 0.42F),
				pos.getX() + random.nextDouble(), pos.getY() + random.nextDouble(), pos.getZ() + random.nextDouble(), 0, 0.02, 0);
		}
		if (random.nextInt(60) == 0) {
			level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE,
				pos.getX() + random.nextDouble(), pos.getY() + random.nextDouble(), pos.getZ() + random.nextDouble(), 0, 0.03, 0);
		}
	}

	@Override
	protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
		return true;
	}
}
