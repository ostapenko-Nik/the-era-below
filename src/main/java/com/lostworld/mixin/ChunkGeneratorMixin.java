package com.lostworld.mixin;

import java.util.function.Predicate;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.lostworld.world.Cavern;
import com.lostworld.world.CavernGuard;
import com.lostworld.world.CavernHost;
import com.lostworld.world.CavernLocator;
import com.lostworld.world.RareCaves;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

@Mixin(ChunkGenerator.class)
abstract class ChunkGeneratorMixin {
	@Shadow
	@Final
	protected BiomeSource biomeSource;

	/**
	 * Keeps mineshafts, dungeons and the like from hanging in the open air of the cavern, and villages from being buried by the glacier.
	 * What counts is the finished structure with all its pieces: those of other mods can be far bigger than any of vanilla.
	 */
	@WrapOperation(method = "tryGenerateStructure", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/level/levelgen/structure/Structure;generate(Lnet/minecraft/core/RegistryAccess;Lnet/minecraft/world/level/chunk/ChunkGenerator;Lnet/minecraft/world/level/biome/BiomeSource;Lnet/minecraft/world/level/levelgen/RandomState;Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplateManager;JLnet/minecraft/world/level/ChunkPos;ILnet/minecraft/world/level/LevelHeightAccessor;Ljava/util/function/Predicate;)Lnet/minecraft/world/level/levelgen/structure/StructureStart;"))
	private StructureStart lostworld$keepClear(Structure structure, RegistryAccess access, ChunkGenerator generator, BiomeSource biomes, RandomState randomState,
		StructureTemplateManager templates, long seed, ChunkPos chunk, int references, LevelHeightAccessor height, Predicate<Holder<Biome>> allowed, Operation<StructureStart> original) {
		CavernLocator locator = ((CavernHost) biomeSource).lostworld$getLocator();
		// The way to the End must stay, wherever it is.
		boolean clear = locator != null && structure.step() != GenerationStep.Decoration.STRONGHOLDS;
		// Those that hollow out a cave biome are looked at one by one: without them it would be left a solid lump.
		if (clear && locator.near(chunk.getMiddleBlockX(), chunk.getMiddleBlockZ(), 48) != null && !RareCaves.carves(structure)) {
			return StructureStart.INVALID_START;
		}
		StructureStart start = original.call(structure, access, generator, biomes, randomState, templates, seed, chunk, references, height, allowed);
		return clear && start.isValid() && locator.touches(start.getBoundingBox()) ? StructureStart.INVALID_START : start;
	}

	@WrapOperation(method = "applyBiomeDecoration", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/level/levelgen/placement/PlacedFeature;placeWithBiomeCheck(Lnet/minecraft/world/level/WorldGenLevel;Lnet/minecraft/world/level/chunk/ChunkGenerator;Lnet/minecraft/util/RandomSource;Lnet/minecraft/core/BlockPos;)Z"), require = 0)
	private boolean lostworld$guard(PlacedFeature feature, WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos pos, Operation<Boolean> original,
		@Share("guard") LocalRef<CavernGuard> guard, @Share("known") LocalBooleanRef known) {
		if (!known.get()) {
			known.set(true);
			CavernLocator locator = ((CavernHost) biomeSource).lostworld$getLocator();
			Cavern cavern = locator == null ? null : locator.near(pos.getX() + 8, pos.getZ() + 8, 40);
			guard.set(cavern == null ? null : new CavernGuard(cavern));
		}
		if (guard.get() == null || !(level instanceof CavernGuard.Region region) || CavernGuard.welcome(feature.feature().value().feature())) {
			return original.call(feature, level, generator, random, pos);
		}
		region.lostworld$guard(guard.get());
		try {
			return original.call(feature, level, generator, random, pos);
		} finally {
			region.lostworld$guard(null);
		}
	}
}
