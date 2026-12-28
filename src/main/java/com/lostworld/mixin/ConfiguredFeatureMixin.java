package com.lostworld.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.lostworld.world.CavernGuard;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;

/** Unwelcome decorations do not even start in the cavern, so nothing is left half built. */
@Mixin(ConfiguredFeature.class)
abstract class ConfiguredFeatureMixin {
	@Inject(method = "place", at = @At("HEAD"), cancellable = true, require = 0)
	private void lostworld$keepOut(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos pos, CallbackInfoReturnable<Boolean> info) {
		if (level instanceof CavernGuard.Region region && region.lostworld$guard() != null && region.lostworld$guard().covers(pos)) {
			info.setReturnValue(false);
		}
	}
}
