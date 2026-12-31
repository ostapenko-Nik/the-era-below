package com.lostworld.block;

import com.lostworld.Deep;
import com.lostworld.LostWorld;
import com.lostworld.world.DeepGate;
import com.lostworld.world.Fate;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;

/** Water so dark that nothing comes back from it: the way from the Abyss to what lies below, and back. */
public class RiftGateBlock extends GlacierGateBlock implements LiquidBlockContainer {
	public RiftGateBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected FluidState getFluidState(BlockState state) {
		return Fluids.WATER.getSource(false);
	}

	@Override
	public boolean canPlaceLiquid(Player player, BlockGetter level, BlockPos pos, BlockState state, Fluid fluid) {
		return false;
	}

	@Override
	public boolean placeLiquid(LevelAccessor level, BlockPos pos, BlockState state, FluidState fluid) {
		return false;
	}

	@Override
	public DimensionTransition getPortalDestination(ServerLevel level, Entity entity, BlockPos pos) {
		ServerLevel to = level.getServer().getLevel(level.dimension() == Deep.LEVEL ? LostWorld.SEA_LEVEL : Deep.LEVEL);
		Fate.Way way = to == null ? null : DeepGate.through(to, pos, entity instanceof com.lostworld.entity.Bathyscaphe);
		return way == null ? null : new DimensionTransition(to, way.spot(), Vec3.ZERO, way.yaw(), 0, DimensionTransition.PLACE_PORTAL_TICKET.then(one -> {
			one.level().playSound(null, one.blockPosition(), SoundEvents.CONDUIT_ACTIVATE, SoundSource.PLAYERS, 1.5F, 0.5F);
			one.setPortalCooldown();
		}));
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (random.nextInt(4) == 0) {
			level.addParticle(random.nextInt(3) == 0 ? ParticleTypes.GLOW_SQUID_INK : ParticleTypes.BUBBLE, pos.getX() + random.nextDouble(), pos.getY() + random.nextDouble(), pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 1.6,
				(random.nextDouble() - 0.5) * 0.04, 0.02, (random.nextDouble() - 0.5) * 0.08);
		}
	}
}
