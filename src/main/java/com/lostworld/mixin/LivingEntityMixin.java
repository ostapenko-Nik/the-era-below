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

/** The Firewalker set carries its wearer over lava, unless they duck. */
@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
	@Inject(method = "canStandOnFluid", at = @At("HEAD"), cancellable = true)
	private void lostworld$walkOnLava(FluidState fluid, CallbackInfoReturnable<Boolean> info) {
		if ((Object) this instanceof Player player && fluid.is(FluidTags.LAVA) && !player.isCrouching() && ArmorSets.FIREWALKER.worn(player)) {
			info.setReturnValue(true);
		}
	}
}
