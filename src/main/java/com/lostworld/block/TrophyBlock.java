package com.lostworld.block;

import java.util.List;

import com.lostworld.LostWorld;
import com.lostworld.entity.Traits;
import com.lostworld.item.SpeciesItem;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** What is left of a great beast: its head on a wooden shield, or a small likeness of it on a plinth. Both still have a voice. */
public class TrophyBlock extends BaseEntityBlock {
	public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
	/** On the floor. */
	public static final BooleanProperty STANDING = BooleanProperty.create("standing");
	public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
	private static final VoxelShape PLINTH = Shapes.or(box(2, 0, 2, 14, 3, 14), box(4, 3, 4, 12, 13, 12));
	private static final MapCodec<TrophyBlock> CODEC = simpleCodec(TrophyBlock::new);
	private static final VoxelShape[] SHAPES = {box(1, 1, 0, 15, 15, 5), box(11, 1, 1, 16, 15, 15), box(1, 1, 11, 15, 15, 16), box(0, 1, 1, 5, 15, 15)};

	public TrophyBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(STANDING, false).setValue(POWERED, false));
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, STANDING, POWERED);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		boolean powered = context.getLevel().hasNeighborSignal(context.getClickedPos());
		if (context.getClickedFace() == Direction.UP) {
			BlockState state = defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()).setValue(STANDING, true).setValue(POWERED, powered);
			if (state.canSurvive(context.getLevel(), context.getClickedPos())) {
				return state;
			}
		}
		for (Direction look : context.getNearestLookingDirections()) {
			if (look.getAxis().isHorizontal()) {
				BlockState state = defaultBlockState().setValue(FACING, look.getOpposite()).setValue(POWERED, powered);
				if (state.canSurvive(context.getLevel(), context.getClickedPos())) {
					return state;
				}
			}
		}
		return null;
	}

	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		if (state.getValue(STANDING)) {
			return canSupportCenter(level, pos.below(), Direction.UP);
		}
		Direction facing = state.getValue(FACING);
		BlockPos wall = pos.relative(facing.getOpposite());
		return level.getBlockState(wall).isFaceSturdy(level, wall, facing);
	}

	@Override
	protected BlockState updateShape(BlockState state, Direction side, BlockState other, net.minecraft.world.level.LevelAccessor level, BlockPos pos, BlockPos from) {
		return state.canSurvive(level, pos) ? state : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return state.getValue(STANDING) ? PLINTH : SHAPES[state.getValue(FACING).get2DDataValue()];
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new Exhibit(LostWorld.TROPHY_ENTITY, pos, state);
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
		if (level.getBlockEntity(pos) instanceof Exhibit exhibit) {
			exhibit.species = SpeciesItem.species(stack);
			exhibit.changed();
		}
	}

	/** An empty hand turns a likeness on its plinth; a head, or anything touched while sneaking, answers. */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide && level.getBlockEntity(pos) instanceof Exhibit exhibit) {
			if (state.getValue(STANDING) && !player.isSecondaryUseActive()) {
				exhibit.turn = (exhibit.turn + 1) % 8;
				exhibit.changed();
				level.playSound(null, pos, SoundEvents.ITEM_FRAME_ROTATE_ITEM, SoundSource.BLOCKS, 1, 0.8F);
			} else {
				call(level, pos, exhibit);
			}
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	private void call(Level level, BlockPos pos, Exhibit exhibit) {
		Traits traits = exhibit.species == null ? null : Traits.of(BuiltInRegistries.ENTITY_TYPE.get(exhibit.species));
		if (traits != null) {
			boolean small = exhibit.getBlockState().getValue(STANDING);
			level.playSound(null, pos, traits.ambient(), SoundSource.BLOCKS, small ? 0.7F : 1.6F, traits.pitch() * (small ? 1.7F : 1));
			level.blockEvent(pos, this, 1, 0);
		}
	}

	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moved) {
		boolean powered = level.hasNeighborSignal(pos);
		if (!level.isClientSide && powered != state.getValue(POWERED)) {
			level.setBlock(pos, state.setValue(POWERED, powered), Block.UPDATE_CLIENTS);
			if (powered && level.getBlockEntity(pos) instanceof Exhibit exhibit) {
				call(level, pos, exhibit);
			}
		}
	}

	@Override
	protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int param) {
		if (id == 1 && level.getBlockEntity(pos) instanceof Exhibit exhibit) {
			exhibit.voice = level.getGameTime();
			return true;
		}
		return super.triggerEvent(state, level, pos, id, param);
	}

	private static ItemStack item(BlockEntity entity) {
		return entity instanceof Exhibit exhibit && exhibit.species != null ? SpeciesItem.of(LostWorld.TROPHY, BuiltInRegistries.ENTITY_TYPE.get(exhibit.species)) : new ItemStack(LostWorld.TROPHY);
	}

	@Override
	protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
		return List.of(item(params.getOptionalParameter(LootContextParams.BLOCK_ENTITY)));
	}

	@Override
	public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
		return item(level.getBlockEntity(pos));
	}
}
