package com.lostworld.block;

import com.lostworld.LostWorld;
import com.lostworld.item.SpeciesItem;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Bones from the graveyard are mounted here one by one. The skull decides whose skeleton it becomes. */
public class SkeletonStandBlock extends BaseEntityBlock {
	private static final MapCodec<SkeletonStandBlock> CODEC = simpleCodec(SkeletonStandBlock::new);
	private static final VoxelShape SHAPE = box(0, 0, 0, 16, 6, 16);

	public SkeletonStandBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return CODEC;
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new Exhibit(LostWorld.SKELETON_STAND_ENTITY, pos, state);
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
		if (placer != null && level.getBlockEntity(pos) instanceof Exhibit exhibit) {
			exhibit.turn = Math.floorMod(Math.round((placer.getYRot() + 180) / 45), 8);
			exhibit.changed();
		}
	}

	private static Item[] order() {
		return new Item[] {LostWorld.FOSSIL_SKULL, LostWorld.FOSSIL_SPINE, LostWorld.FOSSIL_RIBS, LostWorld.FOSSIL_LIMBS, LostWorld.FOSSIL_TAIL};
	}

	@Override
	protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		Item[] order = order();
		int bone = java.util.Arrays.asList(order).indexOf(stack.getItem());
		if (bone < 0 || !(level.getBlockEntity(pos) instanceof Exhibit exhibit)) {
			return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
		}
		if (level.isClientSide) {
			return ItemInteractionResult.SUCCESS;
		}
		if ((exhibit.bones & 1 << bone) != 0) {
			player.displayClientMessage(Component.translatable("block.lostworld.skeleton_stand.has"), true);
			return ItemInteractionResult.CONSUME;
		}
		if (bone == 0) {
			exhibit.species = SpeciesItem.species(stack);
		} else if (exhibit.species == null) {
			player.displayClientMessage(Component.translatable("block.lostworld.skeleton_stand.skull"), true);
			return ItemInteractionResult.CONSUME;
		}
		exhibit.bones |= 1 << bone;
		exhibit.changed();
		stack.consume(1, player);
		level.playSound(null, pos, SoundEvents.BONE_BLOCK_PLACE, SoundSource.BLOCKS, 1.4F, 0.6F + bone * 0.08F);
		((ServerLevel) level).sendParticles(ParticleTypes.WHITE_ASH, pos.getX() + 0.5, pos.getY() + 1.5, pos.getZ() + 0.5, 60, 1.6, 1.2, 1.6, 0);
		if (exhibit.bones == 31 && player instanceof ServerPlayer reader) {
			level.playSound(null, pos, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.BLOCKS, 0.7F, 1);
			com.lostworld.Naturalist.award(reader, "skeleton", "done");
		}
		return ItemInteractionResult.SUCCESS;
	}

	/** An empty hand turns it, a sneaking one changes its size. */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(level.getBlockEntity(pos) instanceof Exhibit exhibit) || exhibit.species == null) {
			if (!level.isClientSide) {
				player.displayClientMessage(Component.translatable("block.lostworld.skeleton_stand.skull"), true);
			}
			return InteractionResult.sidedSuccess(level.isClientSide);
		}
		if (!level.isClientSide) {
			if (player.isSecondaryUseActive()) {
				exhibit.size = (exhibit.size + 1) % 3;
			} else {
				exhibit.turn = (exhibit.turn + 1) % 8;
			}
			exhibit.changed();
			level.playSound(null, pos, SoundEvents.ITEM_FRAME_ROTATE_ITEM, SoundSource.BLOCKS, 1, 0.8F);
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	@Override
	protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
		if (!state.is(next.getBlock()) && level.getBlockEntity(pos) instanceof Exhibit exhibit && exhibit.species != null) {
			Item[] order = order();
			for (int i = 0; i < order.length; i++) {
				if ((exhibit.bones & 1 << i) != 0) {
					popResource(level, pos, i == 0 ? SpeciesItem.of(order[0], BuiltInRegistries.ENTITY_TYPE.get(exhibit.species)) : new ItemStack(order[i]));
				}
			}
		}
		super.onRemove(state, level, pos, next, moved);
	}
}
