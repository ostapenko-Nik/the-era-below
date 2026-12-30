package com.lostworld.block;

import com.lostworld.Expedition;
import com.lostworld.world.CableWays;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A mast of three blocks with an arm: the cable hangs from its wheel, and the cabin beside the mast. */
public class CablePylonBlock extends BaseEntityBlock {
	public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
	/** 0 is the foot, which knows the cables. */
	public static final IntegerProperty PART = IntegerProperty.create("part", 0, 2);
	private static final MapCodec<CablePylonBlock> CODEC = simpleCodec(CablePylonBlock::new);
	private static final VoxelShape SHAPE = Block.box(5, 0, 5, 11, 16, 11);
	/** How far the wheel stands out from the mast. */
	private static final double ARM = 1.3;

	public CablePylonBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, 0));
	}

	/** Where the cable of the pylon with this foot runs over its wheel. */
	public static Vec3 wheel(BlockPos foot, Direction facing) {
		return new Vec3(foot.getX() + 0.5 + facing.getStepX() * ARM, foot.getY() + 2.95, foot.getZ() + 0.5 + facing.getStepZ() * ARM);
	}

	public static BlockPos foot(BlockPos pos, BlockState state) {
		return pos.below(state.getValue(PART));
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, PART);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	/** The arm points where the builder looks: out over the edge. */
	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		BlockPos pos = context.getClickedPos();
		for (int i = 1; i < 3; i++) {
			if (pos.getY() + i >= context.getLevel().getMaxBuildHeight() || !context.getLevel().getBlockState(pos.above(i)).canBeReplaced(context)) {
				return null;
			}
		}
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
		for (int i = 1; i < 3; i++) {
			level.setBlockAndUpdate(pos.above(i), state.setValue(PART, i));
		}
	}

	@Override
	protected BlockState updateShape(BlockState state, Direction from, BlockState other, LevelAccessor level, BlockPos pos, BlockPos otherPos) {
		int part = state.getValue(PART);
		boolean lost = from == Direction.DOWN && part > 0 && !(other.is(this) && other.getValue(PART) == part - 1) || from == Direction.UP && part < 2 && !(other.is(this) && other.getValue(PART) == part + 1);
		return lost ? Blocks.AIR.defaultBlockState() : super.updateShape(state, from, other, level, pos, otherPos);
	}

	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		return true;
	}

	/** The foot drops the pylon; without it the upper parts would be worth one each. */
	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		int part = state.getValue(PART);
		if (part > 0 && !level.isClientSide) {
			BlockPos foot = pos.below(part);
			if (level.getBlockState(foot).is(this)) {
				level.destroyBlock(foot, !player.isCreative(), player);
			}
		}
		return super.playerWillDestroy(level, pos, state, player);
	}

	@Override
	protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
		if (!next.is(this) && state.getValue(PART) == 0 && level instanceof ServerLevel server) {
			CableWays.cut(server, pos);
		}
		super.onRemove(state, level, pos, next, moved);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer caller) {
			CableWays.call(caller, foot(pos, state));
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return state.getValue(PART) == 0 ? new CablePylonEntity(pos, state) : null;
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide || state.getValue(PART) != 0 ? null : createTickerHelper(type, Expedition.PYLON_ENTITY, CablePylonEntity::tick);
	}
}
