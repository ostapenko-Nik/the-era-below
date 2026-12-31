package com.lostworld.client;

import com.lostworld.LostWorld;
import com.lostworld.entity.Leech;
import com.lostworld.entity.Leviathan;
import com.lostworld.entity.LeviathanShape;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** A bloated worm with its head sunk into the hide, the rest of it swaying above. */
class LeechRenderer extends EntityRenderer<Leech> {
	private static final ResourceLocation SKIN = LostWorld.id("textures/entity/leviathan_leech.png");
	/** Radius along the body from the bite to the tip of the tail. */
	private static final float[] GIRTH = {0.95F, 0.72F, 0.62F, 0.78F, 0.92F, 0.9F, 0.74F, 0.52F, 0.3F, 0.08F};
	private static final int AROUND = 10;

	LeechRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public void render(Leech leech, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		Leviathan host = leech.host();
		float size = leech.queen() ? 1.75F : 1.1F;
		float bulge = Mth.lerp(partial, leech.bulgeO, leech.bulge);
		float time = leech.tickCount + partial + leech.index() * 17;
		boolean hidden = leech.queen() && host != null && host.shielded();
		int color = leech.flash > 0 ? 0xFFFF6A5A : hidden ? 0xFF8C8CA0 : leech.queen() ? 0xFFFFD0A0 : -1;
		pose.pushPose();
		pose.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(partial, leech.yRotO, leech.getYRot())));
		if (host != null) {
			pose.translate(0, LeviathanShape.stroke(Leviathan.SPOTS[leech.index()][1], host.tickCount + partial, host.strength), 0);
			LeviathanRenderer.tilt(pose, Leviathan.SPOTS[leech.index()][0], Leviathan.SPOTS[leech.index()][1]);
		}
		pose.scale(size, size, size);
		int glow = LightTexture.pack(Math.max(LightTexture.block(light), hidden ? 4 : 9), LightTexture.sky(light));
		VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(SKIN));
		int rings = GIRTH.length - 1;
		float[] last = null;
		for (int i = 0; i <= rings; i++) {
			float t = (float) i / rings;
			float bend = t * t * (0.9F + 0.35F * Mth.sin(time * 0.06F));
			float x = bend * Mth.sin(time * 0.045F);
			float z = -bend * (1.1F + 0.4F * Mth.cos(time * 0.05F));
			float y = 0.1F + 2.2F * t * (1 - 0.18F * t) - 0.35F * bulge * t;
			float wave = 1 + 0.07F * Mth.sin(time * 0.14F - i * 0.9F);
			float r = GIRTH[i] * wave * (1 + 0.42F * bulge * Mth.sin(Math.min(1, t * 1.3F) * Mth.PI));
			float[] ring = {x, y, z, r, t};
			if (last != null) {
				for (int k = 0; k < AROUND; k++) {
					corner(pose, out, last, k, color, glow);
					corner(pose, out, last, k + 1, color, glow);
					corner(pose, out, ring, k + 1, color, glow);
					corner(pose, out, ring, k, color, glow);
				}
			}
			last = ring;
		}
		pose.popPose();
		super.render(leech, yaw, partial, pose, buffers, light);
	}

	private static void corner(PoseStack pose, VertexConsumer out, float[] ring, int k, int color, int light) {
		float a = Mth.TWO_PI * k / AROUND;
		float c = Mth.cos(a);
		float s = Mth.sin(a);
		out.addVertex(pose.last(), ring[0] + c * ring[3], ring[1], ring[2] + s * ring[3]).setColor(color).setUv((float) k / AROUND, ring[4]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose.last(), c, 0.2F, s);
	}

	@Override
	public ResourceLocation getTextureLocation(Leech leech) {
		return SKIN;
	}
}
