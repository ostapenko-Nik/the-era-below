package com.lostworld.client;

import com.lostworld.block.CablePylonBlock;
import com.lostworld.block.CablePylonEntity;
import com.lostworld.world.CableWays;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import org.joml.Matrix4f;

/** Every pylon draws its half of each cable. */
class CableRenderer implements BlockEntityRenderer<CablePylonEntity> {
	private static final float THICK = 0.035F;

	@Override
	public void render(CablePylonEntity pylon, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
		if (pylon.ends.isEmpty() || pylon.getLevel() == null || !pylon.getBlockState().hasProperty(CablePylonBlock.FACING)) {
			return;
		}
		BlockPos foot = pylon.getBlockPos();
		Vec3 from = CablePylonBlock.wheel(foot, pylon.getBlockState().getValue(CablePylonBlock.FACING));
		Vec3 origin = Vec3.atLowerCornerOf(foot);
		Matrix4f matrix = pose.last().pose();
		for (Vec3 to : pylon.ends) {
			Vec3 way = to.subtract(from);
			Vec3 side = way.cross(new Vec3(0, 1, 0));
			side = side.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : side.normalize();
			Vec3 up = side.cross(way).normalize();
			int parts = Math.max(4, (int) (way.length() / 2.5));
			for (Vec3 wide : new Vec3[] {side, up}) {
				VertexConsumer out = buffers.getBuffer(RenderType.leash());
				for (int i = 0; i <= parts; i++) {
					double t = 0.5 * i / parts;
					Vec3 in = CableWays.on(from, to, t);
					Vec3 at = in.subtract(origin);
					int shine = LevelRenderer.getLightColor(pylon.getLevel(), BlockPos.containing(in));
					float shade = i % 2 == 0 ? 0.8F : 1;
					for (int s = -1; s <= 1; s += 2) {
						out.addVertex(matrix, (float) (at.x + wide.x * THICK * s), (float) (at.y + wide.y * THICK * s), (float) (at.z + wide.z * THICK * s)).setColor(0.2F * shade, 0.21F * shade, 0.24F * shade, 1).setLight(shine);
					}
				}
			}
		}
	}

	@Override
	public boolean shouldRenderOffScreen(CablePylonEntity pylon) {
		return true;
	}

	@Override
	public int getViewDistance() {
		return 200;
	}
}
