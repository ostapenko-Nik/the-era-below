package com.lostworld.client.platform.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.lostworld.client.platform.ClientPlatform;
import com.mojang.serialization.Lifecycle;

import net.minecraft.core.RegistryAccess;
import net.minecraft.world.level.storage.LevelStorageSource;

/** Forge lets the game warn of experimental settings at every start of a world with biomes of a mod. It may know ours. */
@Mixin(LevelStorageSource.class)
abstract class WorldWarningMixin {
	@WrapOperation(method = "getLevelDataAndDimensions", at = @At(value = "INVOKE", target = "Lnet/minecraft/core/RegistryAccess$Frozen;allRegistriesLifecycle()Lcom/mojang/serialization/Lifecycle;"), require = 0)
	private static Lifecycle lostworld$knowOurs(RegistryAccess.Frozen known, Operation<Lifecycle> original) {
		return ClientPlatform.onlyOurs(known) ? Lifecycle.stable() : original.call(known);
	}
}
