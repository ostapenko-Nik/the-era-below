package com.lostworld.item;

import java.util.List;

import com.lostworld.entity.RopeAnchor;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A hook on a springy rope: hangs its owner from the spot it hit, to swing there until it is let go. */
public class RopeHookItem extends Item {
	public RopeHookItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		RopeAnchor old = RopeAnchor.of(player);
		if (old != null) {
			if (!level.isClientSide) {
				old.discard();
				level.playSound(null, player.blockPosition(), SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 0.8F, 1.3F);
			}
			return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
		}
		Vec3 eye = player.getEyePosition();
		BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(player.getLookAngle().scale(RopeAnchor.RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		if (hit.getType() == HitResult.Type.MISS) {
			return InteractionResultHolder.fail(stack);
		}
		if (!level.isClientSide) {
			RopeAnchor.cast(player, hit.getLocation());
			level.playSound(null, player.blockPosition(), SoundEvents.FISHING_BOBBER_THROW, SoundSource.PLAYERS, 1, 0.6F);
			level.playSound(null, hit.getBlockPos(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1.5F, 0.7F);
			stack.hurtAndBreak(1, player, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
		}
		player.getCooldowns().addCooldown(this, 6);
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable(getDescriptionId() + ".tip").withStyle(ChatFormatting.GRAY));
		lines.add(Component.translatable(getDescriptionId() + ".keys").withStyle(ChatFormatting.DARK_GRAY));
	}
}
