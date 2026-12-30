package com.lostworld.client;

import com.lostworld.LostWorld;
import com.lostworld.entity.WindRing;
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

/** Two hoops that turn against each other: gold for the ring to fly through, pale for the one after it. */
class WindRingRenderer extends EntityRenderer<WindRing> {
	private static final ResourceLocation TEXTURE = LostWorld.id("textures/entity/wind_ring.png");
	private static final int PARTS = 32;

	WindRingRenderer(EntityRendererProvider.Context context) {
		super(context);
		shadowRadius = 0;
	}

	@Override
	public void render(WindRing ring, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		float time = ring.tickCount + partial;
		float grown = Mth.clamp(time / 12, 0, 1);
		boolean next = ring.next();
		VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucentEmissive(TEXTURE));
		pose.pushPose();
		pose.mulPose(Axis.YP.rotationDegrees(-ring.getYRot()));
		float radius = (float) WindRing.RADIUS * grown * (next ? 1 + 0.03F * Mth.sin(time * 0.2F) : 0.92F);
		int colour = next ? 0xFFFFD25A : 0x90BFE6F2;
		hoop(pose, out, radius, 0.5F, 0.42F, time * 0.03F, colour);
		hoop(pose, out, radius - 0.55F, 0.22F, 0.2F, -time * 0.05F, next ? 0xE0FFF4C8 : 0x60FFFFFF);
		pose.popPose();
		super.render(ring, yaw, partial, pose, buffers, light);
	}

	/** A band around the z axis, with its flat face to the front and an edge to the inside. */
	private static void hoop(PoseStack pose, VertexConsumer out, float radius, float broad, float deep, float turn, int colour) {
		PoseStack.Pose at = pose.last();
		for (int i = 0; i < PARTS; i++) {
			float a = turn + i * Mth.TWO_PI / PARTS;
			float b = turn + (i + 1) * Mth.TWO_PI / PARTS;
			float u = i % 4 / 4F;
			float ax = Mth.cos(a);
			float ay = Mth.sin(a);
			float bx = Mth.cos(b);
			float by = Mth.sin(b);
			float in = radius - broad;
			for (int side = -1; side <= 1; side += 2) {
				float z = side * deep / 2;
				corner(at, out, ax * radius, ay * radius, z, u, 0, side, colour);
				corner(at, out, bx * radius, by * radius, z, u + 0.25F, 0, side, colour);
				corner(at, out, bx * in, by * in, z, u + 0.25F, 1, side, colour);
				corner(at, out, ax * in, ay * in, z, u, 1, side, colour);
			}
			for (float r : new float[] {radius, in}) {
				corner(at, out, ax * r, ay * r, -deep / 2, u, 0, 1, colour);
				corner(at, out, bx * r, by * r, -deep / 2, u + 0.25F, 0, 1, colour);
				corner(at, out, bx * r, by * r, deep / 2, u + 0.25F, 1, 1, colour);
				corner(at, out, ax * r, ay * r, deep / 2, u, 1, 1, colour);
			}
		}
	}

	private static void corner(PoseStack.Pose at, VertexConsumer out, float x, float y, float z, float u, float v, int side, int colour) {
		out.addVertex(at, x, y, z).setColor(colour).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(at, 0, 0, side);
	}

	@Override
	public ResourceLocation getTextureLocation(WindRing ring) {
		return TEXTURE;
	}
}
