package com.lostworld.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.lostworld.world.CavernHost;
import com.lostworld.world.CavernLocator;

import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;

/** Biomes of places whose chunk does not exist yet. */
@Mixin(value = ServerLevel.class, priority = 100)
abstract class ServerLevelMixin {
	@Inject(method = "getUncachedNoiseBiome", at = @At("HEAD"), cancellable = true, require = 0)
	private void lostworld$biome(int x, int y, int z, CallbackInfoReturnable<Holder<Biome>> info) {
		CavernLocator locator = ((CavernHost) ((ServerLevel) (Object) this).getChunkSource().getGenerator().getBiomeSource()).lostworld$getLocator();
		Holder<Biome> biome = locator == null ? null : locator.biomeAt(QuartPos.toBlock(x) + 2, QuartPos.toBlock(y) + 2, QuartPos.toBlock(z) + 2);
		if (biome != null) {
			info.setReturnValue(biome);
		}
	}
}
