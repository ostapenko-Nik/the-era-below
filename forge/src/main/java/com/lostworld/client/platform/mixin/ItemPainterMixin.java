package com.lostworld.client.platform.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.lostworld.client.platform.ClientPlatform;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Items without a model of their own are drawn by the mod. */
@Mixin(BlockEntityWithoutLevelRenderer.class)
abstract class ItemPainterMixin {
	@Inject(method = "renderByItem", at = @At("HEAD"), cancellable = true)
	private void lostworld$paint(ItemStack stack, ItemDisplayContext mode, PoseStack pose, MultiBufferSource buffers, int light, int overlay, CallbackInfo info) {
		ClientPlatform.ItemPainter painter = ClientPlatform.PAINTERS.get(stack.getItem());
		if (painter != null) {
			painter.render(stack, mode, pose, buffers, light, overlay);
			info.cancel();
		}
	}
}
