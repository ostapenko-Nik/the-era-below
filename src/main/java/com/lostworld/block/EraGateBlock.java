package com.lostworld.block;

import com.lostworld.Eras;
import com.lostworld.world.EraGate;
import com.lostworld.world.Fate;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;

/** Light the colour of amber between old stones: the way into another age, and back. */
public class EraGateBlock extends GlacierGateBlock {
	public EraGateBlock(Properties properties) {
		super(properties);
	}

	@Override
	public DimensionTransition getPortalDestination(ServerLevel level, Entity entity, BlockPos pos) {
		ServerLevel to = level.getServer().getLevel(level.dimension() == Eras.LEVEL ? Level.OVERWORLD : Eras.LEVEL);
		Fate.Way way = to == null ? null : EraGate.through(level, to, pos);
		return way == null ? null : new DimensionTransition(to, way.spot(), Vec3.ZERO, way.yaw(), 0, DimensionTransition.PLACE_PORTAL_TICKET.then(one -> {
			one.level().playSound(null, one.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.5F, 0.4F);
			one.setPortalCooldown();
		}));
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (random.nextInt(3) == 0) {
			level.addParticle(random.nextInt(3) == 0 ? ParticleTypes.SMALL_FLAME : random.nextBoolean() ? ParticleTypes.SNOWFLAKE : ParticleTypes.WAX_ON, pos.getX() + random.nextDouble(), pos.getY() + random.nextDouble(), pos.getZ() + random.nextDouble(),
				(random.nextDouble() - 0.5) * 0.05, 0.02, (random.nextDouble() - 0.5) * 0.05);
		}
	}
}
