package com.lostworld.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.lostworld.entity.Hull;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** F3+B shows the boxes of a long body as well, in the green of the dragon's. */
@Mixin(EntityRenderDispatcher.class)
abstract class EntityRenderDispatcherMixin {
	@Inject(method = "renderHitbox", at = @At("TAIL"))
	private static void lostworld$body(PoseStack pose, VertexConsumer lines, Entity entity, float partial, float red, float green, float blue, CallbackInfo info) {
		Hull hull = Hull.of(entity);
		if (hull == null) {
			return;
		}
		Vec3 up = hull.joint().subtract(entity.position());
		pose.pushPose();
		pose.translate(up.x, up.y, up.z);
		pose.mulPose(Axis.YP.rotation(-hull.yaw()));
		pose.mulPose(Axis.XP.rotation(hull.pitch()));
		pose.scale((float) hull.scale(), (float) hull.scale(), (float) hull.scale());
		for (AABB box : hull.boxes()) {
			LevelRenderer.renderLineBox(pose, lines, box, 0.25F, 1, 0, 1);
		}
		pose.popPose();
	}
}
