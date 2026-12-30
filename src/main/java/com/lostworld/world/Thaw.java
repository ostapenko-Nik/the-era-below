package com.lostworld.world;

import java.util.ArrayList;
import java.util.List;

import com.lostworld.Glacier;
import com.lostworld.LostWorld;
import com.lostworld.world.Cavern.Column;
import com.lostworld.world.Cavern.Fluid;
import com.lostworld.world.Cavern.Point;
import com.lostworld.world.Cavern.Zone;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * The thawed vale: a funnel melted through the glacier from the cavern up to the sky. Green terraces run around it, meltwater falls from
 * the lowest of them into a lake on the floor of the cavern. Only ice, snow and wild ground give way; whatever players have built stays.
 */
final class Thaw {
	private static final int RADIUS = 60;
	/** Open from top to bottom. */
	private static final double EYE = 28;
	private static final double LAKE = 20;
	private static final double STEP = 5.5;
	private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
	/** All columns, from the middle outwards. */
	private static final List<int[]> ORDER = new ArrayList<>();
	static final int COLUMNS;
	/** Ceiling and roof of the vale that is melting right now. */
	private static int[] heights;
	private static BlockPos heightsOf;

	static {
		for (int x = -RADIUS; x <= RADIUS; x++) {
			for (int z = -RADIUS; z <= RADIUS; z++) {
				if (x * x + z * z <= RADIUS * RADIUS) {
					ORDER.add(new int[] {x, z});
				}
			}
		}
		ORDER.sort(java.util.Comparator.comparingInt(p -> p[0] * p[0] + p[1] * p[1]));
		COLUMNS = ORDER.size();
	}

	private Thaw() {
	}

	static void forget() {
		heights = null;
		heightsOf = null;
	}

	/** Dry, level jungle with nothing famous near it. */
	static BlockPos choose(ServerLevel level, Cavern cavern) {
		BlockPos best = null;
		double bestScore = -1e9;
		for (int i = 0; i < 700; i++) {
			double r = 60 + 17 * Math.sqrt(i);
			int x = at(cavern.centerX + Math.cos(i * 2.399963) * r);
			int z = at(cavern.centerZ + Math.sin(i * 2.399963) * r);
			Column c = cavern.column(x, z);
			if (!c.open() || c.zone != Zone.JUNGLE || c.fluid != Fluid.NONE || c.d > 0.72 || cavern.peak(x, z) > 0) {
				continue;
			}
			double score = 0;
			for (Landmark mark : Landmark.values()) {
				Point p = mark.in(cavern);
				if (p != null) {
					score -= Math.max(0, 125 - Noise.hypot(x - p.x(), z - p.z()));
				}
			}
			int low = c.floor;
			int high = c.floor;
			for (int k = 0; k < 24; k++) {
				double far = k < 12 ? 12 : 22;
				Column by = cavern.column(at(x + Math.cos(k * 0.5236) * far), at(z + Math.sin(k * 0.5236) * far));
				score -= by.open() && by.fluid == Fluid.NONE ? 0 : 12;
				low = Math.min(low, by.floor);
				high = Math.max(high, by.floor);
				// No mountain may lean over the edge.
				double wide = k % 2 == 0 ? EYE + 6 : RADIUS;
				score -= cavern.peak(at(x + Math.cos(k * 0.2618) * wide), at(z + Math.sin(k * 0.2618) * wide)) > 0 ? 9 : 0;
			}
			score -= (high - low) * 6;
			if (score > bestScore) {
				bestScore = score;
				best = new BlockPos(x, Math.max(Cavern.BOTTOM + 3, low - 1), z);
			}
		}
		return best == null ? new BlockPos(cavern.centerX, cavern.column(cavern.centerX, cavern.centerZ).floor, cavern.centerZ) : best;
	}

	private static int at(double v) {
		return (int) Math.floor(v);
	}

