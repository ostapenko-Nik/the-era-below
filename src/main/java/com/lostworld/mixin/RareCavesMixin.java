package com.lostworld.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.lostworld.world.RareCaves;

/** Alex's Caves, if it is there: the one place where it decides on its cave biomes. */
@Pseudo
@Mixin(targets = "com.github.alexmodguy.alexscaves.server.level.biome.ACBiomeRarity", remap = false)
abstract class RareCavesMixin {
	@Inject(method = "getRareBiomeInfoForQuad", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
	private static void lostworld$makeRoom(long seed, int x, int z, CallbackInfoReturnable<Object> info) {
		Object found = info.getReturnValue();
		if (found != null && RareCaves.crowded(found, seed, x, z)) {
			info.setReturnValue(null);
		}
	}
}
