package com.lostworld.client.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.lostworld.client.CavernLight;
import com.lostworld.client.Quake;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
	@Shadow
	@Final
	private LightTexture lightTexture;

	@Inject(method = "bobHurt", at = @At("HEAD"))
	private void lostworld$quake(PoseStack pose, float partial, CallbackInfo info) {
		Quake.shake(pose, partial);
	}

	@Inject(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LightTexture;updateLightTexture(F)V", shift = At.Shift.AFTER))
	private void lostworld$light(DeltaTracker delta, CallbackInfo info) {
		((CavernLight) lightTexture).lostworld$catchUp(delta.getGameTimeDeltaPartialTick(true));
	}
}