	private static boolean frozen(BlockState state) {
		return state.is(LostWorld.ANCIENT_ICE) || state.is(LostWorld.SUNLIT_ICE) || state.is(LostWorld.SUNBEAM_ICE) || state.is(LostWorld.CLEAR_ICE) || state.is(BlockTags.ICE) || state.is(Blocks.SNOW) || state.is(Blocks.SNOW_BLOCK)
			|| state.is(Blocks.POWDER_SNOW) || state.is(Blocks.LIGHT_BLUE_CONCRETE_POWDER) || state.is(Blocks.CALCITE) || state.is(Blocks.LIGHT);
	}

	/** What the water carries off on the floor of the cavern. */
	private static boolean soft(BlockState state) {
		return Season.natural(state) || state.is(LostWorld.FOLIAGE) || state.is(BlockTags.REPLACEABLE) || state.is(BlockTags.FLOWERS) || state.is(LostWorld.GIANT_FERN) || state.getBlock() instanceof com.lostworld.block.LostPlantBlock
			|| state.is(LostWorld.FERN_TRUNK) || state.is(LostWorld.ANCIENT_LOG) || state.is(LostWorld.ANCIENT_WOOD) || frozen(state) || state.is(Blocks.AZALEA) || state.is(Blocks.FLOWERING_AZALEA) || state.is(Blocks.MOSS_CARPET)
			|| state.is(Blocks.BIG_DRIPLEAF) || state.is(Blocks.BIG_DRIPLEAF_STEM) || state.is(Blocks.VINE) || state.is(BlockTags.LOGS);
	}

	private static int[] heights(Cavern cavern, BlockPos vale) {
		if (heights == null || !vale.equals(heightsOf)) {
			int ceil = 0;
			for (int k = 0; k < 48; k++) {
				double far = EYE + 4 + 4 * (k % 3);
				Column c = cavern.column(at(vale.getX() + Math.cos(k * 0.131) * far), at(vale.getZ() + Math.sin(k * 0.131) * far));
				ceil = Math.max(ceil, c.open() ? c.ceil : 0);
			}
			heights = new int[] {ceil + 4, Math.max(ceil + 12, cavern.column(vale.getX(), vale.getZ()).roof)};
			heightsOf = vale;
		}
		return heights;
	}

	/** Some more columns; returns how many are done. */
	static int melt(ServerLevel level, Cavern cavern, BlockPos vale, int from) {
		int[] h = heights(cavern, vale);
		int to = Math.min(COLUMNS, from + (from < 1500 ? 18 : 26));
		for (int i = from; i < to; i++) {
			column(level, cavern, vale, h[0], h[1], ORDER.get(i)[0], ORDER.get(i)[1]);
		}
		if (from % 200 < 26) {
			level.playSound(null, vale.above(30), SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 6, 0.4F);
			level.sendParticles(ParticleTypes.CLOUD, vale.getX(), vale.getY() + 40, vale.getZ(), 80, 14, 20, 14, 0.05);
		}
		if (to == COLUMNS) {
			prune(level, vale, h[0]);
			falls(level, vale, h[0]);
			settle(level, vale);
		}
		return to;
	}

	private static double wobble(BlockPos vale, int x, int z) {
		return Noise.hypot(x, z) + 3.2 * Noise.at(77, (vale.getX() + x) * 0.07, (vale.getZ() + z) * 0.07);
	}

