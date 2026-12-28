package com.lostworld.client;

import java.util.List;

import com.lostworld.block.BeamLensBlock;
import com.lostworld.block.BeamLensBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;

import org.joml.Matrix4f;

/** The beam of the hall of light: two nested square rods from corner to corner. */
public class BeamRenderer implements BlockEntityRenderer<BeamLensBlockEntity> {
	@Override
	public void render(BeamLensBlockEntity lens, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
		if (lens.getLevel() == null || Shaders.shadowPass()) {
			return;
		}
		List<BlockPos> corners = BeamLensBlockEntity.trace(lens.getLevel(), lens.getBlockPos(), lens.getBlockState().getValue(BeamLensBlock.FACING));
		VertexConsumer buffer = buffers.getBuffer(RenderType.lightning());
		Matrix4f matrix = pose.last().pose();
		BlockPos origin = lens.getBlockPos();
		float pulse = 0.85F + 0.15F * Mth.sin((lens.getLevel().getGameTime() % 24000 + partialTick) * 0.12F);
		for (int i = 1; i < corners.size(); i++) {
			BlockPos a = corners.get(i - 1);
			BlockPos b = corners.get(i);
			Direction way = Direction.getNearest(b.getX() - a.getX(), 0, b.getZ() - a.getZ());
			float ax = a.getX() - origin.getX() + 0.5F + (i == 1 ? way.getStepX() * 0.5F : 0);
			float az = a.getZ() - origin.getZ() + 0.5F + (i == 1 ? way.getStepZ() * 0.5F : 0);
			float bx = b.getX() - origin.getX() + 0.5F - (i == corners.size() - 1 ? way.getStepX() * 0.5F : 0);
			float bz = b.getZ() - origin.getZ() + 0.5F - (i == corners.size() - 1 ? way.getStepZ() * 0.5F : 0);
			rod(buffer, matrix, ax, az, bx, bz, 0.05F, (int) (230 * pulse));
			rod(buffer, matrix, ax, az, bx, bz, 0.13F, (int) (70 * pulse));
		}
	}

	private static void rod(VertexConsumer buffer, Matrix4f matrix, float ax, float az, float bx, float bz, float w, int alpha) {
		boolean along = Math.abs(bx - ax) > Math.abs(bz - az);
		float wx = along ? 0 : w;
		float wz = along ? w : 0;
		float[][] ring = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}, {-1, -1}};
		for (int k = 0; k < 4; k++) {
			for (int face = 0; face < 2; face++) {
				// Both sides of each wall: the beam is seen from inside as well.
				float[] p = ring[face == 0 ? k : k + 1];
				float[] q = ring[face == 0 ? k + 1 : k];
				vertex(buffer, matrix, ax + p[0] * wx, 0.5F + p[1] * w, az + p[0] * wz, alpha);
				vertex(buffer, matrix, ax + q[0] * wx, 0.5F + q[1] * w, az + q[0] * wz, alpha);
				vertex(buffer, matrix, bx + q[0] * wx, 0.5F + q[1] * w, bz + q[0] * wz, alpha);
				vertex(buffer, matrix, bx + p[0] * wx, 0.5F + p[1] * w, bz + p[0] * wz, alpha);
			}
		}
	}

	private static void vertex(VertexConsumer buffer, Matrix4f matrix, float x, float y, float z, int alpha) {
		buffer.addVertex(matrix, x, y, z).setColor(150, 240, 225, alpha);
	}

	@Override
	public boolean shouldRenderOffScreen(BeamLensBlockEntity lens) {
		return true;
	}

	@Override
	public int getViewDistance() {
		return 64;
	}
}
