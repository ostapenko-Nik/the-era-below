package com.lostworld.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.lostworld.client.BossMusic;

import net.minecraft.client.Minecraft;
import net.minecraft.sounds.Music;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
	@Inject(method = "getSituationalMusic", at = @At("HEAD"), cancellable = true)
	private void lostworld$music(CallbackInfoReturnable<Music> info) {
		Music music = BossMusic.now((Minecraft) (Object) this);
		if (music != null) {
			info.setReturnValue(music);
		}
	}

	/** From the saddle the left button belongs to the beast. */
	@Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
	private void lostworld$strike(CallbackInfoReturnable<Boolean> info) {
		if (com.lostworld.client.Saddle.owns()) {
			com.lostworld.client.Saddle.strike();
			info.setReturnValue(false);
		}
	}

	@Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
	private void lostworld$hold(boolean held, CallbackInfo info) {
		if (com.lostworld.client.Saddle.owns()) {
			info.cancel();
		}
	}
}
