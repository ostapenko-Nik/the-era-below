package com.lostworld.client;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.lostworld.block.SunbeamIceBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** A slanted, widening shaft of light: nested additive prisms fading out towards the ground. */
public class SunbeamRenderer implements BlockEntityRenderer<SunbeamIceBlockEntity> {
	private static final int SIDES = 6;
	private static final int LAYERS = 3;
	/** Share of the length at which a shaft is brightest. */
	private static final float BRIGHTEST = 0.17F;
	private static final float[] COS = new float[SIDES + 1];
	private static final float[] SIN = new float[SIDES + 1];
	private static final float LENGTH = 105;

	static {
		for (int i = 0; i <= SIDES; i++) {
			COS[i] = Mth.cos(Mth.TWO_PI * i / SIDES);
			SIN[i] = Mth.sin(Mth.TWO_PI * i / SIDES);
		}
	}

	@Override
	public void render(SunbeamIceBlockEntity beam, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
		if (Shaders.shadowPass()) {
			return;
		}
		BlockPos pos = beam.getBlockPos();
		long hash = Mth.getSeed(pos);
		float width = 2.2F + (hash >>> 8 & 7) * 0.35F;
		long time = beam.getLevel() == null ? 0 : beam.getLevel().getGameTime() % 24000;
		float shimmer = 0.9F + 0.1F * Mth.sin((time + partialTick) * 0.015F + (hash >>> 16 & 63));
		VertexConsumer buffer = buffers.getBuffer(RenderType.dragonRays());
		Matrix4f matrix = pose.last().pose();
		// Every beam leans the same way, as if one sun stood above the glacier.
		float leanX = LENGTH * 0.26F;
		float leanZ = LENGTH * 0.12F;
		Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
		if (behind(camera, pos, leanX, leanZ)) {
			return;
		}
		// Far ones drown in the haze: fewer nested shells do.
		double dx = pos.getX() - camera.x;
		double dz = pos.getZ() - camera.z;
		int layers = dx * dx + dz * dz > 80 * 80 ? 1 : LAYERS;
		int alpha = (int) (24 / layers * shimmer);
		for (int layer = 1; layer <= layers; layer++) {
			float top = width * layer / layers;
			// Nothing at the roof, brightest some way below it: the shaft does not point at the block it comes from.
			ring(buffer, matrix, leanX, leanZ, top, 0, BRIGHTEST, 0, alpha);
			ring(buffer, matrix, leanX, leanZ, top, BRIGHTEST, 1, alpha, 0);
		}
	}

	/** One stretch of a shell, from one share of the length to another. */
	private static void ring(VertexConsumer buffer, Matrix4f matrix, float leanX, float leanZ, float top, float from, float to, int a1, int a2) {
		float r1 = top * (1 + 1.4F * from);
		float r2 = top * (1 + 1.4F * to);
		for (int i = 0; i < SIDES; i++) {
			float ax = COS[i];
			float az = SIN[i];
			float bx = COS[i + 1];
			float bz = SIN[i + 1];
			vertex(buffer, matrix, leanX * from + ax * r1, -LENGTH * from, leanZ * from + az * r1, a1);
			vertex(buffer, matrix, leanX * from + bx * r1, -LENGTH * from, leanZ * from + bz * r1, a1);
			vertex(buffer, matrix, leanX * to + bx * r2, -LENGTH * to, leanZ * to + bz * r2, a2);
			vertex(buffer, matrix, leanX * from + ax * r1, -LENGTH * from, leanZ * from + az * r1, a1);
			vertex(buffer, matrix, leanX * to + bx * r2, -LENGTH * to, leanZ * to + bz * r2, a2);
			vertex(buffer, matrix, leanX * to + ax * r2, -LENGTH * to, leanZ * to + az * r2, a2);
		}
	}

	/** The whole shaft lies behind the viewer. */
	private static boolean behind(Vec3 camera, BlockPos pos, float leanX, float leanZ) {
		Vector3f look = Minecraft.getInstance().gameRenderer.getMainCamera().getLookVector();
		double x = pos.getX() + 0.5 - camera.x;
		double y = pos.getY() - camera.y;
		double z = pos.getZ() + 0.5 - camera.z;
		double top = x * look.x + y * look.y + z * look.z;
		double bottom = top + leanX * look.x - LENGTH * look.y + leanZ * look.z;
		return Math.max(top, bottom) < -12;
	}

	private static void vertex(VertexConsumer buffer, Matrix4f matrix, float x, float y, float z, int alpha) {
		buffer.addVertex(matrix, x + 0.5F, y, z + 0.5F).setColor(255, 236, 170, alpha);
	}

	@Override
	public boolean shouldRenderOffScreen(SunbeamIceBlockEntity beam) {
		return true;
	}

	@Override
	public int getViewDistance() {
		return 160;
	}

	@Override
	public boolean shouldRender(SunbeamIceBlockEntity beam, Vec3 camera) {
		return Vec3.atCenterOf(beam.getBlockPos()).multiply(1, 0, 1).closerThan(camera.multiply(1, 0, 1), getViewDistance());
	}
}
