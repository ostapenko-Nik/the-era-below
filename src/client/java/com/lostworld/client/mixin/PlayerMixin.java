package com.lostworld.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.lostworld.client.RopeSwing;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Hanging on the rope hook replaces walking and falling. */
@Mixin(Player.class)
abstract class PlayerMixin {
	@Inject(method = "travel", at = @At("HEAD"), cancellable = true)
	private void lostworld$swing(Vec3 input, CallbackInfo info) {
		if ((Object) this instanceof LocalPlayer player && RopeSwing.travel(player, input)) {
			info.cancel();
		}
	}
}
