package com.lostworld.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A bronze mirror on a pivot. Stands on one diagonal or the other and sends a beam around the corner. */
public class MirrorBlock extends Block {
	/** False: from south-west to north-east. True: from north-west to south-east. */
	public static final BooleanProperty TURNED = BooleanProperty.create("turned");
	private static final VoxelShape SHAPE = box(2, 0, 2, 14, 16, 14);

	public MirrorBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(TURNED, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(TURNED);
	}

	/** Where a beam going this way leaves. */
	public static Direction reflect(BlockState state, Direction way) {
		boolean turned = state.getValue(TURNED);
		return switch (way) {
			case EAST -> turned ? Direction.SOUTH : Direction.NORTH;
			case WEST -> turned ? Direction.NORTH : Direction.SOUTH;
			case NORTH -> turned ? Direction.WEST : Direction.EAST;
			case SOUTH -> turned ? Direction.EAST : Direction.WEST;
			default -> way;
		};
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide) {
			level.setBlock(pos, state.cycle(TURNED), 3);
			level.playSound(null, pos, SoundEvents.COPPER_TRAPDOOR_OPEN, SoundSource.BLOCKS, 1, 0.6F);
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}
}
