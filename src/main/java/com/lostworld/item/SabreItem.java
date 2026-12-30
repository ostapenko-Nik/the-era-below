package com.lostworld.item;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.phys.Vec3;

/** Two teeth of a sabre-toothed cat on one grip. Quick, and worth more than twice as much from behind. */
public class SabreItem extends SwordItem {
	private static final float BEHIND = 1.4F;

	public SabreItem(Tier tier, Properties properties) {
		super(tier, properties);
	}

	/** The victim does not see it coming. */
	public static boolean behind(Entity target, Entity attacker) {
		if (!(target instanceof LivingEntity victim) || attacker == null) {
			return false;
		}
		Vec3 way = attacker.position().subtract(target.position()).multiply(1, 0, 1);
		return way.lengthSqr() > 1e-4 && way.normalize().dot(Vec3.directionFromRotation(0, victim.yBodyRot)) < -0.35;
	}

	@Override
	public float getAttackDamageBonus(Entity target, float damage, DamageSource source) {
		Entity attacker = source.getDirectEntity();
		if (!behind(target, attacker)) {
			return 0;
		}
		if (target.level() instanceof ServerLevel level) {
			level.playSound(null, target.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, attacker.getSoundSource(), 1, 0.6F);
			if (attacker instanceof net.minecraft.server.level.ServerPlayer player) {
				com.lostworld.Eras.backstab(player, target);
			}
		}
		return damage * BEHIND;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable(getDescriptionId() + ".about").withStyle(ChatFormatting.GRAY));
	}
}
