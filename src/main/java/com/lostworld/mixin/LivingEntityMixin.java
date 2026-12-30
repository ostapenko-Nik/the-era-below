package com.lostworld.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.lostworld.item.ArmorSets;

import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.material.FluidState;

/** The Firewalker set carries its wearer over lava, unless they duck. The Chitin set climbs what it leans against. */
@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
	@Inject(method = "canStandOnFluid", at = @At("HEAD"), cancellable = true)
	private void lostworld$walkOnLava(FluidState fluid, CallbackInfoReturnable<Boolean> info) {
		if ((Object) this instanceof Player player && fluid.is(FluidTags.LAVA) && !player.isCrouching() && ArmorSets.FIREWALKER.worn(player)) {
			info.setReturnValue(true);
		}
	}

	@Inject(method = "onClimbable", at = @At("HEAD"), cancellable = true)
	private void lostworld$cling(CallbackInfoReturnable<Boolean> info) {
		if ((Object) this instanceof Player player && !player.isSpectator() && (player.level().isClientSide || !player.onGround()) && !player.isInWater() && !player.getAbilities().flying && !player.isFallFlying() && ArmorSets.CHITIN.worn(player)
			&& (player.horizontalCollision || player.isCrouching() && !player.onGround() || !player.level().isClientSide) && !player.level().noCollision(player, player.getBoundingBox().inflate(0.06, -0.3, 0.06))) {
			info.setReturnValue(true);
		}
	}
}
