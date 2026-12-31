package com.lostworld.mixin;

import java.util.ArrayList;
import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.lostworld.entity.Leviathan;
import com.lostworld.entity.LeviathanDeck;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The back of a Leviathan is ground to walk on. Only the game of the player who walks there needs to know. */
@Mixin(Entity.class)
abstract class EntityCollideMixin {
	@WrapOperation(method = "collide", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getEntityCollisions(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
	private List<VoxelShape> lostworld$deck(Level level, Entity self, AABB area, Operation<List<VoxelShape>> original) {
		List<VoxelShape> found = original.call(level, self, area);
		if (!level.isClientSide || Leviathan.SEEN.isEmpty() || !(self instanceof Player)) {
			return found;
		}
		List<VoxelShape> all = new ArrayList<>(found);
		LeviathanDeck.collect(level, self, area, all);
		return all;
	}
}
