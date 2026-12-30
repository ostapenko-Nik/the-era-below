package com.lostworld.client;

import com.lostworld.entity.Bathyscaphe;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Hull, screw and window. Whoever sits inside looks out past the glass, over a panel whose needles tell the truth. */
class BathyscapheRenderer extends EntityRenderer<Bathyscaphe> {
	private static final float MIDDLE = 1.2F;

	BathyscapheRenderer(EntityRendererProvider.Context context) {
		super(context);
		shadowRadius = 1.2F;
	}

	@Override
	public void render(Bathyscaphe craft, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		Minecraft client = Minecraft.getInstance();
		boolean inside = client.player != null && client.player.getVehicle() == craft && client.options.getCameraType().isFirstPerson();
		// Its own lamp keeps the hull from being a black hole.
		int glow = craft.lamp() ? LightTexture.pack(Math.max(LightTexture.block(light), 11), LightTexture.sky(light)) : light;
		pose.pushPose();
		pose.translate(0, MIDDLE, 0);
		pose.mulPose(Axis.YP.rotationDegrees(-yaw));
		pose.mulPose(Axis.XP.rotationDegrees(Mth.lerp(partial, craft.xRotO, craft.getXRot())));
		pose.translate(0, -MIDDLE, 0);
		SolidModels.render(SolidModels.CRAFT, pose, buffers, false, glow);
		pose.pushPose();
		pose.translate(0, MIDDLE, 0);
		pose.mulPose(Axis.ZP.rotation(Mth.lerp(partial, craft.screwO, craft.screw)));
		pose.translate(0, -MIDDLE, 0);
		SolidModels.render(SolidModels.SCREW, pose, buffers, false, glow);
		pose.popPose();
		// The cabin has a lamp of its own.
		int cabin = craft.isVehicle() ? LightTexture.pack(13, 0) : glow;
		SolidModels.render(SolidModels.INSIDE, pose, buffers, false, cabin);
		float[] shown = {craft.depth() / 110F, 1 - craft.damage() / (float) Bathyscaphe.HULL, craft.pace / 0.42F};
		for (int i = 0; i < 3; i++) {
			pose.pushPose();
			pose.translate(0.58F - i * 0.21F, MIDDLE - 0.035F, 0.372F);
			pose.mulPose(Axis.ZP.rotationDegrees(Mth.clamp(shown[i], 0, 1) * 270 - 135));
			SolidModels.render(SolidModels.NEEDLE, pose, buffers, false, LightTexture.FULL_BRIGHT);
			pose.popPose();
		}
		pose.pushPose();
		pose.translate(-0.065F, MIDDLE - 0.11F, 0.41F);
		pose.mulPose(Axis.XP.rotationDegrees(Mth.clamp(shown[2], 0, 1) * 55 - 25));
		SolidModels.render(SolidModels.LEVER, pose, buffers, false, cabin);
		pose.popPose();
		if (!inside) {
			SolidModels.render(SolidModels.GLASS, pose, buffers, true, glow);
		}
		pose.popPose();
		super.render(craft, yaw, partial, pose, buffers, light);
	}

	@Override
	public ResourceLocation getTextureLocation(Bathyscaphe craft) {
		return TextureAtlas.LOCATION_BLOCKS;
	}
}
