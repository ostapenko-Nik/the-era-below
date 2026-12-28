package com.lostworld.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.lostworld.world.CavernBuilder;

import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;

@Mixin(NoiseBasedChunkGenerator.class)
abstract class NoiseBasedChunkGeneratorMixin {
	@Inject(method = "applyCarvers", at = @At("TAIL"))
	private void lostworld$carve(WorldGenRegion region, long seed, RandomState randomState, BiomeManager biomes, StructureManager structures,
		ChunkAccess chunk, GenerationStep.Carving step, CallbackInfo info) {
		if (step == GenerationStep.Carving.AIR) {
			CavernBuilder.build((NoiseBasedChunkGenerator) (Object) this, chunk, region);
		}
	}
}
