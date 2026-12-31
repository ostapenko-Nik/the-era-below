package com.lostworld.client.platform.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.lostworld.client.platform.ClientPlatform;
import com.mojang.serialization.Lifecycle;

import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.core.RegistryAccess;

/** The same warning when a world is made. */
@Mixin(CreateWorldScreen.class)
abstract class NewWorldWarningMixin {
	@WrapOperation(method = "onCreate", at = @At(value = "INVOKE", target = "Lnet/minecraft/core/RegistryAccess$Frozen;allRegistriesLifecycle()Lcom/mojang/serialization/Lifecycle;"), require = 0)
	private Lifecycle lostworld$knowOurs(RegistryAccess.Frozen known, Operation<Lifecycle> original) {
		return ClientPlatform.onlyOurs(known) ? Lifecycle.stable() : original.call(known);
	}
}
