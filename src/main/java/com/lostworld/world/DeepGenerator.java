package com.lostworld.world;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

import com.lostworld.Deep;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.QuartPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/** Fills the waters below the Abyss from a {@link DeepShape}. Neither structures nor features of other mods get in. */
public final class DeepGenerator extends ChunkGenerator {
	public static final MapCodec<DeepGenerator> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
		RegistryOps.retrieveElement(Deep.PLAIN), RegistryOps.retrieveElement(Deep.SMOKERS), RegistryOps.retrieveElement(Deep.GRAVES), RegistryOps.retrieveElement(Deep.HOLLOW), RegistryOps.retrieveElement(Deep.VAULT)).apply(instance, DeepGenerator::new));

	private final Biomes places;

	private DeepGenerator(Holder<Biome> plain, Holder<Biome> smokers, Holder<Biome> graves, Holder<Biome> hollow, Holder<Biome> vault) {
		this(new Biomes(plain, smokers, graves, hollow, vault));
	}

	private DeepGenerator(Biomes places) {
		super(places);
		this.places = places;
	}

	/** Which land lies where. Knows the shape once the level is up. */
	public static final class Biomes extends BiomeSource {
		public static final MapCodec<Biomes> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
			RegistryOps.retrieveElement(Deep.PLAIN), RegistryOps.retrieveElement(Deep.SMOKERS), RegistryOps.retrieveElement(Deep.GRAVES), RegistryOps.retrieveElement(Deep.HOLLOW), RegistryOps.retrieveElement(Deep.VAULT)).apply(instance, Biomes::new));
		private final List<Holder<Biome>> all;
		private volatile DeepShape shape = new DeepShape(0);

		private Biomes(Holder<Biome> plain, Holder<Biome> smokers, Holder<Biome> graves, Holder<Biome> hollow, Holder<Biome> vault) {
			all = List.of(plain, smokers, graves, hollow, vault);
		}

		@Override
		protected MapCodec<? extends BiomeSource> codec() {
			return CODEC;
		}

		@Override
		protected Stream<Holder<Biome>> collectPossibleBiomes() {
			return all.stream();
		}

		@Override
		public Holder<Biome> getNoiseBiome(int x, int y, int z, Climate.Sampler sampler) {
			return all.get(shape.column(QuartPos.toBlock(x) + 2, QuartPos.toBlock(z) + 2).land.ordinal());
		}
	}

	public DeepShape shape() {
		return places.shape;
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	/** The first moment the generator learns the seed of its world. */
	@Override
	public ChunkGeneratorStructureState createState(HolderLookup<StructureSet> sets, RandomState randomState, long seed) {
		places.shape = new DeepShape(seed);
		return super.createState(sets, randomState, seed);
	}

	@Override
	public CompletableFuture<ChunkAccess> createBiomes(RandomState randomState, Blender blender, StructureManager structures, ChunkAccess chunk) {
		return CompletableFuture.supplyAsync(() -> {
			// One column decides for the whole height.
			int minX = chunk.getPos().getMinBlockX();
			int minZ = chunk.getPos().getMinBlockZ();
			@SuppressWarnings("unchecked")
			Holder<Biome>[] here = new Holder[16];
			for (int i = 0; i < 16; i++) {
				here[i] = places.all.get(shape().column(minX + (i >> 2) * 4 + 2, minZ + (i & 3) * 4 + 2).land.ordinal());
			}
			chunk.fillBiomesFromNoise((x, y, z, sampler) -> here[(x & 3) << 2 | z & 3], randomState.sampler());
			return chunk;
		}, net.minecraft.Util.backgroundExecutor());
	}

	@Override
	public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState randomState, StructureManager structures, ChunkAccess chunk) {
		return CompletableFuture.supplyAsync(() -> {
			new DeepBuilder(shape(), chunk).terrain();
			return chunk;
		}, net.minecraft.Util.backgroundExecutor());
	}

	@Override
	public void buildSurface(WorldGenRegion region, StructureManager structures, RandomState randomState, ChunkAccess chunk) {
	}

	@Override
	public void applyCarvers(WorldGenRegion region, long seed, RandomState randomState, BiomeManager biomes, StructureManager structures, ChunkAccess chunk, GenerationStep.Carving step) {
	}

	@Override
	public void createStructures(RegistryAccess access, ChunkGeneratorStructureState state, StructureManager structures, ChunkAccess chunk, StructureTemplateManager templates) {
	}

	@Override
	public void createReferences(WorldGenLevel level, StructureManager structures, ChunkAccess chunk) {
	}

	@Override
	public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structures) {
		new DeepBuilder(shape(), chunk).furnish();
	}

	@Override
	public void spawnOriginalMobs(WorldGenRegion region) {
	}

	@Override
	public int getGenDepth() {
		return 256;
	}

	@Override
	public int getSeaLevel() {
		return DeepShape.LEVEL + 1;
	}

	@Override
	public int getMinY() {
		return DeepShape.BOTTOM;
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState randomState) {
		DeepShape.Column c = shape().column(x, z);
		return Math.max(c.floor, type == Heightmap.Types.OCEAN_FLOOR || type == Heightmap.Types.OCEAN_FLOOR_WG ? c.floor : DeepShape.LEVEL) + 1;
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState randomState) {
		DeepShape.Column c = shape().column(x, z);
		BlockState[] states = new BlockState[256];
		for (int i = 0; i < states.length; i++) {
			int y = DeepShape.BOTTOM + i;
			states[i] = (y <= c.floor || y >= c.ceil && y <= DeepShape.TOP ? Blocks.DEEPSLATE : y <= DeepShape.LEVEL ? Blocks.WATER : Blocks.AIR).defaultBlockState();
		}
		return new NoiseColumn(DeepShape.BOTTOM, states);
	}

	@Override
	public void addDebugScreenInfo(List<String> lines, RandomState randomState, BlockPos pos) {
	}
}
