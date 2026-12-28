package com.lostworld.client.mixin;

import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.lostworld.client.Atmosphere;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LevelRenderer;

/** Below sea level vanilla paints a black disc under the horizon. In here it would show through every gap in the haze. */
@Mixin(value = LevelRenderer.class, priority = 100)
abstract class LevelRendererMixin {
	@Inject(method = "renderSky", at = @At("HEAD"), cancellable = true)
	private void lostworld$noSky(Matrix4f view, Matrix4f projection, float partialTick, Camera camera, boolean thick, Runnable fog, CallbackInfo info) {
		if (Atmosphere.strength(partialTick) > 0.6F) {
			info.cancel();
		}
	}

	/** Clouds hang above the ice, further away than the rock in front of them is drawn. */
	@Inject(method = "renderClouds", at = @At("HEAD"), cancellable = true)
	private void lostworld$noClouds(PoseStack pose, Matrix4f view, Matrix4f projection, float partialTick, double x, double y, double z, CallbackInfo info) {
		if (Atmosphere.strength(partialTick) > 0.6F) {
			info.cancel();
		}
	}
}
