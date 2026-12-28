package com.lostworld.item;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** The treasure of the drowned city. Whoever holds it in either hand is at home under water. */
public class TideHeartItem extends Item {
	public TideHeartItem(Properties properties) {
		super(properties);
	}

	@Override
	public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
		if (!level.isClientSide && entity.tickCount % 40 == 0 && entity instanceof Player player && player.isUnderWater() && (selected || player.getOffhandItem() == stack)) {
			player.addEffect(new MobEffectInstance(MobEffects.CONDUIT_POWER, 120, 0, true, false, true));
			player.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 120, 0, true, false, true));
		}
	}

	@Override
	public boolean isFoil(ItemStack stack) {
		return true;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable("item.lostworld.tide_heart.about").withStyle(ChatFormatting.GRAY));
	}
}
