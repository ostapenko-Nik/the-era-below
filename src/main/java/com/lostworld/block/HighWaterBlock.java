package com.lostworld.block;

import com.lostworld.LostWorld;
import com.lostworld.world.Season;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Water over the banks. It creeps outwards from the river as far as its reach goes, only ever into air, and is gone once the flood is over. */
public class HighWaterBlock extends Block {
	public static final IntegerProperty REACH = IntegerProperty.create("reach", 0, 12);
	/** No neighbours are told, or the river itself would begin to run. */
	private static final int QUIET = UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE;

	public HighWaterBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(REACH, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(REACH);
	}

	@Override
	protected FluidState getFluidState(BlockState state) {
		return Fluids.WATER.getSource(false);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.INVISIBLE;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return Shapes.empty();
	}

	public static void pour(ServerLevel level, BlockPos pos, int reach) {
		if (level.isEmptyBlock(pos)) {
			level.setBlock(pos, LostWorld.HIGH_WATER.defaultBlockState().setValue(REACH, reach), QUIET);
			level.scheduleTick(pos, LostWorld.HIGH_WATER, 10 + level.random.nextInt(14));
		}
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		int reach = state.getValue(REACH);
		if (Season.at(level, pos) != Season.Event.FLOOD) {
			ebb(level, pos, random);
			return;
		}
		if (reach > 0) {
			for (Direction side : Direction.Plane.HORIZONTAL) {
				BlockPos next = pos.relative(side);
				if (!level.hasChunkAt(next) || !level.isEmptyBlock(next)) {
					continue;
				}
				BlockPos below = next.below();
				if (!level.isEmptyBlock(below)) {
					pour(level, next, reach - 1);
				} else if (!level.isEmptyBlock(below.below())) {
					pour(level, below, reach - 1);
				}
			}
			level.setBlock(pos, state.setValue(REACH, 0), QUIET);
		}
		level.scheduleTick(pos, this, 60 + random.nextInt(60));
	}

	/** Runs off from the top down and leaves silt, now and then something old washed out of it. */
	private void ebb(ServerLevel level, BlockPos pos, RandomSource random) {
		if (level.getBlockState(pos.above()).is(this) || random.nextInt(3) > 0) {
			level.scheduleTick(pos, this, 20 + random.nextInt(40));
			return;
		}
		level.setBlock(pos, Blocks.AIR.defaultBlockState(), QUIET);
		BlockPos bed = pos.below();
		if (level.getBlockState(bed).is(BlockTags.DIRT) && Season.untouched(level, bed)) {
			int luck = random.nextInt(260);
			if (luck == 0 && !level.isEmptyBlock(bed.below())) {
				level.setBlockAndUpdate(bed, Blocks.SUSPICIOUS_GRAVEL.defaultBlockState());
				if (level.getBlockEntity(bed) instanceof BrushableBlockEntity find) {
					find.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, LostWorld.id("archaeology/giants")), random.nextLong());
				}
			} else if (luck < 18) {
				level.setBlockAndUpdate(bed, Blocks.MUD.defaultBlockState());
			}
		}
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState before, boolean moved) {
		if (!level.isClientSide && !level.getBlockTicks().hasScheduledTick(pos, this)) {
			level.scheduleTick(pos, this, 40);
		}
	}
}
