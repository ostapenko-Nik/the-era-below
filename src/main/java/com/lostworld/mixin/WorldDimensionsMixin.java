package com.lostworld.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.lostworld.LostWorld;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.WorldDimensions;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The game warns of experimental settings at every start of a world with a dimension it does not know. It may know this one. */
@Mixin(WorldDimensions.class)
abstract class WorldDimensionsMixin {
	@Inject(method = "isVanillaLike", at = @At("HEAD"), cancellable = true, require = 0)
	private static void lostworld$knowTheSea(ResourceKey<LevelStem> key, LevelStem stem, CallbackInfoReturnable<Boolean> info) {
		if (key.location().getNamespace().equals(LostWorld.ID)) {
			info.setReturnValue(true);
		}
	}

	/** More dimensions than the three it was made for alone are enough to alarm it. */
	@ModifyExpressionValue(method = "bake", at = @At(value = "INVOKE", target = "Ljava/util/List;size()I"), require = 0)
	private int lostworld$countWithoutTheSea(int size, Registry<LevelStem> known) {
		return known.registryKeySet().stream().anyMatch(key -> key.location().getNamespace().equals(LostWorld.ID)) ? size - 1 : size;
	}
}
