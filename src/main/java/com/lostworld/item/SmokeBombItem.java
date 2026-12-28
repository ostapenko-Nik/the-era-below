package com.lostworld.item;

import com.lostworld.entity.SmokeBomb;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class SmokeBombItem extends Item {
	public SmokeBombItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		level.playSound(null, player.blockPosition(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.6F, 0.5F);
		if (!level.isClientSide) {
			SmokeBomb bomb = new SmokeBomb(level, player);
			bomb.setItem(stack);
			bomb.shootFromRotation(player, player.getXRot(), player.getYRot(), 0, 1.1F, 1);
			level.addFreshEntity(bomb);
		}
		player.getCooldowns().addCooldown(this, 30);
		stack.consume(1, player);
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}
}
