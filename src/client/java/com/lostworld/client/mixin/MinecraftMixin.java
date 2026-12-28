package com.lostworld.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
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
}
