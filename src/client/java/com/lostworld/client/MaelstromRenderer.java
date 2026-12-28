package com.lostworld.client;

import com.lostworld.LostWorld;
import com.lostworld.block.MaelstromBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** The whirl over the way down to the sea: a turning funnel of water, foam around its lip and a spiral at the bottom. */
public class MaelstromRenderer implements BlockEntityRenderer<MaelstromBlockEntity> {
	private static final ResourceLocation WALL = LostWorld.id("textures/entity/whirl.png");
	private static final ResourceLocation EYE = LostWorld.id("textures/entity/maelstrom.png");
	private static final int SIDES = 32;
	private static final int RINGS = 12;
	private static final float[] COS = new float[SIDES + 1];
	private static final float[] SIN = new float[SIDES + 1];

	static {
		for (int i = 0; i <= SIDES; i++) {
			COS[i] = Mth.cos(Mth.TWO_PI * i / SIDES);
			SIN[i] = Mth.sin(Mth.TWO_PI * i / SIDES);
		}
	}

	@Override
	public void render(MaelstromBlockEntity eye, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
		if (Shaders.shadowPass() || eye.getLevel() == null) {
			return;
		}
		float time = eye.getLevel().getGameTime() % 24000 + partialTick;
		// The water ends a little below the top of its block.
		float top = eye.rise() + 0.9F;
		pose.pushPose();
		pose.translate(0.5, 0, 0.5);
		PoseStack.Pose at = pose.last();
		VertexConsumer wall = buffers.getBuffer(RenderType.entityTranslucent(WALL));
		for (int ring = 0; ring < RINGS; ring++) {
			float from = (float) ring / RINGS;
			float to = (ring + 1F) / RINGS;
			band(wall, at, width(from), 1 + (top - 1) * from, from, width(to), 1 + (top - 1) * to, to, time, 255, 255);
		}
		// Foam that is drawn in from the lake. It leaves no depth, or the water under it would be missing.
		VertexConsumer foam = buffers.getBuffer(RenderType.entityTranslucentEmissive(WALL));
		float lip = width(1);
		band(foam, at, lip, top + 0.03F, 1, lip + 2.2F, top + 0.04F, 1.16F, time, 255, 190);
		band(foam, at, lip + 2.2F, top + 0.04F, 1.16F, lip + 5.5F, top + 0.05F, 1.4F, time, 190, 0);
		VertexConsumer spiral = buffers.getBuffer(RenderType.entityTranslucent(EYE));
		disc(spiral, at, 3.5F, 1.03F, time * 420 * Mth.TWO_PI / 24000, 255);
		disc(spiral, at, 2.5F, 1.35F, time * 650 * Mth.TWO_PI / 24000, 120);
		pose.popPose();
	}

	/** Just inside the blocks that make room for it. */
	private static float width(float t) {
		return (float) MaelstromBlockEntity.radius(t) - 0.42F;
	}

	/** One ring of the funnel. The water turns faster the deeper it is, so the streaks wind up. */
	private static void band(VertexConsumer buffer, PoseStack.Pose pose, float r1, float y1, float t1, float r2, float y2, float t2, float time, int a1, int a2) {
		for (int i = 0; i < SIDES; i++) {
			vertex(buffer, pose, i, r1, y1, t1, time, a1);
			vertex(buffer, pose, i, r2, y2, t2, time, a2);
			vertex(buffer, pose, i + 1, r2, y2, t2, time, a2);
			vertex(buffer, pose, i + 1, r1, y1, t1, time, a1);
		}
	}

	private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, int side, float r, float y, float t, float time, int alpha) {
		float shade = 0.34F + 0.66F * Math.min(1, t);
		float u = 2F * side / SIDES - time * 0.0125F - (1 - t) * 1.1F;
		float v = t * 1.9F + time * 0.004F;
		buffer.addVertex(pose, COS[side] * r, y, SIN[side] * r).setColor(shade, 0.12F + 0.88F * shade, 0.16F + 0.84F * shade, alpha / 255F)
			.setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
	}

	private static void disc(VertexConsumer buffer, PoseStack.Pose pose, float r, float y, float turn, int alpha) {
		for (int i = 0; i < 4; i++) {
			float a = turn + Mth.HALF_PI * i;
			buffer.addVertex(pose, Mth.cos(a) * r * Mth.SQRT_OF_TWO, y, Mth.sin(a) * r * Mth.SQRT_OF_TWO).setColor(255, 255, 255, alpha)
				.setUv(i == 1 || i == 2 ? 1 : 0, i > 1 ? 1 : 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
		}
	}

	@Override
	public boolean shouldRenderOffScreen(MaelstromBlockEntity eye) {
		return true;
	}

	@Override
	public int getViewDistance() {
		return 160;
	}

	@Override
	public boolean shouldRender(MaelstromBlockEntity eye, Vec3 camera) {
		return Vec3.atCenterOf(eye.getBlockPos()).closerThan(camera, getViewDistance());
	}
}
