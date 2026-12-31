package com.lostworld.client;

import org.joml.Matrix4f;

import com.lostworld.entity.SeaBeast;
import com.lostworld.entity.TideChariot;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** The shell and the traces that run from its horns to the beasts ahead. */
class TideChariotRenderer extends EntityRenderer<TideChariot> {
	private static final float MIDDLE = 1.15F;

	TideChariotRenderer(EntityRendererProvider.Context context) {
		super(context);
		shadowRadius = 1.3F;
	}

	@Override
	public void render(TideChariot craft, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		Minecraft client = Minecraft.getInstance();
		boolean inside = client.player != null && client.player.getVehicle() == craft && client.options.getCameraType().isFirstPerson();
		int glow = craft.lamp() ? LightTexture.pack(Math.max(LightTexture.block(light), 11), LightTexture.sky(light)) : light;
		float tip = Mth.lerp(partial, craft.xRotO, craft.getXRot());
		pose.pushPose();
		pose.translate(0, MIDDLE, 0);
		pose.mulPose(Axis.YP.rotationDegrees(-yaw));
		pose.mulPose(Axis.XP.rotationDegrees(tip));
		pose.translate(0, -MIDDLE, 0);
		SolidModels.render(SolidModels.CHARIOT, pose, buffers, false, glow);
		if (!inside) {
			SolidModels.render(SolidModels.CHARIOT_GLASS, pose, buffers, true, glow);
		}
		pose.popPose();

		Vec3 here = craft.getPosition(partial);
		VertexConsumer out;
		for (SeaBeast beast : craft.team()) {
			Vec3 middle = beast.getPosition(partial).subtract(here).add(0, beast.getBbHeight() * 0.5, 0);
			double wide = beast.getBbWidth() * 0.42;
			for (int side = -1; side <= 1; side += 2) {
				Vec3 horn = turned(new Vec3(side * 0.72, 0.78 - MIDDLE, 1.72), yaw, tip).add(0, MIDDLE, 0);
				Vec3 flank = middle.add(turned(new Vec3(side * wide, 0, 0), yaw, tip));
				out = buffers.getBuffer(RenderType.leash());
				rope(pose, out, horn, flank, new Vec3(0, 0.045, 0), glow);
				out = buffers.getBuffer(RenderType.leash());
				rope(pose, out, horn, flank, turned(new Vec3(0.045, 0, 0), yaw, 0), glow);
			}
		}
		super.render(craft, yaw, partial, pose, buffers, light);
	}

	private static Vec3 turned(Vec3 at, float yaw, float tip) {
		return at.xRot(-tip * Mth.DEG_TO_RAD).yRot(-yaw * Mth.DEG_TO_RAD);
	}

	private static void rope(PoseStack pose, VertexConsumer out, Vec3 from, Vec3 to, Vec3 half, int light) {
		Matrix4f matrix = pose.last().pose();
		for (int i = 0; i <= 14; i++) {
			float t = i / 14F;
			Vec3 at = from.lerp(to, t).add(0, -0.5 * t * (1 - t), 0);
			float shade = i % 2 == 0 ? 0.8F : 1;
			for (int s = -1; s <= 1; s += 2) {
				out.addVertex(matrix, (float) (at.x + half.x * s), (float) (at.y + half.y * s), (float) (at.z + half.z * s)).setColor(0.78F * shade, 0.62F * shade, 0.36F * shade, 1).setLight(light);
			}
		}
	}

	@Override
	public ResourceLocation getTextureLocation(TideChariot craft) {
		return TextureAtlas.LOCATION_BLOCKS;
	}
}
