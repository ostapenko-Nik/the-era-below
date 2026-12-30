package com.lostworld.world;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.lostworld.LostWorld;

import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Finds the one cavern belonging to each 3072x3072 cell of a level. */
public final class CavernLocator {
	public static final int CELL = 3072;
	private static final int MARGIN = 940;
	private static final int CANDIDATES = 24;
	/** Terrain mods may make the world higher. */
	private final LevelHeightAccessor range;
	private final NoiseBasedChunkGenerator generator;
	private final RandomState randomState;
	private final long seed;
	/** Where the cavern of a cell is. Cheap: when a world is created the game asks for biomes around 128 strongholds all over the map. */
	private final Map<Long, Place> places = new ConcurrentHashMap<>();
	/** The caverns that somebody has come near to. Laying one out takes a while. */
	private final Map<Long, Cavern> cells = new ConcurrentHashMap<>();
	private final ThreadLocal<Recent> recent = ThreadLocal.withInitial(Recent::new);
	/** Part of the lost world to its biome. */
	public final Map<ResourceKey<Biome>, Holder<Biome>> biomes;

	public CavernLocator(NoiseBasedChunkGenerator generator, RandomState randomState, long seed, Map<ResourceKey<Biome>, Holder<Biome>> biomes) {
		this.generator = generator;
		this.range = LevelHeightAccessor.create(generator.getMinY(), generator.getGenDepth());
		this.randomState = randomState;
		this.seed = seed ^ 0x1CEA6E3L;
		this.biomes = biomes;
	}

	/** The cavern whose cell contains this column. It may still be far away from the column. */
	public Cavern cellAt(int x, int z) {
		int cx = Math.floorDiv(x, CELL);
		int cz = Math.floorDiv(z, CELL);
		long key = (long) cx << 32 | cz & 0xFFFFFFFFL;
		Cavern known = cells.get(key);
		return known != null ? known : cells.computeIfAbsent(key, k -> create(placeOf(cx, cz)));
	}

	private Place placeOf(int cellX, int cellZ) {
		long key = (long) cellX << 32 | cellZ & 0xFFFFFFFFL;
		Place known = places.get(key);
		return known != null ? known : places.computeIfAbsent(key, k -> choose(cellX, cellZ));
	}

	/** Middle of the cavern in the cell of this number. Cheap: nothing is laid out for it. */
	public net.minecraft.core.BlockPos middleOf(int cellX, int cellZ) {
		Place place = placeOf(cellX, cellZ);
		return new net.minecraft.core.BlockPos(place.x, 0, place.z);
	}

	private record Place(long seed, int x, int z) {
	}

	/** The cavern close enough to matter for this column, or null. */
	public Cavern near(int x, int z, int extra) {
		int fx = Math.floorMod(x, CELL);
		int fz = Math.floorMod(z, CELL);
		int border = MARGIN - Cavern.MAX_REACH - extra;
		if (fx < border || fz < border || fx > CELL - border || fz > CELL - border) {
			return null;
		}
		Place place = placeOf(Math.floorDiv(x, CELL), Math.floorDiv(z, CELL));
		return Noise.hypot(x - place.x, z - place.z) < Cavern.MAX_REACH + extra ? cellAt(x, z) : null;
	}

	/** Whether any part of this box, however deep or high, lies in a cavern or on its glacier. */
	public boolean touches(BoundingBox box) {
		for (int x = box.minX(); ; x = Math.min(x + 24, box.maxX())) {
			for (int z = box.minZ(); ; z = Math.min(z + 24, box.maxZ())) {
				Cavern cavern = near(x, z, 0);
				if (cavern != null && cavern.wallDistance(x, z) < 1.05) {
					return true;
				}
				if (z >= box.maxZ()) {
					break;
				}
			}
			if (x >= box.maxX()) {
				return false;
			}
		}
	}

