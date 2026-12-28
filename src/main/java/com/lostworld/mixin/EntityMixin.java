package com.lostworld.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.lostworld.item.ArmorSets;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

@Mixin(Entity.class)
abstract class EntityMixin {
	@Inject(method = "lavaHurt", at = @At("HEAD"), cancellable = true)
	private void lostworld$coolInLava(CallbackInfo info) {
		if ((Object) this instanceof Player player && ArmorSets.FIREWALKER.worn(player)) {
			info.cancel();
		}
	}

	/** Neither burning nor magma nor fire on the ground. */
	@Inject(method = "fireImmune", at = @At("HEAD"), cancellable = true)
	private void lostworld$fireproof(CallbackInfoReturnable<Boolean> info) {
		if ((Object) this instanceof Player player && ArmorSets.FIREWALKER.worn(player)) {
			info.setReturnValue(true);
		}
	}
}
