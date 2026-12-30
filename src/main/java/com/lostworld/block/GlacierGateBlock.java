package com.lostworld.block;

import com.lostworld.Glacier;
import com.lostworld.world.Fate;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Portal;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Ice that has turned to light: the way to the temple and back. */
public class GlacierGateBlock extends Block implements Portal {
	public GlacierGateBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return Shapes.empty();
	}

	@Override
	protected boolean skipRendering(BlockState state, BlockState by, Direction side) {
		return by.is(this) || super.skipRendering(state, by, side);
	}

	@Override
	protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
		if (!entity.isPassenger() && !entity.isSpectator() && entity.canUsePortal(false) && !(entity instanceof net.minecraft.world.entity.item.FallingBlockEntity)) {
			entity.setAsInsidePortal(this, pos);
		}
	}

	@Override
	public DimensionTransition getPortalDestination(ServerLevel level, Entity entity, BlockPos pos) {
		boolean down = level.dimension() != Glacier.LEVEL;
		ServerLevel to = level.getServer().getLevel(down ? Glacier.LEVEL : Level.OVERWORLD);
		Fate.Way way = to == null ? null : down ? Fate.in(level, pos) : Fate.out(to, pos);
		return way == null ? null : new DimensionTransition(to, way.spot(), Vec3.ZERO, way.yaw(), 0, DimensionTransition.PLACE_PORTAL_TICKET.then(one ->
			one.level().playSound(null, one.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.5F, 0.5F)));
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (random.nextInt(3) == 0) {
			level.addParticle(random.nextInt(4) == 0 ? ParticleTypes.END_ROD : ParticleTypes.SNOWFLAKE, pos.getX() + random.nextDouble(), pos.getY() + random.nextDouble(), pos.getZ() + random.nextDouble(), (random.nextDouble() - 0.5) * 0.06, 0.02, (random.nextDouble() - 0.5) * 0.06);
		}
	}
}
