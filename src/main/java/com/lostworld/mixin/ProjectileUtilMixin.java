package com.lostworld.mixin;

import java.util.function.Predicate;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.lostworld.entity.Hull;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** Blows and arrows find the whole body of a long swimmer. */
@Mixin(ProjectileUtil.class)
abstract class ProjectileUtilMixin {
	@Inject(method = "getEntityHitResult(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;D)Lnet/minecraft/world/phys/EntityHitResult;", at = @At("RETURN"), cancellable = true)
	private static void lostworld$look(Entity viewer, Vec3 from, Vec3 to, AABB search, Predicate<Entity> wanted, double limit, CallbackInfoReturnable<EntityHitResult> info) {
		EntityHitResult found = info.getReturnValue();
		EntityHitResult better = Hull.closest(viewer, from, to, search, wanted, 0, limit, found);
		if (better != found) {
			info.setReturnValue(better);
		}
	}

	@Inject(method = "getEntityHitResult(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;F)Lnet/minecraft/world/phys/EntityHitResult;", at = @At("RETURN"), cancellable = true)
	private static void lostworld$fly(Level level, Entity shot, Vec3 from, Vec3 to, AABB search, Predicate<Entity> wanted, float margin, CallbackInfoReturnable<EntityHitResult> info) {
		// Whatever else the shot has met on so short a way counts first.
		if (info.getReturnValue() == null) {
			EntityHitResult better = Hull.closest(shot, from, to, search, wanted, margin, Double.MAX_VALUE, null);
			if (better != null) {
				info.setReturnValue(better);
			}
		}
	}
}