	/** Whether a cavern or its glacier begins within this many blocks of the column. */
	boolean within(int x, int z, int gap) {
		Cavern cavern = near(x, z, gap);
		if (cavern == null) {
			return false;
		}
		// The nearest wall lies towards the middle, or as good as.
		double dx = cavern.centerX - x;
		double dz = cavern.centerZ - z;
		double far = Noise.hypot(dx, dz);
		return far <= gap || cavern.wallDistance(x, z) < 1.05 || cavern.wallDistance(x + dx / far * gap, z + dz / far * gap) < 1.05;
	}

	/** The cavern whose middle is closest. Only that one is worked out. */
	public Cavern closest(double x, double z) {
		int bx = 0;
		int bz = 0;
		double best = Double.MAX_VALUE;
		for (int i = -1; i <= 1; i++) {
			for (int j = -1; j <= 1; j++) {
				int cx = (int) x + i * CELL;
				int cz = (int) z + j * CELL;
				Place place = placeOf(Math.floorDiv(cx, CELL), Math.floorDiv(cz, CELL));
				double d = Noise.hypot(place.x - x, place.z - z);
				if (d < best) {
					best = d;
					bx = cx;
					bz = cz;
				}
			}
		}
		return cellAt(bx, bz);
	}

	/** The caverns of the nine cells around this place, closest entrance first. */
	public List<Cavern> around(int x, int z) {
		List<Cavern> out = new ArrayList<>();
		for (int i = -1; i <= 1; i++) {
			for (int j = -1; j <= 1; j++) {
				out.add(cellAt(x + i * CELL, z + j * CELL));
			}
		}
		out.sort(Comparator.comparingDouble(c -> Noise.hypot(c.shaft.x() - x, c.shaft.z() - z)));
		return out;
	}

	/** The biome of the lost world at this spot, or null outside of it. */
	public Holder<Biome> biomeAt(int x, int y, int z) {
		Cavern cavern = near(x, z, 0);
		return cavern == null || y < Cavern.BOTTOM - 4 ? null : biome(recent.get().column(cavern, x, z), y);
	}

	/** For searches over long distances: answers whether this is in a cavern at all without working out the rivers in it. */
	public Holder<Biome> roughBiome(int x, int z) {
		Cavern cavern = near(x, z, 0);
		return cavern == null || cavern.wallDistance(x, z) > 1.02 ? null : biomes.get(LostWorld.BIOME);
	}

