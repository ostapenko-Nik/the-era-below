package com.lostworld.mixin;

import java.util.concurrent.CompletableFuture;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.lostworld.world.CavernBuilder;
import com.lostworld.world.CavernHost;
import com.lostworld.world.CavernLocator;

import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.status.ChunkStatusTasks;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;

/** Second chance for the cavern in case a cave mod has cut {@code applyCarvers} short. */
@Mixin(ChunkStatusTasks.class)
abstract class ChunkStatusTasksMixin {
	@WrapOperation(method = "generateCarvers", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/level/chunk/ChunkGenerator;applyCarvers(Lnet/minecraft/server/level/WorldGenRegion;JLnet/minecraft/world/level/levelgen/RandomState;Lnet/minecraft/world/level/biome/BiomeManager;Lnet/minecraft/world/level/StructureManager;Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/world/level/levelgen/GenerationStep$Carving;)V"), require = 0)
	private static void lostworld$carve(ChunkGenerator generator, WorldGenRegion region, long seed, RandomState randomState, BiomeManager biomes, StructureManager structures,
		ChunkAccess chunk, GenerationStep.Carving step, Operation<Void> original) {
		original.call(generator, region, seed, randomState, biomes, structures, chunk, step);
		CavernBuilder.build(generator, chunk, region);
	}

	/** Biome mods wrap or replace the biome source in many ways. In the cavern its own biomes have the last word. */
	@WrapOperation(method = "generateBiomes", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/level/chunk/ChunkGenerator;createBiomes(Lnet/minecraft/world/level/levelgen/RandomState;Lnet/minecraft/world/level/levelgen/blending/Blender;Lnet/minecraft/world/level/StructureManager;Lnet/minecraft/world/level/chunk/ChunkAccess;)Ljava/util/concurrent/CompletableFuture;"), require = 0)
	private static CompletableFuture<ChunkAccess> lostworld$biomes(ChunkGenerator generator, RandomState randomState, Blender blender, StructureManager structures, ChunkAccess chunk,
		Operation<CompletableFuture<ChunkAccess>> original) {
		CavernLocator locator = ((CavernHost) generator.getBiomeSource()).lostworld$getLocator();
		CompletableFuture<ChunkAccess> done = original.call(generator, randomState, blender, structures, chunk);
		return locator == null ? done : done.thenApply(filled -> {
			locator.writeBiomes(filled);
			return filled;
		});
	}
}
