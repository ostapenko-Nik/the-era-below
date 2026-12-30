package com.lostworld.block;

import com.lostworld.Homestead;
import com.lostworld.LostWorld;
import com.lostworld.entity.Dinosaur;
import com.lostworld.entity.Genes;
import com.lostworld.item.BredEggItem;
import com.lostworld.item.Clutch;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A nest made by a player. Two animals that trust the same person and have just eaten lay an egg here, and here it hatches. */
public class NestBlock extends BaseEntityBlock {
	public static final BooleanProperty EGG = BooleanProperty.create("egg");
	private static final MapCodec<NestBlock> CODEC = simpleCodec(NestBlock::new);
	private static final VoxelShape EMPTY = box(0, 0, 0, 16, 5, 16);
	private static final VoxelShape FULL = net.minecraft.world.phys.shapes.Shapes.or(EMPTY, box(4, 5, 4, 12, 14, 12));

	public NestBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(EGG, false));
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(EGG);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return state.getValue(EGG) ? FULL : EMPTY;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new NestEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide ? null : createTickerHelper(type, Homestead.NEST_ENTITY, NestEntity::tick);
	}

	@Override
	protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		boolean wild = stack.is(LostWorld.DINO_EGG.asItem());
		if (!wild && !stack.is(Homestead.BRED_EGG) || !(level.getBlockEntity(pos) instanceof NestEntity nest) || state.getValue(EGG)) {
			return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
		}
		if (!level.isClientSide) {
			Clutch clutch = wild ? new Clutch(BuiltInRegistries.ENTITY_TYPE.getKey(Dinosaur.anyKind(level.random)), Genes.wild(level.random).pack(), "", "") : stack.get(Homestead.CLUTCH);
			if (clutch == null) {
				return ItemInteractionResult.FAIL;
			}
			stack.consume(1, player);
			nest.lay(clutch, player.getUUID());
			level.playSound(null, pos, SoundEvents.GRASS_PLACE, SoundSource.BLOCKS, 1, 0.8F);
		}
		return ItemInteractionResult.sidedSuccess(level.isClientSide);
	}

	/** A look at how the egg is doing; crouching takes it out. */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide && level.getBlockEntity(pos) instanceof NestEntity nest) {
			if (nest.clutch() == null) {
				player.displayClientMessage(Component.translatable("block.lostworld.nest.empty"), true);
			} else if (player.isSecondaryUseActive()) {
				player.getInventory().placeItemBackInInventory(BredEggItem.of(nest.clutch()));
				nest.clear();
				level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.6F, 0.8F);
			} else {
				player.displayClientMessage(Component.translatable(nest.ready() ? "block.lostworld.nest.waits" : nest.warm() ? "block.lostworld.nest.warm" : "block.lostworld.nest.cool", nest.clutch().type().getDescription(), nest.percent()), true);
			}
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	@Override
	protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
		if (!state.is(next.getBlock()) && level.getBlockEntity(pos) instanceof NestEntity nest && nest.clutch() != null) {
			popResource(level, pos, BredEggItem.of(nest.clutch()));
		}
		super.onRemove(state, level, pos, next, moved);
	}
}
