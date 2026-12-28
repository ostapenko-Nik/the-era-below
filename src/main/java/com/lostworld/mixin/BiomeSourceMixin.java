package com.lostworld.mixin;

import java.util.Set;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.google.common.collect.ImmutableSet;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.lostworld.world.CavernHost;
import com.lostworld.world.CavernLocator;

import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;

/** Every kind of biome source can host caverns, those of other mods included. /locate and the feature sorter only consider biomes listed here. */
@Mixin(BiomeSource.class)
abstract class BiomeSourceMixin implements CavernHost {
	@Unique
	private volatile CavernLocator lostworld$locator;
	@Unique
	private volatile Set<Holder<Biome>> lostworld$withCavern;

	@Override
	public void lostworld$setLocator(CavernLocator locator) {
		lostworld$withCavern = null;
		lostworld$locator = locator;
	}

	@Override
	public CavernLocator lostworld$getLocator() {
		return lostworld$locator;
	}

	@Inject(method = "possibleBiomes", at = @At("RETURN"), cancellable = true)
	private void lostworld$add(CallbackInfoReturnable<Set<Holder<Biome>>> info) {
		CavernLocator locator = lostworld$locator;
		if (locator != null) {
			Set<Holder<Biome>> all = lostworld$withCavern;
			if (all == null) {
				all = ImmutableSet.<Holder<Biome>>builder().addAll(info.getReturnValue()).addAll(locator.biomes.values()).build();
				lostworld$withCavern = all;
			}
			info.setReturnValue(all);
		}
	}

	/** Searches such as /locate, also in biome sources that other mods bring along. */
	@WrapOperation(method = {"getBiomesWithin", "findClosestBiome3d"},
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/biome/BiomeSource;getNoiseBiome(IIILnet/minecraft/world/level/biome/Climate$Sampler;)Lnet/minecraft/core/Holder;"), require = 0)
	private Holder<Biome> lostworld$search(BiomeSource source, int x, int y, int z, Climate.Sampler sampler, Operation<Holder<Biome>> original) {
		CavernLocator locator = lostworld$locator;
		Holder<Biome> biome = locator == null ? null : locator.biomeAt(QuartPos.toBlock(x) + 2, QuartPos.toBlock(y) + 2, QuartPos.toBlock(z) + 2);
		return biome != null ? biome : original.call(source, x, y, z, sampler);
	}

	/** Used once per stronghold while a world is being created, all over the map. */
	@WrapOperation(method = "findBiomeHorizontal(IIIIILjava/util/function/Predicate;Lnet/minecraft/util/RandomSource;ZLnet/minecraft/world/level/biome/Climate$Sampler;)Lcom/mojang/datafixers/util/Pair;",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/biome/BiomeSource;getNoiseBiome(IIILnet/minecraft/world/level/biome/Climate$Sampler;)Lnet/minecraft/core/Holder;"), require = 0)
	private Holder<Biome> lostworld$strongholds(BiomeSource source, int x, int y, int z, Climate.Sampler sampler, Operation<Holder<Biome>> original) {
		CavernLocator locator = lostworld$locator;
		Holder<Biome> biome = locator == null ? null : locator.roughBiome(QuartPos.toBlock(x) + 2, QuartPos.toBlock(z) + 2);
		return biome != null ? biome : original.call(source, x, y, z, sampler);
	}
}
