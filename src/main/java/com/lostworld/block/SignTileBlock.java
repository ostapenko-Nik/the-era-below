package com.lostworld.block;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Floor of the hall of steps. The wrong sign is gone the moment somebody stands on it, and back a little later. */
public class SignTileBlock extends SignReliefBlock {
	public static final BooleanProperty SAFE = BooleanProperty.create("safe");
	public static final BooleanProperty OPEN = BooleanProperty.create("open");

	public SignTileBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(SIGN, 0).setValue(SAFE, true).setValue(OPEN, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(SIGN, SAFE, OPEN);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return state.getValue(OPEN) ? Shapes.empty() : Shapes.block();
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return state.getValue(OPEN) ? RenderShape.INVISIBLE : RenderShape.MODEL;
	}

	@Override
	public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
		if (level instanceof ServerLevel server && !state.getValue(SAFE) && !state.getValue(OPEN) && entity instanceof LivingEntity) {
			List<BlockPos> slab = new ArrayList<>(List.of(pos));
			for (int i = 0; i < slab.size() && slab.size() < 16; i++) {
				for (Direction side : Direction.Plane.HORIZONTAL) {
					BlockPos next = slab.get(i).relative(side);
					if (level.getBlockState(next) == state && !slab.contains(next)) {
						slab.add(next);
					}
				}
			}
			for (BlockPos one : slab) {
				level.setBlock(one, state.setValue(OPEN, true), UPDATE_CLIENTS);
				server.scheduleTick(one, this, 60);
				server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), one.getX() + 0.5, one.getY() + 0.8, one.getZ() + 0.5, 12, 0.3, 0.2, 0.3, 0.05);
			}
			level.playSound(null, pos, SoundEvents.DEEPSLATE_TILES_BREAK, SoundSource.BLOCKS, 1.5F, 0.6F);
		}
		super.stepOn(level, pos, state, entity);
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (!state.getValue(OPEN)) {
			return;
		}
		if (level.getEntitiesOfClass(LivingEntity.class, new AABB(pos)).isEmpty()) {
			level.setBlock(pos, state.setValue(OPEN, false), UPDATE_CLIENTS);
		} else {
			level.scheduleTick(pos, this, 10);
		}
	}
}
