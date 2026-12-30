package com.lostworld.item;

import java.util.List;

import com.lostworld.LostWorld;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Blown, it calls a gust that throws its owner into the air, high enough to open a glider, and everybody else aside. */
public class WindHornItem extends Item {
	public WindHornItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.isPassenger() || player.isInWater()) {
			return InteractionResultHolder.pass(stack);
		}
		Vec3 ahead = Vec3.directionFromRotation(0, player.getYRot());
		player.setDeltaMovement(ahead.x * 0.35, 1.9, ahead.z * 0.35);
		player.fallDistance = 0;
		player.getCooldowns().addCooldown(this, 260);
		if (level instanceof ServerLevel server) {
			if (!player.getInventory().contains(one -> one.is(LostWorld.BONE_GLIDER)) && !player.getInventory().getArmor(2).is(net.minecraft.world.item.Items.ELYTRA)) {
				// Without wings the wind sets one down again gently.
				player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 240, 0, false, false, true));
			}
			for (LivingEntity one : server.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(7), one -> one != player && one.isAlive() && one.getBbWidth() < 3)) {
				Vec3 away = one.position().subtract(player.position()).multiply(1, 0, 1).normalize().scale(1.3);
				one.setDeltaMovement(away.x, 0.45, away.z);
				one.hurtMarked = true;
			}
			server.sendParticles(ParticleTypes.GUST_EMITTER_SMALL, player.getX(), player.getY() + 0.3, player.getZ(), 1, 0, 0, 0, 0);
			server.playSound(null, player.blockPosition(), SoundEvents.GOAT_HORN_SOUND_VARIANTS.get(2).value(), SoundSource.PLAYERS, 1.6F, 1.25F);
			server.playSound(null, player.blockPosition(), SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 1.4F, 0.8F);
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable(getDescriptionId() + ".about").withStyle(ChatFormatting.GRAY));
	}
}