	private static void column(ServerLevel level, Cavern cavern, BlockPos vale, int base, int roof, int dx, int dz) {
		int x = vale.getX() + dx;
		int z = vale.getZ() + dz;
		level.getChunk(x >> 4, z >> 4);
		Column c = cavern.column(x, z);
		double r = wobble(vale, dx, dz);
		int top = Math.max(c.roof, cavern.naturalHeight(x, z)) + 14;
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		if (r < EYE) {
			// The eye: nothing but air down to the lake.
			for (int y = top; y > c.floor + 26; y--) {
				BlockState there = level.getBlockState(pos.set(x, y, z));
				if (frozen(there) || tree(there) || y > base - 6 && rock(there, y == c.roof)) {
					level.setBlock(pos, Blocks.AIR.defaultBlockState(), QUIET);
				}
			}
			if (r < LAKE + 7) {
				lake(level, vale, c, x, z, r);
			}
			return;
		}
		int terraces = Math.max(1, (int) ((RADIUS - EYE) / STEP));
		int step = (int) ((r - EYE) / STEP);
		int ground = base + (int) Math.round((roof - base) * (double) step / terraces);
		if (r > RADIUS || c.roof <= ground + 1 || c.d >= 1) {
			return;
		}
		for (int y = top; y > ground; y--) {
			BlockState there = level.getBlockState(pos.set(x, y, z));
			if (frozen(there) || rock(there, y == c.roof)) {
				level.setBlock(pos, Blocks.AIR.defaultBlockState(), QUIET);
			}
		}
		if (!frozen(level.getBlockState(pos.set(x, ground, z))) && !level.isEmptyBlock(pos)) {
			return;
		}
		for (int y = ground; y > ground - 4; y--) {
			BlockState there = level.getBlockState(pos.set(x, y, z));
			if (there.isAir() || frozen(there)) {
				level.setBlock(pos, (y == ground ? Noise.at(78, x * 0.12, z * 0.12) > 0.15 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK : y == ground - 3 ? Blocks.STONE : Blocks.DIRT).defaultBlockState(), QUIET);
			}
		}
		plant(level, new BlockPos(x, ground + 1, z));
	}

