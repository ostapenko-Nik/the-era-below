package com.lostworld.item;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.phys.Vec3;

/** A squid's beak on a shaft. Bites deeper in the water and pulls small prey closer. */
public class HarpoonItem extends SwordItem {
	private static final float WET = 5;

	public HarpoonItem(Tier tier, Item.Properties properties) {
		super(tier, properties);
	}

	@Override
	public float getAttackDamageBonus(net.minecraft.world.entity.Entity target, float damage, net.minecraft.world.damagesource.DamageSource source) {
		return target.isInWater() ? WET : 0;
	}

	@Override
	public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		if (target.isInWater() && target.getBbWidth() < 2.5F && attacker instanceof Player) {
			Vec3 pull = attacker.position().subtract(target.position()).normalize().scale(0.7);
			target.setDeltaMovement(target.getDeltaMovement().add(pull));
			target.hurtMarked = true;
		}
		return super.hurtEnemy(stack, target, attacker);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable("item.lostworld.depth_harpoon.about").withStyle(ChatFormatting.GRAY));
	}
}
