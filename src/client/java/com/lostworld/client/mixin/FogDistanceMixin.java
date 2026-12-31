package com.lostworld.client.mixin;

import org.spongepowered.asm.mixin.Mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.lostworld.client.Atmosphere;
import com.lostworld.client.Weather;
import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.systems.RenderSystem;

import net.minecraft.client.Camera;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FogType;

/** How far one sees in the caverns. Wrapped around everything other mods do to the fog, some of which skip the rest of the method. */
@Mixin(value = FogRenderer.class, priority = 1500)
abstract class FogDistanceMixin {
	@WrapMethod(method = "setupFog")
	private static void lostworld$distance(Camera camera, FogRenderer.FogMode mode, float viewDistance, boolean thick, float partialTick, Operation<Void> original) {
		original.call(camera, mode, viewDistance, thick, partialTick);
		if (Atmosphere.deep(partialTick) > 0 && camera.getFluidInCamera() == FogType.WATER) {
			float end = 66 - 6 * Atmosphere.vents(partialTick) + 10 * Atmosphere.wrecks(partialTick) + 52 * Atmosphere.vault(partialTick) + 22 * Atmosphere.dome(partialTick);
			RenderSystem.setShaderFogStart(2F + 8F * Atmosphere.vault(partialTick));
			RenderSystem.setShaderFogEnd(Math.min(viewDistance, end * Atmosphere.sight()));
			RenderSystem.setShaderFogShape(FogShape.SPHERE);
			return;
		}
		if (Atmosphere.deep(partialTick) > 0 && Atmosphere.clear(camera)) {
			RenderSystem.setShaderFogStart(20F);
			RenderSystem.setShaderFogEnd(Math.min(viewDistance, 130F + 90F * Atmosphere.vault(partialTick)));
			RenderSystem.setShaderFogShape(FogShape.SPHERE);
			return;
		}
		if (Atmosphere.sea(partialTick) > 0 && camera.getFluidInCamera() == FogType.WATER) {
			float trench = Atmosphere.trench(partialTick);
			RenderSystem.setShaderFogStart(Mth.lerp(Atmosphere.reef(partialTick), 0F, 8F));
			RenderSystem.setShaderFogEnd(Math.min(viewDistance, Mth.lerp(trench, 62F + 34F * Atmosphere.reef(partialTick), 13F)));
			RenderSystem.setShaderFogShape(FogShape.SPHERE);
			return;
		}
		if (Atmosphere.sea(partialTick) > 0 && Atmosphere.clear(camera)) {
			float dark = Atmosphere.thicket(partialTick);
			RenderSystem.setShaderFogStart(Mth.lerp(dark, 14F, 4F));
			RenderSystem.setShaderFogEnd(Math.min(viewDistance, Mth.lerp(dark, 210F, 58F)));
			RenderSystem.setShaderFogShape(FogShape.SPHERE);
			return;
		}
		if (Atmosphere.era(partialTick) > 0 && Atmosphere.clear(camera)) {
			float ice = Atmosphere.frost(partialTick);
			float coal = Atmosphere.coal(partialTick);
			RenderSystem.setShaderFogStart(5F + 25F * ice + 3F * coal);
			RenderSystem.setShaderFogEnd(Math.min(viewDistance, 64F + 216F * ice + 90F * coal));
			RenderSystem.setShaderFogShape(FogShape.SPHERE);
			return;
		}
		float s = Atmosphere.haze(camera, partialTick);
		if (s > 0) {
			float deep = Atmosphere.abyss(partialTick);
			float end = Mth.lerp(deep, Math.min(viewDistance, Mth.lerp(Atmosphere.inferno(partialTick), 280F, 170F)), 62F);
			end = Mth.lerp(Weather.ash(partialTick), Mth.lerp(Weather.night(partialTick), end, Math.min(end, 200F)), Math.min(end, 105F));
			end = Mth.lerp(Atmosphere.storm(partialTick), end, 24F);
			RenderSystem.setShaderFogStart(Mth.lerp(s, RenderSystem.getShaderFogStart(), Mth.lerp(deep, Mth.lerp(Atmosphere.inferno(partialTick), 32F, 10F), 3F) * (1 - 0.8F * Atmosphere.storm(partialTick))));
			RenderSystem.setShaderFogEnd(Mth.lerp(s, RenderSystem.getShaderFogEnd(), end));
			RenderSystem.setShaderFogShape(FogShape.SPHERE);
		}
	}
}
