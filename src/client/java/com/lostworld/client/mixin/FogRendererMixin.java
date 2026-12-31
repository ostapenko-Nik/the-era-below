package com.lostworld.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.lostworld.client.Atmosphere;
import com.lostworld.client.Weather;
import com.mojang.blaze3d.systems.RenderSystem;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FogType;

/** Soft haze that ignores the time of day on the surface. Runs before other mods (priority), so that shader packs read these colours. */
@Mixin(value = FogRenderer.class, priority = 900)
abstract class FogRendererMixin {
	@Shadow
	private static float fogRed;
	@Shadow
	private static float fogGreen;
	@Shadow
	private static float fogBlue;

	@Inject(method = "setupColor", at = @At("TAIL"))
	private static void lostworld$color(Camera camera, float partialTick, ClientLevel level, int distance, float darken, CallbackInfo info) {
		if (Atmosphere.deep(partialTick) > 0 && (camera.getFluidInCamera() == FogType.WATER || Atmosphere.clear(camera))) {
			float down = (float) Mth.clamp((com.lostworld.world.DeepShape.LEVEL - camera.getPosition().y) / 150, 0, 1);
			float vents = Atmosphere.vents(partialTick);
			float wrecks = Atmosphere.wrecks(partialTick);
			float vault = Atmosphere.vault(partialTick);
			float dome = Atmosphere.dome(partialTick);
			fogRed = 0.02F + 0.1F * vents + 0.03F * wrecks + 0.02F * vault + 0.015F * dome;
			fogGreen = 0.12F - 0.05F * vents + 0.07F * wrecks + 0.07F * vault + 0.04F * dome;
			fogBlue = 0.2F - 0.15F * vents - 0.035F * wrecks + 0.13F * vault + 0.0F * dome;
			float dim = 1 - 0.4F * down * (1 - vents);
			fogRed *= dim;
			fogGreen *= dim;
			fogBlue *= dim;
			RenderSystem.clearColor(fogRed, fogGreen, fogBlue, 0F);
			return;
		}
		if (Atmosphere.sea(partialTick) > 0 && camera.getFluidInCamera() == FogType.WATER) {
			// No sun reaches this water, however long the eyes get used to it.
			float down = (float) Mth.clamp((com.lostworld.world.SeaShape.LEVEL - camera.getPosition().y) / 60, 0, 1);
			fogRed = 0.03F - 0.02F * down;
			fogGreen = 0.17F - 0.1F * down;
			fogBlue = 0.22F - 0.11F * down;
			float reef = Atmosphere.reef(partialTick);
			fogRed = Mth.lerp(reef, fogRed, 0.05F);
			fogGreen = Mth.lerp(reef, fogGreen, 0.34F);
			fogBlue = Mth.lerp(reef, fogBlue, 0.42F);
			float trench = 1 - 0.93F * Atmosphere.trench(partialTick);
			fogRed *= trench;
			fogGreen *= trench;
			fogBlue *= trench;
			RenderSystem.clearColor(fogRed, fogGreen, fogBlue, 0F);
			return;
		}
		if (Atmosphere.sea(partialTick) > 0 && Atmosphere.clear(camera)) {
			float dark = Atmosphere.thicket(partialTick);
			float pale = Atmosphere.graveyard(partialTick);
			fogRed = 0.045F - 0.02F * dark + 0.13F * pale;
			fogGreen = 0.09F - 0.045F * dark + 0.08F * pale;
			fogBlue = 0.125F - 0.065F * dark + 0.025F * pale;
			RenderSystem.clearColor(fogRed, fogGreen, fogBlue, 0F);
			return;
		}
		if (Atmosphere.era(partialTick) > 0 && Atmosphere.clear(camera)) {
			float ice = Atmosphere.frost(partialTick);
			float coal = Atmosphere.coal(partialTick);
			fogRed = 0.05F + 0.53F * ice + 0.36F * coal;
			fogGreen = 0.045F + 0.65F * ice + 0.385F * coal;
			fogBlue = 0.04F + 0.76F * ice + 0.21F * coal;
			RenderSystem.clearColor(fogRed, fogGreen, fogBlue, 0F);
			return;
		}
		float s = Atmosphere.haze(camera, partialTick);
		if (s > 0) {
			// Green and dim among the trees, paler and bluer up by the ice.
			float high = (float) Mth.clamp((camera.getPosition().y + 40) / 110, 0, 1);
			fogRed = Mth.lerp(s, fogRed, Atmosphere.FOG_RED + 0.02F * high);
			fogGreen = Mth.lerp(s, fogGreen, Atmosphere.FOG_GREEN + 0.04F * high);
			fogBlue = Mth.lerp(s, fogBlue, Atmosphere.FOG_BLUE + 0.16F * high);
			float night = Weather.night(partialTick) * s;
			fogRed = Mth.lerp(night, fogRed, 0.10F);
			fogGreen = Mth.lerp(night, fogGreen, 0.16F);
			fogBlue = Mth.lerp(night, fogBlue, 0.22F);
			float grey = Weather.ash(partialTick) * s * 0.85F;
			float dim = 1 - 0.6F * Weather.night(partialTick);
			fogRed = Mth.lerp(grey, fogRed, 0.31F * dim);
			fogGreen = Mth.lerp(grey, fogGreen, (0.29F - 0.05F * Weather.fury(partialTick)) * dim);
			fogBlue = Mth.lerp(grey, fogBlue, (0.27F - 0.08F * Weather.fury(partialTick)) * dim);
			// Smoke lit from below: rust near the lava, soot under the roof.
			float hot = Atmosphere.inferno(partialTick) * s;
			float up = (float) Mth.clamp((camera.getPosition().y + 40) / 70, 0, 1);
			fogRed = Mth.lerp(hot, fogRed, 0.33F - 0.15F * up);
			fogGreen = Mth.lerp(hot, fogGreen, 0.135F - 0.04F * up);
			fogBlue = Mth.lerp(hot, fogBlue, 0.085F + 0.01F * up);
			float deep = Atmosphere.abyss(partialTick) * s;
			fogRed = Mth.lerp(deep, fogRed, 0.055F);
			fogGreen = Mth.lerp(deep, fogGreen, 0.095F);
			fogBlue = Mth.lerp(deep, fogBlue, 0.085F);
			float ash = Atmosphere.storm(partialTick) * s;
			fogRed = Mth.lerp(ash, fogRed, 0.15F);
			fogGreen = Mth.lerp(ash, fogGreen, 0.13F);
			fogBlue = Mth.lerp(ash, fogBlue, 0.13F);
			RenderSystem.clearColor(fogRed, fogGreen, fogBlue, 0F);
		}
	}
}
