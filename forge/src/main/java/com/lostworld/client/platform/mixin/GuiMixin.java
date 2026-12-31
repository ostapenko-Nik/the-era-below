package com.lostworld.client.platform.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.lostworld.client.platform.ClientPlatform;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;

/** Forge tells nobody when the display is done. */
@Mixin(Gui.class)
abstract class GuiMixin {
	@Inject(method = "render", at = @At("TAIL"))
	private void lostworld$hud(GuiGraphics graphics, DeltaTracker delta, CallbackInfo info) {
		ClientPlatform.HUDS.forEach(hud -> hud.render(graphics, delta));
	}
}
