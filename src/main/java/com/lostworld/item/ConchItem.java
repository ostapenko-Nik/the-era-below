package com.lostworld.item;

import java.util.List;

import com.lostworld.Sounds;
import com.lostworld.entity.SeaBeast;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/** The song of the cove in a shell: calls the sea beasts of whoever blows it, from as far as the sea is awake. */
public class ConchItem extends Item {
	private static final double EARSHOT = 160;

	public ConchItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		level.playSound(null, player.blockPosition(), Sounds.CHOIR, player.getSoundSource(), 5, 1.2F);
		player.getCooldowns().addCooldown(this, 200);
		if (!level.isClientSide) {
			List<SeaBeast> heard = level.getEntitiesOfClass(SeaBeast.class, new AABB(player.blockPosition()).inflate(EARSHOT, 90, EARSHOT), one -> one.isAlive() && !one.isVehicle() && player.getUUID().equals(one.ownerId()));
			for (SeaBeast one : heard) {
				one.summon(player.position());
			}
			player.displayClientMessage(heard.isEmpty() ? Component.translatable("item.lostworld.lure.none") : Component.translatable("item.lostworld.conch.heard", heard.size()), true);
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable("item.lostworld.conch.about").withStyle(ChatFormatting.GRAY));
	}
}
