package com.lostworld.world;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import com.lostworld.Glacier;
import com.lostworld.LostWorld;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.FixedBiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/** Ice without end, and in the middle of every cell of it a temple: one for each cavern above. */
public final class HeartGenerator extends ChunkGenerator {
	public static final MapCodec<HeartGenerator> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(RegistryOps.retrieveElement(Glacier.HEART)).apply(instance, HeartGenerator::new));
	/** Caverns lie much further apart than this. */
	static final int CELL = 512;
	static final int HEIGHT = 128;
	private volatile long seed;

	private HeartGenerator(Holder<Biome> biome) {
		super(new FixedBiomeSource(biome));
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	/** Where the visitor of a temple arrives, for any place in its cell. */
	static BlockPos middle(double x, double z) {
		return new BlockPos(Math.floorDiv((int) Math.floor(x), CELL) * CELL + CELL / 2, HeartTemple.PAVEMENT, Math.floorDiv((int) Math.floor(z), CELL) * CELL + CELL / 2);
	}

	@Override
	public ChunkGeneratorStructureState createState(HolderLookup<StructureSet> sets, RandomState randomState, long seed) {
		this.seed = seed;
		return super.createState(sets, randomState, seed);
	}

	@Override
	public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState randomState, StructureManager structures, ChunkAccess chunk) {
		return CompletableFuture.supplyAsync(() -> {
			BlockState ice = Blocks.PACKED_ICE.defaultBlockState();
			BlockState old = LostWorld.ANCIENT_ICE.defaultBlockState();
			int minX = chunk.getPos().getMinBlockX();
			int minZ = chunk.getPos().getMinBlockZ();
			for (int i = 0; i < chunk.getSectionsCount(); i++) {
				LevelChunkSection section = chunk.getSection(i);
				int bottom = i * 16;
				for (int x = 0; x < 16; x++) {
					for (int z = 0; z < 16; z++) {
						for (int y = 0; y < 16; y++) {
							int h = bottom + y;
							section.setBlockState(x, y, z, h == 0 || h == HEIGHT - 1 ? Blocks.BEDROCK.defaultBlockState() : Noise.at(seed + 9, (minX + x) * 0.06, h * 0.09, (minZ + z) * 0.06) > 0.3 ? old : ice, false);
						}
					}
				}
			}
			Heightmap.primeHeightmaps(chunk, java.util.EnumSet.of(Heightmap.Types.WORLD_SURFACE_WG, Heightmap.Types.OCEAN_FLOOR_WG));
			return chunk;
		}, net.minecraft.Util.backgroundExecutor());
	}

	@Override
	public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structures) {
		BlockPos middle = middle(chunk.getPos().getMiddleBlockX(), chunk.getPos().getMiddleBlockZ());
		new HeartTemple(level, chunk, seed, middle.getX(), middle.getZ()).build();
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
	public void spawnOriginalMobs(WorldGenRegion region) {
	}

	@Override
	public int getGenDepth() {
		return HEIGHT;
	}

	@Override
	public int getSeaLevel() {
		return -1;
	}

	@Override
	public int getMinY() {
		return 0;
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState randomState) {
		return HEIGHT;
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState randomState) {
		BlockState[] states = new BlockState[HEIGHT];
		java.util.Arrays.fill(states, Blocks.PACKED_ICE.defaultBlockState());
		return new NoiseColumn(0, states);
	}

	@Override
	public void addDebugScreenInfo(List<String> lines, RandomState randomState, BlockPos pos) {
	}
}
