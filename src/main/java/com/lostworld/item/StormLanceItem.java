package com.lostworld.item;

import java.util.List;

import com.lostworld.Homestead;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.phys.Vec3;

/** Tipped with the crest of the storm. From the saddle it hits the harder the faster the mount, and the blow jumps on to those around. */
public class StormLanceItem extends SwordItem {
	public StormLanceItem(Tier tier, Properties properties) {
		super(tier, properties);
	}

	@Override
	public float getAttackDamageBonus(Entity target, float damage, DamageSource source) {
		Entity rider = source.getDirectEntity();
		if (rider == null || !rider.isPassenger() || !(target.level() instanceof ServerLevel level)) {
			return 0;
		}
		Entity mount = rider.getRootVehicle();
		double pace = mount.position().subtract(mount.xOld, mount.yOld, mount.zOld).length();
		float bonus = (float) (damage * Math.min(2, 0.35 + pace * 1.5));
		if (pace > 0.2) {
			Vec3 at = target.position().add(0, target.getBbHeight() * 0.6, 0);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 40, 0.6, 0.6, 0.6, 0.5);
			level.playSound(null, target.blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), rider.getSoundSource(), 0.7F, 1.6F);
			for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(4), one -> one != target && one != rider && one != mount && one.isAlive() && !mount.hasPassenger(one)
				&& !(one instanceof net.minecraft.world.entity.player.Player) && !(one instanceof com.lostworld.entity.Dinosaur dino && dino.ownerId() != null))) {
				other.hurt(level.damageSources().lightningBolt(), damage * 0.4F);
			}
			if (rider instanceof ServerPlayer player && pace > 0.6) {
				Homestead.award(player, "joust", "done");
			}
		}
		return bonus;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable(getDescriptionId() + ".about").withStyle(ChatFormatting.GRAY));
	}
}
