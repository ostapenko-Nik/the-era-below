package com.lostworld.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.lostworld.LostWorld;
import com.lostworld.world.CavernHost;
import com.lostworld.world.CavernLocator;
import com.lostworld.world.RareCaves;

import net.minecraft.core.HolderLookup;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.StructureSet;

/**
 * Runs once per level, before its first chunk, and sees dimension, generator, noise and seed together.
 * The overworld is told by its name and not by its noise settings, which terrain mods like to replace.
 */
@Mixin(ChunkMap.class)
abstract class ChunkMapMixin {
	@WrapOperation(method = "<init>", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/level/chunk/ChunkGenerator;createState(Lnet/minecraft/core/HolderLookup;Lnet/minecraft/world/level/levelgen/RandomState;J)Lnet/minecraft/world/level/chunk/ChunkGeneratorStructureState;"))
	private ChunkGeneratorStructureState lostworld$attach(ChunkGenerator generator, HolderLookup<StructureSet> sets, RandomState randomState, long seed,
		Operation<ChunkGeneratorStructureState> original, @Local(argsOnly = true) ServerLevel level) {
		if (level.dimension() == Level.OVERWORLD && generator instanceof NoiseBasedChunkGenerator noise && LostWorld.biomeHolders != null) {
			// The cavern needs the depth of the usual overworld and room for its roof.
			boolean fits = Math.max(noise.getMinY(), level.getMinBuildHeight()) <= -64 && level.getMaxBuildHeight() >= 256;
			CavernLocator locator = fits ? new CavernLocator(noise, randomState, seed, LostWorld.biomeHolders) : null;
			((CavernHost) noise.getBiomeSource()).lostworld$setLocator(locator);
			RareCaves.watch(locator, seed);
			if (!fits) {
				LostWorld.LOGGER.warn("The overworld is too shallow for The Era Below, no caverns will generate");
			}
		}
		return original.call(generator, sets, randomState, seed);
	}
}
