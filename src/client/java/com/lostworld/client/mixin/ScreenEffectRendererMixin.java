package com.lostworld.client.mixin;

import com.lostworld.entity.Bathyscaphe;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ScreenEffectRenderer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** No water before the eyes of those who sit dry behind glass. */
@Mixin(ScreenEffectRenderer.class)
class ScreenEffectRendererMixin {
	@Inject(method = "renderWater", at = @At("HEAD"), cancellable = true)
	private static void lostworld$dry(Minecraft client, PoseStack pose, CallbackInfo info) {
		if (client.player != null && client.player.getVehicle() instanceof Bathyscaphe) {
			info.cancel();
		}
	}
}