	private static void plant(ServerLevel level, BlockPos pos) {
		if (!level.isEmptyBlock(pos)) {
			return;
		}
		double roll = level.random.nextDouble();
		if (roll < 0.03 && level.isEmptyBlock(pos.above())) {
			DoublePlantBlock.placeAt(level, LostWorld.GIANT_FERN.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.LOWER), pos, QUIET);
			return;
		}
		Block kind = roll < 0.24 ? Blocks.SHORT_GRASS : roll < 0.3 ? Blocks.FERN : roll < 0.33 ? Blocks.BLUE_ORCHID : roll < 0.36 ? Blocks.OXEYE_DAISY : roll < 0.38 ? Blocks.ALLIUM : roll < 0.4 ? LostWorld.DAWN_BLOOM : roll < 0.43 ? LostWorld.HORSETAIL
			: roll < 0.445 ? Blocks.FLOWERING_AZALEA : null;
		if (kind != null && kind.defaultBlockState().canSurvive(level, pos)) {
			level.setBlock(pos, kind.defaultBlockState(), QUIET);
		}
	}

	private static void lake(ServerLevel level, BlockPos vale, Column c, int x, int z, double r) {
		if (!c.open() || c.fluid != Fluid.NONE) {
			return;
		}
		int shore = vale.getY();
		// Its banks rise gently from the water.
		int ground = r < LAKE + 1 ? shore - (r < 9 ? 3 : r < 16 ? 2 : 1) : shore + (int) Math.max(0, r - LAKE - 1) / 2;
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int y = c.floor + 26; y > ground; y--) {
			BlockState there = level.getBlockState(pos.set(x, y, z));
			if (!there.isAir() && soft(there)) {
				level.setBlock(pos, y <= shore && r < LAKE + 1 ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(), QUIET);
			} else if (there.isAir() && y <= shore && r < LAKE + 1) {
				level.setBlock(pos, Blocks.WATER.defaultBlockState(), QUIET);
			}
		}
		if (Season.natural(level.getBlockState(pos.set(x, ground, z))) || level.isEmptyBlock(pos) || soft(level.getBlockState(pos))) {
			level.setBlock(pos, (r < LAKE + 1 ? r < 12 ? Blocks.GRAVEL : Blocks.CLAY : Blocks.GRASS_BLOCK).defaultBlockState(), QUIET);
		}
		if (r >= LAKE + 1) {
			plant(level, pos.set(x, ground + 1, z).immutable());
		} else if (r > 6 && level.random.nextInt(24) == 0 && level.isEmptyBlock(pos.set(x, shore + 1, z))) {
			level.setBlock(pos, Blocks.LILY_PAD.defaultBlockState(), QUIET);
		}
	}

	/** Rock that stood in the ice goes with it, and so do the stones strewn over its surface. */
	private static boolean rock(BlockState state, boolean surface) {
		return Season.natural(state) || surface && state.is(Blocks.COBBLESTONE);
	}

	private static boolean tree(BlockState state) {
		return state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS) || state.is(LostWorld.ANCIENT_LOG) || state.is(LostWorld.ANCIENT_WOOD) || state.is(LostWorld.FERN_TRUNK) || state.is(Blocks.VINE);
	}

	/** Crowns whose trunk stood in the water have nothing to hang on any more. */
	private static void prune(ServerLevel level, BlockPos vale, int top) {
		it.unimi.dsi.fastutil.longs.LongOpenHashSet seen = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
		int reach = (int) EYE + 9;
		for (BlockPos start : BlockPos.betweenClosed(vale.offset(-reach, 2, -reach), new BlockPos(vale.getX() + reach, top, vale.getZ() + reach))) {
			if (seen.contains(start.asLong()) || !tree(level.getBlockState(start))) {
				continue;
			}
			it.unimi.dsi.fastutil.longs.LongArrayList part = new it.unimi.dsi.fastutil.longs.LongArrayList();
			part.add(start.asLong());
			seen.add(start.asLong());
			boolean held = false;
			for (int i = 0; i < part.size(); i++) {
				BlockPos at = BlockPos.of(part.getLong(i));
				boolean log = !level.getBlockState(at).is(BlockTags.LEAVES) && !level.getBlockState(at).is(Blocks.VINE);
				// Too large to be one crown: leave the forest alone.
				held |= part.size() > 24000;
				for (BlockPos by : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
					BlockState there = level.getBlockState(by);
					if (tree(there)) {
						if (part.size() <= 24000 && seen.add(by.asLong())) {
							part.add(by.asLong());
						}
					} else if (log && by.getY() < at.getY() && there.isSolidRender(level, by)) {
						held = true;
					}
				}
			}
			if (!held) {
				part.forEach((long one) -> level.setBlock(BlockPos.of(one), Blocks.AIR.defaultBlockState(), QUIET));
			}
		}
	}

	/** Three streams from the lowest terrace down into the lake. */
	private static void falls(ServerLevel level, BlockPos vale, int base) {
		for (int k = 0; k < 3; k++) {
			double a = 0.7 + k * 2.1;
			// Outwards until there is ground, then one step back over the edge.
			for (double r = EYE - 5; r < EYE + 8; r += 0.5) {
				BlockPos pos = new BlockPos(at(vale.getX() + Math.cos(a) * r), base, at(vale.getZ() + Math.sin(a) * r));
				if (!level.isEmptyBlock(pos)) {
					BlockPos lip = new BlockPos(at(vale.getX() + Math.cos(a) * (r + 1)), base, at(vale.getZ() + Math.sin(a) * (r + 1)));
					level.setBlock(lip, Blocks.WATER.defaultBlockState(), QUIET);
					level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
					level.scheduleTick(pos, net.minecraft.world.level.material.Fluids.WATER, 5);
					break;
				}
			}
		}
	}

	/** The vale is a land of its own from now on. */
	private static void settle(ServerLevel level, BlockPos vale) {
		Holder<Biome> thawed = level.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(Glacier.THAW);
		List<ChunkAccess> changed = new ArrayList<>();
		for (int cx = vale.getX() - RADIUS >> 4; cx <= vale.getX() + RADIUS >> 4; cx++) {
			for (int cz = vale.getZ() - RADIUS >> 4; cz <= vale.getZ() + RADIUS >> 4; cz++) {
				LevelChunk chunk = level.getChunk(cx, cz);
				chunk.fillBiomesFromNoise((qx, qy, qz, sampler) -> Noise.hypot(QuartPos.toBlock(qx) + 2 - vale.getX(), QuartPos.toBlock(qz) + 2 - vale.getZ()) < RADIUS - 2 ? thawed : chunk.getNoiseBiome(qx, qy, qz),
					level.getChunkSource().randomState().sampler());
				chunk.setUnsaved(true);
				changed.add(chunk);
			}
		}
		level.getChunkSource().chunkMap.resendBiomesForChunks(changed);
	}
}
