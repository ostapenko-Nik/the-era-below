package com.lostworld.client;

import com.lostworld.entity.RisingChest;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** The chest slides up out of the floor, trembling. */
class RisingChestRenderer extends EntityRenderer<RisingChest> {
	RisingChestRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public void render(RisingChest chest, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		float risen = chest.risen(partial);
		if (risen <= 0) {
			return;
		}
		float tremble = risen < 1 ? 0.025F : 0;
		float age = chest.tickCount + partial;
		pose.pushPose();
		pose.translate(-0.5 + Mth.sin(age * 2.9F) * tremble, -1.05 * (1 - risen), -0.5 + Mth.cos(age * 2.3F) * tremble);
		Minecraft.getInstance().getBlockRenderer().renderSingleBlock(chest.chest(), pose, buffers, light, OverlayTexture.NO_OVERLAY);
		pose.popPose();
	}

	@Override
	public ResourceLocation getTextureLocation(RisingChest chest) {
		return TextureAtlas.LOCATION_BLOCKS;
	}
}
