package com.lostworld.client;

import org.joml.Matrix4f;

import com.lostworld.entity.Pteranodon;
import com.lostworld.entity.RopeAnchor;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Draws the ropes of both hooks: from the hand to the anchor in the rock, and to a pteranodon on the line. */
final class RopeRenderer {
	private RopeRenderer() {
	}

	static void render(WorldRenderContext context) {
		Minecraft client = Minecraft.getInstance();
		if (client.level == null || context.consumers() == null || context.matrixStack() == null) {
			return;
		}
		float partial = context.tickCounter().getGameTimeDeltaPartialTick(true);
		for (Entity entity : client.level.entitiesForRendering()) {
			if (entity instanceof RopeAnchor anchor && anchor.holder() != null) {
				Vec3 end = anchor.position();
				Vec3 from = hand(client, anchor.holder(), partial);
				draw(client, context, from, end, 0, 0.035F, false);
				Vec3 back = from.subtract(end).normalize().scale(0.35);
				draw(client, context, end.add(back), end, 0, 0.09F, true);
			} else if (entity instanceof Pteranodon flyer && flyer.hooker() != null) {
				Vec3 end = flyer.getPosition(partial).add(0, 1.7, 0);
				Vec3 from = hand(client, flyer.hooker(), partial);
				draw(client, context, from, end, Math.min(1.2, from.distanceTo(end) * 0.03), 0.035F, false);
			}
		}
	}

	private static Vec3 hand(Minecraft client, Player player, float partial) {
		boolean own = player == client.player && client.options.getCameraType().isFirstPerson();
		double yaw = Mth.lerp(partial, player.yRotO, player.getYRot()) * Mth.DEG_TO_RAD;
		Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw)).scale(player.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? 1 : -1);
		if (own) {
			return player.getEyePosition(partial).add(player.getViewVector(partial).scale(0.7)).add(right.scale(0.36)).add(0, -0.24, 0);
		}
		return player.getPosition(partial).add(right.scale(0.38)).add(-Math.sin(yaw) * 0.3, 1.15, Math.cos(yaw) * 0.3);
	}

	private static void draw(Minecraft client, WorldRenderContext context, Vec3 from, Vec3 to, double sag, float thick, boolean iron) {
		Vec3 camera = context.camera().getPosition();
		PoseStack pose = context.matrixStack();
		MultiBufferSource buffers = context.consumers();
		Vec3 way = to.subtract(from);
		Vec3 side = way.cross(new Vec3(0, 1, 0));
		side = side.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : side.normalize();
		Vec3 up = side.cross(way).normalize();
		int parts = iron ? 1 : Math.max(8, (int) (way.length() * 1.5));
		pose.pushPose();
		pose.translate(from.x - camera.x, from.y - camera.y, from.z - camera.z);
		Matrix4f matrix = pose.last().pose();
		for (Vec3 wide : new Vec3[] {side, up}) {
			VertexConsumer out = buffers.getBuffer(RenderType.leash());
			for (int i = 0; i <= parts; i++) {
				float t = (float) i / parts;
				Vec3 at = way.scale(t).add(0, -4 * sag * t * (1 - t), 0);
				int light = LevelRenderer.getLightColor(client.level, BlockPos.containing(from.add(at)));
				float shade = iron ? 1 : i % 2 == 0 ? 0.78F : 1;
				// Close to the eye the rope would look like a plank.
				float half = iron ? thick : Math.min(thick, 0.008F + 0.012F * (float) at.length());
				for (int s = -1; s <= 1; s += 2) {
					out.addVertex(matrix, (float) (at.x + wide.x * half * s), (float) (at.y + wide.y * half * s), (float) (at.z + wide.z * half * s))
						.setColor((iron ? 0.36F : 0.56F) * shade, (iron ? 0.37F : 0.43F) * shade, (iron ? 0.4F : 0.27F) * shade, 1).setLight(light);
				}
			}
		}
		pose.popPose();
	}
}
