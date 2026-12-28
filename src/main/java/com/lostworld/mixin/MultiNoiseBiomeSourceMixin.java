package com.lostworld.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.lostworld.world.CavernHost;
import com.lostworld.world.CavernLocator;

import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;

/** Answers questions about single places, as structures and /locate ask them. The low priority makes it the first to be asked, before the mixins of biome mods. */
@Mixin(value = MultiNoiseBiomeSource.class, priority = -100000)
abstract class MultiNoiseBiomeSourceMixin {
	@Inject(method = "getNoiseBiome(IIILnet/minecraft/world/level/biome/Climate$Sampler;)Lnet/minecraft/core/Holder;", at = @At("HEAD"), cancellable = true)
	private void lostworld$biome(int x, int y, int z, Climate.Sampler sampler, CallbackInfoReturnable<Holder<Biome>> info) {
		CavernLocator locator = ((CavernHost) this).lostworld$getLocator();
		Holder<Biome> biome = locator == null ? null : locator.biomeAt(QuartPos.toBlock(x) + 2, QuartPos.toBlock(y) + 2, QuartPos.toBlock(z) + 2);
		if (biome != null) {
			info.setReturnValue(biome);
		}
	}
}
