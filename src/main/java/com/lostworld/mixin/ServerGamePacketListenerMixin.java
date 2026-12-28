package com.lostworld.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.lostworld.entity.Hull;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;

/** The server measures a blow to the part of the body that is closest, not to the middle. */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class ServerGamePacketListenerMixin {
	@Shadow
	public ServerPlayer player;

	@WrapOperation(method = "handleInteract", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getBoundingBox()Lnet/minecraft/world/phys/AABB;"))
	private AABB lostworld$body(Entity entity, Operation<AABB> original) {
		Hull hull = Hull.of(entity);
		AABB box = original.call(entity);
		if (hull == null || box.distanceToSqr(player.getEyePosition()) < 1) {
			return box;
		}
		return AABB.ofSize(hull.nearest(player.getEyePosition()), 0.01, 0.01, 0.01);
	}
}
