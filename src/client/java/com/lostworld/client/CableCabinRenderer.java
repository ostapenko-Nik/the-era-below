package com.lostworld.client;

import com.lostworld.entity.CableCabin;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** The cabin, swinging a little under its cable while it runs. */
class CableCabinRenderer extends EntityRenderer<CableCabin> {
	CableCabinRenderer(EntityRendererProvider.Context context) {
		super(context);
		shadowRadius = 0;
	}

	@Override
	public void render(CableCabin cabin, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		pose.pushPose();
		pose.mulPose(Axis.YP.rotationDegrees(-yaw));
		float swing = cabin.moves() ? 1.6F : 0.5F;
		float time = cabin.tickCount + partial;
		pose.translate(0, CableCabin.HANGS, 0);
		pose.mulPose(Axis.ZP.rotationDegrees(swing * Mth.sin(time * 0.07F)));
		pose.mulPose(Axis.XP.rotationDegrees(swing * 0.6F * Mth.sin(time * 0.05F + 1)));
		pose.translate(0, -CableCabin.HANGS, 0);
		SolidModels.render(SolidModels.CABIN, pose, buffers, false, light);
		pose.popPose();
		super.render(cabin, yaw, partial, pose, buffers, light);
	}

	@Override
	public ResourceLocation getTextureLocation(CableCabin cabin) {
		return TextureAtlas.LOCATION_BLOCKS;
	}
}