	/** Gives a chunk the biomes of the cavern in it, whatever other mods have put there. */
	public void writeBiomes(ChunkAccess chunk) {
		int minX = chunk.getPos().getMinBlockX();
		int minZ = chunk.getPos().getMinBlockZ();
		for (int i = 0; i < 4; i++) {
			for (int j = 0; j < 4; j++) {
				int x = minX + i * 4 + 2;
				int z = minZ + j * 4 + 2;
				Cavern cavern = near(x, z, 0);
				if (cavern == null) {
					continue;
				}
				Cavern.Column c = recent.get().column(cavern, x, z);
				for (int index = Math.max(0, chunk.getSectionIndex(Cavern.BOTTOM - 4)); index < chunk.getSectionsCount(); index++) {
					if (!(chunk.getSection(index).getBiomes() instanceof PalettedContainer<Holder<Biome>> stored)) {
						continue;
					}
					int bottom = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(index));
					for (int k = 0; k < 4; k++) {
						Holder<Biome> biome = bottom + k * 4 + 2 < Cavern.BOTTOM - 4 ? null : biome(c, bottom + k * 4 + 2);
						if (biome != null && stored.get(i, k, j) != biome) {
							stored.set(i, k, j, biome);
						}
					}
				}
			}
		}
	}

	private Holder<Biome> biome(Cavern.Column c, int y) {
		if (c.d > 1.02) {
			return null;
		}
		// The ice sheet and the air above it.
		if (y > c.ceil + 7 && (c.d < 0.93 || y > 56)) {
			return biomes.get(LostWorld.ANCIENT_GLACIER);
		}
		// Rock pillars count as floor, but they belong to the biome over their whole height.
		if (y < Math.min(c.floor, -20) - 8 && c.d <= 0.93) {
			return null;
		}
		return biomes.get(switch (c.zone) {
			case LAVA, ASH, ARENA -> LostWorld.SCORCHED_LANDS;
			case CHASM -> LostWorld.BONE_CHASM;
			case PLATES -> LostWorld.LEANING_STONES;
			default -> c.lowland ? LostWorld.MISTY_LAKES : LostWorld.BIOME;
		});
	}

	/** Biomes are asked for one height at a time; the column stays the same. One of these per thread. */
	private static final class Recent {
		private final Cavern.Column[] columns = new Cavern.Column[64];
		private final long[] places = new long[64];
		private Cavern cavern;

		Cavern.Column column(Cavern from, int x, int z) {
			if (cavern != from) {
				cavern = from;
				Arrays.fill(columns, null);
			}
			int slot = (x >> 2 & 7) << 3 | z >> 2 & 7;
			long place = (long) x << 32 | z & 0xFFFFFFFFL;
			if (columns[slot] == null || places[slot] != place) {
				columns[slot] = from.column(x, z);
				places[slot] = place;
			}
			return columns[slot];
		}
	}

	private int height(double x, double z) {
		return generator.getBaseHeight((int) x, (int) z, Heightmap.Types.OCEAN_FLOOR_WG, range, randomState);
	}

	/** Dry land at the entrance matters most, then a cold climate, then high ground above. */
	private Place choose(int cellX, int cellZ) {
		Place[] places = new Place[CANDIDATES];
		Cavern.Point[] shafts = new Cavern.Point[CANDIDATES];
		double[] cold = new double[CANDIDATES];
		for (int i = 0; i < CANDIDATES; i++) {
			long s = Noise.hash(seed, cellX, i, cellZ);
			int x = cellX * CELL + MARGIN + (int) (Noise.rand(s, 1, 0, 0) * (CELL - 2 * MARGIN));
			int z = cellZ * CELL + MARGIN + (int) (Noise.rand(s, 2, 0, 0) * (CELL - 2 * MARGIN));
			places[i] = new Place(s, x, z);
			shafts[i] = Cavern.shaftFor(s, x, z);
			double temperature = randomState.sampler().sample((int) shafts[i].x() >> 2, 16, (int) shafts[i].z() >> 2).temperature() / 10000.0;
			cold[i] = temperature < -0.45 ? 1.5 : -temperature;
		}
		// Heights are slow to compute, so the coldest go first and those that cannot win any more are skipped.
		int best = -1;
		double bestScore = Double.NEGATIVE_INFINITY;
		boolean[] done = new boolean[CANDIDATES];
		for (int round = 0; round < CANDIDATES; round++) {
			int next = -1;
			for (int i = 0; i < CANDIDATES; i++) {
				if (!done[i] && (next < 0 || cold[i] > cold[next])) {
					next = i;
				}
			}
			done[next] = true;
			if (cold[next] + 1 < bestScore) {
				break;
			}
			double dry = Math.min(0, height(shafts[next].x(), shafts[next].z()) - 65) * 0.1 + cold[next];
			if (dry + 1 < bestScore) {
				continue;
			}
			double score = dry + Math.min(height(places[next].x, places[next].z), 100) * 0.01;
			if (score > bestScore || score == bestScore && next < best) {
				bestScore = score;
				best = next;
			}
		}
		return places[best];
	}

	private Cavern create(Place place) {
		int lowest = 320;
		for (int i = -2; i <= 2; i++) {
			for (int j = -2; j <= 2; j++) {
				if (Math.abs(i) + Math.abs(j) < 4) {
					lowest = Math.min(lowest, height(place.x + i * 260, place.z + j * 260));
				}
			}
		}
		// Where the land is too low for a dome this high, CavernBuilder piles a glacier on top.
		return new Cavern(place.seed, place.x, place.z, Math.clamp((int) ((lowest + 18) * 1.5) - 34, 66, 108))
			.withSurface((x, z) -> height(x, z) - 1);
	}
}
