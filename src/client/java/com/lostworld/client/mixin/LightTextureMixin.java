package com.lostworld.client.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.lostworld.client.Atmosphere;
import com.lostworld.client.Weather;
import com.lostworld.client.CavernLight;
import com.mojang.blaze3d.platform.NativeImage;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;

/** Adds the glow that filters through the ice: real blocks can only light 15 blocks, the dome is far higher. */
@Mixin(value = LightTexture.class, priority = -1000)
abstract class LightTextureMixin implements CavernLight {
	@Shadow
	@Final
	private NativeImage lightPixels;
	@Shadow
	@Final
	private DynamicTexture lightTexture;
	@Shadow
	private boolean updateLightTexture;
	/** An update has begun and the glow is not in it yet. */
	@Unique
	private boolean lostworld$due;

	@Inject(method = "updateLightTexture", at = @At("HEAD"))
	private void lostworld$begin(float partialTick, CallbackInfo info) {
		lostworld$due = updateLightTexture;
	}

	@Override
	public void lostworld$catchUp(float partialTick) {
		if (lostworld$due) {
			lostworld$due = false;
			if (Atmosphere.strength(partialTick) > 0 || Atmosphere.sea(partialTick) > 0 || Atmosphere.era(partialTick) > 0 || Atmosphere.deep(partialTick) > 0) {
				lostworld$glow(partialTick);
				lightTexture.upload();
			}
		}
	}

	@Inject(method = "updateLightTexture", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/texture/DynamicTexture;upload()V"))
	private void lostworld$glow(float partialTick, CallbackInfo info) {
		lostworld$due = false;
		lostworld$glow(partialTick);
	}

	@Unique
	private void lostworld$glow(float partialTick) {
		if (Atmosphere.deep(partialTick) > 0) {
			lostworld$deep(partialTick);
			return;
		}
		if (Atmosphere.era(partialTick) > 0) {
			lostworld$eras(partialTick);
			return;
		}
		if (Atmosphere.sea(partialTick) > 0) {
			lostworld$sea(partialTick);
			return;
		}
		float s = Atmosphere.strength(partialTick) * (1 - 0.72F * Atmosphere.abyss(partialTick));
		float hot = Atmosphere.inferno(partialTick);
		float night = Weather.night(partialTick);
		s *= 1 - 0.25F * Weather.ash(partialTick);
		if (s <= 0) {
			return;
		}
		for (int sky = 0; sky < 16; sky++) {
			for (int block = 0; block < 16; block++) {
				int abgr = lightPixels.getPixelRGBA(block, sky);
				float b = block / 15F;
				int red = lostworld$screen(abgr & 0xFF, s * (0.34F - 0.08F * hot - 0.21F * night + 0.18F * b));
				int green = lostworld$screen(abgr >> 8 & 0xFF, s * (0.34F - 0.17F * hot * (1 - night) - 0.17F * night + 0.18F * b));
				int blue = lostworld$screen(abgr >> 16 & 0xFF, s * (0.29F - 0.17F * hot * (1 - night) - 0.07F * night + 0.15F * b));
				lightPixels.setPixelRGBA(block, sky, 0xFF000000 | blue << 16 | green << 8 | red);
			}
		}
	}

	/** Day through the ice in one age, a green gloom in the other, and next to nothing in the tunnels between them. */
	@Unique
	private void lostworld$eras(float partialTick) {
		float ice = Atmosphere.frost(partialTick);
		float coal = Atmosphere.coal(partialTick);
		for (int sky = 0; sky < 16; sky++) {
			for (int block = 0; block < 16; block++) {
				int abgr = lightPixels.getPixelRGBA(block, sky);
				float b = block / 15F;
				int red = lostworld$screen(abgr & 0xFF, 0.03F + 0.37F * ice + 0.33F * coal + 0.12F * b);
				int green = lostworld$screen(abgr >> 8 & 0xFF, 0.03F + 0.44F * ice + 0.33F * coal + 0.1F * b);
				int blue = lostworld$screen(abgr >> 16 & 0xFF, 0.035F + 0.5F * ice + 0.17F * coal + 0.07F * b);
				lightPixels.setPixelRGBA(block, sky, 0xFF000000 | blue << 16 | green << 8 | red);
			}
		}
	}

	/** Just enough blue to tell a wall from the open water; rust between the smokers. */
	@Unique
	private void lostworld$deep(float partialTick) {
		float vents = Atmosphere.vents(partialTick);
		float vault = Atmosphere.vault(partialTick);
		float dome = Atmosphere.dome(partialTick);
		float wrecks = Atmosphere.wrecks(partialTick);
		for (int sky = 0; sky < 16; sky++) {
			for (int block = 0; block < 16; block++) {
				int abgr = lightPixels.getPixelRGBA(block, sky);
				float b = block / 15F;
				int red = lostworld$screen(abgr & 0xFF, 0.24F + 0.14F * vents + 0.07F * vault + 0.03F * dome + 0.05F * wrecks + 0.12F * b);
				int green = lostworld$screen(abgr >> 8 & 0xFF, 0.35F - 0.09F * vents + 0.12F * vault + 0.06F * dome + 0.08F * wrecks + 0.15F * b);
				int blue = lostworld$screen(abgr >> 16 & 0xFF, 0.43F - 0.24F * vents + 0.13F * vault + 0.02F * dome - 0.02F * wrecks + 0.16F * b);
				lightPixels.setPixelRGBA(block, sky, 0xFF000000 | blue << 16 | green << 8 | red);
			}
		}
	}

	/** Cold light from the threads on the roof; next to none of it gets through the caps of the thicket. */
	@Unique
	private void lostworld$sea(float partialTick) {
		float dark = Atmosphere.thicket(partialTick);
		float pale = Atmosphere.graveyard(partialTick);
		float reef = Atmosphere.reef(partialTick);
		float down = 1 - 0.85F * Atmosphere.trench(partialTick);
		for (int sky = 0; sky < 16; sky++) {
			for (int block = 0; block < 16; block++) {
				int abgr = lightPixels.getPixelRGBA(block, sky);
				float b = block / 15F;
				int red = lostworld$screen(abgr & 0xFF, (0.13F - 0.09F * dark + 0.12F * pale + 0.06F * reef + 0.1F * b) * down);
				int green = lostworld$screen(abgr >> 8 & 0xFF, (0.21F - 0.15F * dark + 0.05F * pale + 0.12F * reef + 0.14F * b) * down);
				int blue = lostworld$screen(abgr >> 16 & 0xFF, (0.27F - 0.19F * dark - 0.02F * pale + 0.1F * reef + 0.18F * b) * down);
				lightPixels.setPixelRGBA(block, sky, 0xFF000000 | blue << 16 | green << 8 | red);
			}
		}
	}

	private static int lostworld$screen(int value, float add) {
		return (int) (255 - (255 - value) * (1 - add));
	}
}
