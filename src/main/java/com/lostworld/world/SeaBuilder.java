package com.lostworld.world;

import java.util.Random;

import com.lostworld.LostWorld;
import com.lostworld.block.PearlClamBlock;
import com.lostworld.block.UndertowBlock;
import com.lostworld.world.SeaShape.Column;
import com.lostworld.world.SeaShape.Land;
import com.lostworld.world.SeaShape.Place;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.KelpBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.TallSeagrassBlock;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.ChunkAccess;

/** Turns a {@link SeaShape} into the blocks of one chunk. Things wider than a chunk are drawn by every chunk they touch and clipped to it. */
final class SeaBuilder {
	private static final BlockState AIR = Blocks.CAVE_AIR.defaultBlockState();
	private static final BlockState WATER = Blocks.WATER.defaultBlockState();
	private static final BlockState BONE = Blocks.BONE_BLOCK.defaultBlockState();
	private static final BlockState CAP = LostWorld.GLOWCAP.defaultBlockState();
	private static final BlockState STEM = LostWorld.GLOWCAP_STEM.defaultBlockState();

	private final SeaShape shape;
	private final long seed;
	private final ChunkAccess chunk;
	private final int minX;
	private final int minZ;
	private final Column[] columns = new Column[256];
	private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

	SeaBuilder(SeaShape shape, ChunkAccess chunk) {
		this.shape = shape;
		this.seed = shape.seed;
		this.chunk = chunk;
		minX = chunk.getPos().getMinBlockX();
		minZ = chunk.getPos().getMinBlockZ();
		for (int i = 0; i < 256; i++) {
			columns[i] = shape.column(minX + (i >> 4), minZ + (i & 15));
		}
	}

	private boolean inside(int x, int z) {
		return x >= minX && x < minX + 16 && z >= minZ && z < minZ + 16;
	}

	private void set(int x, int y, int z, BlockState state) {
		if (inside(x, z)) {
			chunk.setBlockState(pos.set(x, y, z), state, false);
		}
	}

	private BlockState get(int x, int y, int z) {
		return chunk.getBlockState(pos.set(x, y, z));
	}

	/** Air above the water, water below. */
	private void clear(int x, int y, int z) {
		set(x, y, z, y <= SeaShape.LEVEL ? WATER : AIR);
	}

	private boolean far(double x, double z, double reach) {
		return Math.abs(x - minX - 8) > reach + 8 || Math.abs(z - minZ - 8) > reach + 8;
	}

	private int floorAt(double x, double z) {
		return shape.column((int) Math.floor(x), (int) Math.floor(z)).floor;
	}

	private double rand(int a, int b, int c) {
		return Noise.rand(seed, a, b, c);
	}

	private void ball(double cx, double cy, double cz, double r, BlockState state) {
		for (int x = (int) Math.floor(cx - r); x <= cx + r; x++) {
			for (int z = (int) Math.floor(cz - r); z <= cz + r; z++) {
				if (!inside(x, z)) {
					continue;
				}
				for (int y = (int) Math.floor(cy - r); y <= cy + r; y++) {
					double dx = x + 0.5 - cx;
					double dy = y + 0.5 - cy;
					double dz = z + 0.5 - cz;
					if (dx * dx + dy * dy + dz * dz <= r * r) {
						if (state == null) {
							clear(x, y, z);
						} else {
							set(x, y, z, state);
						}
					}
				}
			}
		}
	}

	// ---- ground ------------------------------------------------------------------------------------------------

	void terrain() {
		for (int i = 0; i < 256; i++) {
			int x = minX + (i >> 4);
			int z = minZ + (i & 15);
			Column c = columns[i];
			for (int y = SeaShape.BOTTOM; y <= c.floor; y++) {
				set(x, y, z, y < SeaShape.BOTTOM + 1 + (int) (3 * rand(x, y, z)) ? Blocks.BEDROCK.defaultBlockState() : ground(x, y, z, c));
			}
			for (int y = c.floor + 1; y <= SeaShape.LEVEL && y < c.ceil; y++) {
				set(x, y, z, WATER);
			}
			for (int y = c.ceil; y <= SeaShape.TOP; y++) {
				set(x, y, z, y > SeaShape.TOP - 2 ? Blocks.BEDROCK.defaultBlockState() : roof(x, y, z, y - c.ceil));
			}
		}
		net.minecraft.world.level.levelgen.Heightmap.primeHeightmaps(chunk, java.util.EnumSet.of(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG, net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG));
	}

	private BlockState stone(int x, int y, int z) {
		double n = Noise.at(seed + 30, x * 0.06, y * 0.13, z * 0.06);
		double ore = Noise.at(seed + 31, x * 0.16, y * 0.16, z * 0.16);
		if (ore > 0.66) {
			return LostWorld.DEEPSLATE_AMBERITE_ORE.defaultBlockState();
		}
		if (ore < -0.68) {
			return (Noise.rand(seed, x >> 3, y >> 3, z >> 3) < 0.4 ? Blocks.DEEPSLATE_DIAMOND_ORE : Blocks.DEEPSLATE_LAPIS_ORE).defaultBlockState();
		}
		return (n > 0.28 ? Blocks.TUFF : n < -0.34 ? Blocks.SMOOTH_BASALT : Blocks.DEEPSLATE).defaultBlockState();
	}

	/** Pin pricks of light far overhead, thick in some places like the threads of glowworms. */
	private BlockState roof(int x, int y, int z, int above) {
		if (above == 0) {
			double swarm = Noise.at(seed + 32, x / 46.0, z / 46.0);
			if (rand(x, 33, z) < 0.004 + 0.05 * Noise.smooth(0.1, 0.5, swarm)) {
				return LostWorld.GLOWWORMS.defaultBlockState();
			}
		}
		return stone(x, y, z);
	}

	private BlockState ground(int x, int y, int z, Column c) {
		int below = c.floor - y;
		if (below > 4) {
			return stone(x, y, z);
		}
		double speck = rand(x, y, z);
		double patch = Noise.at(seed + 34, x / 14.0, z / 14.0);
		if (c.land == Land.ABYSS) {
			return below > 1 ? stone(x, y, z) : (patch > 0.2 ? Blocks.SMOOTH_BASALT : patch < -0.2 ? Blocks.BLACKSTONE : speck < 0.5 ? Blocks.GRAVEL : Blocks.TUFF).defaultBlockState();
		}
		if (c.land == Land.REEF) {
			return (patch > 0.36 ? Blocks.CALCITE : patch < -0.42 ? LostWorld.CORALS[(int) (3 * Noise.rand(seed, x >> 3, 35, z >> 3))] : speck < 0.08 ? Blocks.GRAVEL : Blocks.SAND).defaultBlockState();
		}
		if (c.floor <= SeaShape.LEVEL && c.land != Land.THICKET && c.land != Land.GRAVEYARD) {
			boolean deep = c.floor < SeaShape.LEVEL - 26;
			if (patch > 0.4) {
				return stone(x, y, z);
			}
			return (deep ? patch < -0.25 ? Blocks.CLAY : speck < 0.6 ? Blocks.GRAVEL : Blocks.TUFF : patch < -0.4 ? Blocks.CLAY : speck < 0.12 ? Blocks.GRAVEL : Blocks.SAND).defaultBlockState();
		}
		return switch (c.land) {
			case THICKET -> below == 0 ? (patch > 0.3 ? Blocks.MOSS_BLOCK : patch < -0.35 ? Blocks.MUD : Blocks.MYCELIUM).defaultBlockState() : (speck < 0.3 ? Blocks.ROOTED_DIRT : Blocks.DIRT).defaultBlockState();
			case GRAVEYARD -> (patch > 0.3 ? speck < 0.5 ? Blocks.CALCITE : Blocks.DIORITE : patch < -0.3 ? Blocks.GRAVEL : speck < 0.12 ? Blocks.COARSE_DIRT : Blocks.SAND).defaultBlockState();
			default -> (patch > 0.38 ? Blocks.TUFF : patch < -0.32 ? Blocks.MOSS_BLOCK : speck < 0.15 ? Blocks.GRAVEL : Blocks.SAND).defaultBlockState();
		};
	}

	// ---- everything that stands on it --------------------------------------------------------------------------

	void furnish(ServerLevel level) {
		for (int i = 0; i < 256; i++) {
			plants(minX + (i >> 4), minZ + (i & 15), columns[i]);
		}
		mushrooms();
		corals();
		bones();
		smokers();
		wrecks();
		cove();
		Place city = shape.city(minX + 8, minZ + 8);
		new SunkenCity(chunk, seed, city.x(), SeaShape.CITY_FLOOR, city.z()).build();
		nests(level);
		springs();
		camps();
	}

	/** Whoever came down before: one camp by every way back up, others scattered over the dry land. */
	private void camps() {
		Place spring = shape.spring(minX + 8, minZ + 8);
		int x = spring.x() + 19;
		int z = spring.z() + 4;
		if (!far(x, z, Camp.REACH)) {
			new Camp(chunk, seed, x, floorAt(x, z) + 1, z, Direction.WEST, Camp.Style.CASTAWAY).pitch("castaway");
		}
		int cell = SeaShape.CAMP_CELL;
		for (int cx = Math.floorDiv(minX - Camp.REACH, cell); cx <= Math.floorDiv(minX + 16 + Camp.REACH, cell); cx++) {
			for (int cz = Math.floorDiv(minZ - Camp.REACH, cell); cz <= Math.floorDiv(minZ + 16 + Camp.REACH, cell); cz++) {
				Place place = shape.camp(cx, cz);
				if (place != null && !far(place.x(), place.z(), Camp.REACH)) {
					new Camp(chunk, seed, place.x(), floorAt(place.x(), place.z()) + 1, place.z(), Direction.from2DDataValue((int) (rand(cx, 220, cz) * 4)), Camp.Style.CASTAWAY).pitch("castaway");
				}
			}
		}
	}

	private void plants(int x, int z, Column c) {
		if (c.ceil - c.floor < 6) {
			return;
		}
		double roll = rand(x, 40, z);
		double grove = Noise.at(seed + 41, x / 18.0, z / 18.0);
		int y = c.floor + 1;
		if (c.land == Land.ABYSS) {
			if (roll < 0.004) {
				set(x, y, z, Blocks.SEA_PICKLE.defaultBlockState().setValue(BlockStateProperties.PICKLES, 1 + (int) (rand(x, 43, z) * 3)));
			}
			return;
		}
		if (c.land == Land.REEF && c.wet()) {
			garden(x, y, z, roll, grove);
			return;
		}
		if (c.wet()) {
			int depth = SeaShape.LEVEL - c.floor;
			if (depth > 5 && grove > 0.15 && roll < 0.16 && c.city > SeaShape.CITY_RADIUS - 4) {
				int tall = Math.min(depth - 2, 4 + (int) (rand(x, 42, z) * 22));
				for (int k = 0; k < tall; k++) {
					set(x, y + k, z, k == tall - 1 ? Blocks.KELP.defaultBlockState().setValue(KelpBlock.AGE, 24) : Blocks.KELP_PLANT.defaultBlockState());
				}
			} else if (roll < 0.1) {
				set(x, y, z, Blocks.SEAGRASS.defaultBlockState());
			} else if (roll < 0.14 && depth > 3) {
				set(x, y, z, Blocks.TALL_SEAGRASS.defaultBlockState().setValue(TallSeagrassBlock.HALF, DoubleBlockHalf.LOWER));
				set(x, y + 1, z, Blocks.TALL_SEAGRASS.defaultBlockState().setValue(TallSeagrassBlock.HALF, DoubleBlockHalf.UPPER));
			} else if (roll < 0.158 && depth > 2) {
				set(x, y, z, Blocks.SEA_PICKLE.defaultBlockState().setValue(BlockStateProperties.PICKLES, 1 + (int) (rand(x, 43, z) * 4)));
			}
			return;
		}
		if (c.spring < 7) {
			return;
		}
		switch (c.land) {
			case THICKET -> {
				if (roll < 0.05 + 0.1 * Math.max(0, grove)) {
					set(x, y, z, LostWorld.SPORE_TUFT.defaultBlockState());
				} else if (roll < 0.2) {
					set(x, y, z, (rand(x, 44, z) < 0.5 ? Blocks.BROWN_MUSHROOM : Blocks.RED_MUSHROOM).defaultBlockState());
				} else if (roll < 0.34) {
					set(x, y, z, Blocks.FERN.defaultBlockState());
				}
			}
			case SHORE -> {
				if (grove > 0.1 && roll < 0.07) {
					set(x, y, z, LostWorld.HORSETAIL.defaultBlockState());
				} else if (grove < -0.2 && roll < 0.03) {
					set(x, y, z, LostWorld.GIANT_FERN.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.LOWER));
					set(x, y + 1, z, LostWorld.GIANT_FERN.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER));
				} else if (roll < 0.012) {
					set(x, y, z, LostWorld.SPORE_TUFT.defaultBlockState());
				}
			}
			case GRAVEYARD -> {
				if (roll < 0.006) {
					set(x, y, z, Blocks.DEAD_BUSH.defaultBlockState());
				} else if (roll < 0.009) {
					set(x, y, z, BONE);
				} else if (roll < 0.011) {
					set(x, y, z, LostWorld.SPORE_TUFT.defaultBlockState());
				}
			}
			default -> {
			}
		}
	}

	/** Fans, grass, lights and clams between the corals. */
	private void garden(int x, int y, int z, double roll, double grove) {
		if (y >= SeaShape.LEVEL) {
			return;
		}
		int kind = (int) (rand(x, 45, z) * 5);
		if (roll < 0.12 + 0.12 * Math.max(0, grove)) {
			set(x, y, z, new Block[] {Blocks.TUBE_CORAL_FAN, Blocks.BRAIN_CORAL_FAN, Blocks.BUBBLE_CORAL_FAN, Blocks.FIRE_CORAL_FAN, Blocks.HORN_CORAL_FAN}[kind].defaultBlockState());
		} else if (roll < 0.26) {
			set(x, y, z, new Block[] {Blocks.TUBE_CORAL, Blocks.BRAIN_CORAL, Blocks.BUBBLE_CORAL, Blocks.FIRE_CORAL, Blocks.HORN_CORAL}[kind].defaultBlockState());
		} else if (roll < 0.36) {
			set(x, y, z, Blocks.SEAGRASS.defaultBlockState());
		} else if (roll < 0.39) {
			set(x, y, z, Blocks.SEA_PICKLE.defaultBlockState().setValue(BlockStateProperties.PICKLES, 1 + (int) (rand(x, 43, z) * 4)));
		} else if (roll < 0.396) {
			clam(x, y, z);
		}
	}

	private void clam(int x, int y, int z) {
		set(x, y, z, LostWorld.PEARL_CLAM.defaultBlockState().setValue(PearlClamBlock.WATERLOGGED, y <= SeaShape.LEVEL).setValue(PearlClamBlock.OPEN, rand(x, 46, z) < 0.6)
			.setValue(PearlClamBlock.FACING, Direction.from2DDataValue((int) (rand(x, 47, z) * 4))));
	}

	/** Heads, tables and antlers of coral, some of them shining. */
	private void corals() {
		int cell = 6;
		for (int cx = Math.floorDiv(minX - 8, cell); cx <= Math.floorDiv(minX + 24, cell); cx++) {
			for (int cz = Math.floorDiv(minZ - 8, cell); cz <= Math.floorDiv(minZ + 24, cell); cz++) {
				int x = cx * cell + (int) (rand(cx, 111, cz) * cell);
				int z = cz * cell + (int) (rand(cx, 112, cz) * cell);
				if (far(x, z, 8) || rand(cx, 110, cz) > 0.62) {
					continue;
				}
				Column c = shape.column(x, z);
				if (c.land != Land.REEF || c.floor > SeaShape.LEVEL - 4 || c.cove < 12) {
					continue;
				}
				coral(x, c.floor, z, SeaShape.LEVEL - c.floor - 1, new Random(Noise.hash(seed, cx, 113, cz)));
			}
		}
	}

	private void coral(int x, int y, int z, int room, Random random) {
		boolean shines = random.nextInt(3) > 0;
		BlockState state = shines ? LostWorld.CORALS[random.nextInt(3)].defaultBlockState()
			: new Block[] {Blocks.TUBE_CORAL_BLOCK, Blocks.BRAIN_CORAL_BLOCK, Blocks.BUBBLE_CORAL_BLOCK, Blocks.FIRE_CORAL_BLOCK, Blocks.HORN_CORAL_BLOCK}[random.nextInt(5)].defaultBlockState();
		switch (random.nextInt(4)) {
			case 0 -> {
				double r = 1.3 + random.nextDouble() * 1.9;
				ball(x + 0.5, y + r * 0.6, z + 0.5, Math.min(r, room * 0.6), state);
			}
			case 1 -> {
				// A table on a short stem.
				int tall = Math.min(room - 1, 2 + random.nextInt(4));
				for (int k = 1; k <= tall; k++) {
					set(x, y + k, z, state);
				}
				double r = 2 + random.nextDouble() * 2.2;
				for (int i = -4; i <= 4; i++) {
					for (int j = -4; j <= 4; j++) {
						if (Noise.hypot(i, j) <= r && rand(x + i, 114, z + j) < 0.9) {
							set(x + i, y + tall + 1, z + j, state);
						}
					}
				}
			}
			default -> {
				int arms = 3 + random.nextInt(4);
				for (int n = 0; n < arms; n++) {
					double a = n * Math.PI * 2 / arms + random.nextDouble();
					double lean = 0.15 + 0.45 * random.nextDouble();
					int tall = Math.min(room, 3 + random.nextInt(5));
					for (int k = 0; k <= tall; k++) {
						double out = 0.4 + lean * k * (k < 3 ? 1 : 0.8);
						set((int) Math.floor(x + 0.5 + Math.cos(a) * out), y + k, (int) Math.floor(z + 0.5 + Math.sin(a) * out), state);
					}
				}
			}
		}
	}

	/** Hot chimneys on the floor of the Abyss, and the hoards of whatever sank that far. */
	private void smokers() {
		int cell = 27;
		for (int cx = Math.floorDiv(minX - 12, cell); cx <= Math.floorDiv(minX + 28, cell); cx++) {
			for (int cz = Math.floorDiv(minZ - 12, cell); cz <= Math.floorDiv(minZ + 28, cell); cz++) {
				int x = cx * cell + (int) (rand(cx, 121, cz) * cell);
				int z = cz * cell + (int) (rand(cx, 122, cz) * cell);
				if (far(x, z, 12)) {
					continue;
				}
				Column c = shape.column(x, z);
				if (c.land != Land.ABYSS || c.floor > SeaShape.LEVEL - 74) {
					continue;
				}
				for (int n = 0; n < 4; n++) {
					int px = x + (int) (rand(cx, 123 + n, cz) * 11) - 5;
					int pz = z + (int) (rand(cx, 127 + n, cz) * 11) - 5;
					int tall = 2 + (int) (rand(cx, 131 + n, cz) * 9);
					int ground = floorAt(px, pz);
					for (int k = -1; k <= tall; k++) {
						double r = 1.7 * (1 - (double) k / (tall + 1)) + 0.4;
						for (int i = -2; i <= 2; i++) {
							for (int j = -2; j <= 2; j++) {
								if (Noise.hypot(i, j) <= r) {
									set(px + i, ground + k, pz + j, k == tall ? LostWorld.SMOKER.defaultBlockState() : (rand(px + i, 135 + k, pz + j) < 0.3 ? Blocks.BASALT : rand(px + i, 135 + k, pz + j) < 0.42 ? Blocks.RAW_COPPER_BLOCK : Blocks.SMOOTH_BASALT).defaultBlockState());
								}
							}
						}
					}
				}
				if (rand(cx, 140, cz) < 0.45) {
					chest(x, floorAt(x, z) + 1, z, "trench_hoard");
				}
			}
		}
		// Those who died above and came to rest down here.
		int wide = 76;
		for (int cx = Math.floorDiv(minX - 44, wide); cx <= Math.floorDiv(minX + 60, wide); cx++) {
			for (int cz = Math.floorDiv(minZ - 44, wide); cz <= Math.floorDiv(minZ + 60, wide); cz++) {
				double x = (cx + rand(cx, 141, cz)) * wide;
				double z = (cz + rand(cx, 142, cz)) * wide;
				if (!far(x, z, 40) && shape.column((int) x, (int) z).land == Land.ABYSS && floorAt(x, z) < SeaShape.LEVEL - 74) {
					giant(x, z, new Random(Noise.hash(seed, cx, 143, cz)));
				}
			}
		}
	}

	/** Where the plesiosaurs go to sing: a lagoon behind a ring of rock, a tree of living light in the middle and what they have gathered beneath it. */
	private void cove() {
		Place cove = shape.cove(minX + 8, minZ + 8);
		if (far(cove.x(), cove.z(), 44)) {
			return;
		}
		for (int i = 0; i < 256; i++) {
			int x = minX + (i >> 4);
			int z = minZ + (i & 15);
			Column c = columns[i];
			if (c.cove < 40 && c.floor > SeaShape.LEVEL + 4 && rand(x, 150, z) < 0.03) {
				// Crystals on the ring.
				int tall = 1 + (int) (rand(x, 151, z) * 5);
				for (int k = 0; k <= tall; k++) {
					set(x, c.floor + k, z, k == tall ? Blocks.AMETHYST_CLUSTER.defaultBlockState() : Blocks.AMETHYST_BLOCK.defaultBlockState());
				}
			}
		}
		int y = floorAt(cove.x(), cove.z());
		for (int k = -1; k <= 13; k++) {
			double r = k < 2 ? 1.9 : k < 9 ? 1.1 : 0.8;
			ball(cove.x() + 0.5 + Math.sin(k * 0.4) * 0.8, y + k, cove.z() + 0.5 + Math.cos(k * 0.4) * 0.8, r, LostWorld.CORALS[1].defaultBlockState());
		}
		for (int n = 0; n < 11; n++) {
			double a = n * 2.4;
			double long_ = 5 + 4.5 * rand(cove.x(), 152 + n, cove.z());
			double from = 6 + n * 0.65;
			for (double t = 0; t <= 1; t += 0.06) {
				double px = cove.x() + 0.5 + Math.cos(a) * long_ * t;
				double pz = cove.z() + 0.5 + Math.sin(a) * long_ * t;
				double py = y + from + 4.5 * t - 3 * t * t;
				ball(px, py, pz, t > 0.86 ? 1.7 : 0.8, LostWorld.CORALS[t > 0.86 ? n % 3 : 1].defaultBlockState());
			}
		}
		for (int i = 0; i < 9; i++) {
			double a = i * Math.PI * 2 / 9;
			int x = (int) Math.floor(cove.x() + 0.5 + Math.cos(a) * 3.6);
			int z = (int) Math.floor(cove.z() + 0.5 + Math.sin(a) * 3.6);
			set(x, floorAt(x, z), z, Blocks.MOSS_BLOCK.defaultBlockState());
			if (i % 3 != 0 && floorAt(x, z) >= SeaShape.LEVEL) {
				clam(x, floorAt(x, z) + 1, z);
			}
		}
		chest(cove.x() + 3, floorAt(cove.x() + 3, cove.z()) + 1, cove.z() + 1, "singing_cove");
		chest(cove.x() - 3, floorAt(cove.x() - 3, cove.z()) + 1, cove.z() - 1, "singing_cove");
	}

	/** Trees of the thicket: tall stems under broad caps that keep out what little light there is. */
	private void mushrooms() {
		int cell = 9;
		for (int cx = Math.floorDiv(minX - 14, cell); cx <= Math.floorDiv(minX + 30, cell); cx++) {
			for (int cz = Math.floorDiv(minZ - 14, cell); cz <= Math.floorDiv(minZ + 30, cell); cz++) {
				double roll = rand(cx, 50, cz);
				int x = cx * cell + (int) (rand(cx, 51, cz) * cell);
				int z = cz * cell + (int) (rand(cx, 52, cz) * cell);
				if (far(x, z, 14)) {
					continue;
				}
				Column c = shape.column(x, z);
				if (c.land != Land.THICKET && !(c.land == Land.SHORE && c.spring > 22 && !c.wet() && roll < 0.05) || roll > 0.86 || c.ceil - c.floor < 50) {
					continue;
				}
				mushroom(x, c.floor, z, new Random(Noise.hash(seed, cx, 53, cz)), c.land == Land.THICKET);
			}
		}
	}

	private void mushroom(int x, int y, int z, Random random, boolean wild) {
		boolean giant = wild && random.nextInt(5) == 0;
		int tall = giant ? 25 + random.nextInt(12) : wild ? 9 + random.nextInt(11) : 5 + random.nextInt(4);
		double r = giant ? 9 + random.nextDouble() * 3 : wild ? 4 + random.nextDouble() * 3 : 2.5 + random.nextDouble();
		double thick = giant ? 1.7 : 0.8;
		double lean = random.nextDouble() * Math.PI * 2;
		double bend = (giant ? 4 : 2) * random.nextDouble();
		boolean bell = random.nextInt(3) == 0;
		for (int k = -2; k <= tall; k++) {
			double t = Math.max(0, k) / (double) tall;
			double w = thick * (1.35 - 0.5 * t);
			double sx = x + 0.5 + Math.cos(lean) * bend * t * t;
			double sz = z + 0.5 + Math.sin(lean) * bend * t * t;
			for (int i = (int) Math.floor(sx - w); i <= sx + w; i++) {
				for (int j = (int) Math.floor(sz - w); j <= sz + w; j++) {
					if (Noise.hypot(i + 0.5 - sx, j + 0.5 - sz) <= Math.max(0.72, w)) {
						set(i, y + k, j, STEM);
					}
				}
			}
		}
		double cx = x + 0.5 + Math.cos(lean) * bend;
		double cz = z + 0.5 + Math.sin(lean) * bend;
		double high = bell ? r * 0.95 : r * 0.42;
		for (int i = (int) Math.floor(cx - r); i <= cx + r; i++) {
			for (int j = (int) Math.floor(cz - r); j <= cz + r; j++) {
				if (!inside(i, j)) {
					continue;
				}
				double d = Noise.hypot(i + 0.5 - cx, j + 0.5 - cz) / r;
				if (d > 1) {
					continue;
				}
				int top = (int) Math.round(high * Math.sqrt(1 - d * d));
				int low = d > 0.72 ? -1 - (bell ? 2 : 0) : top - 1;
				for (int k = Math.min(low, top); k <= top; k++) {
					boolean spot = Noise.at(seed + 54, i * 0.42, k * 0.42, j * 0.42) > 0.3;
					set(i, y + tall + k, j, spot || k == low && d > 0.72 ? CAP : LostWorld.DUSKCAP.defaultBlockState());
				}
				// Threads hang from the rim.
				if (d > 0.72 && giant && rand(i, 55, j) < 0.12) {
					for (int k = 2; k < 3 + rand(i, 56, j) * 7; k++) {
						set(i, y + tall - k, j, Blocks.HANGING_ROOTS.defaultBlockState());
						if (k > 1) {
							break;
						}
					}
				}
			}
		}
	}

	/** Skeletons of giants, some whole on their sides, some half sunk in the dust. */
	private void bones() {
		int cell = 44;
		for (int cx = Math.floorDiv(minX - 44, cell); cx <= Math.floorDiv(minX + 60, cell); cx++) {
			for (int cz = Math.floorDiv(minZ - 44, cell); cz <= Math.floorDiv(minZ + 60, cell); cz++) {
				double x = (cx + 0.2 + 0.6 * rand(cx, 60, cz)) * cell;
				double z = (cz + 0.2 + 0.6 * rand(cx, 61, cz)) * cell;
				if (far(x, z, 40)) {
					continue;
				}
				Column c = shape.column((int) x, (int) z);
				if (c.land != Land.GRAVEYARD || c.ceil - c.floor < 40) {
					continue;
				}
				giant(x, z, new Random(Noise.hash(seed, cx, 62, cz)));
			}
		}
		// Loose dust with something in it, thickest around the bones.
		for (int i = 0; i < 256; i++) {
			Column c = columns[i];
			int x = minX + (i >> 4);
			int z = minZ + (i & 15);
			if (c.land == Land.GRAVEYARD && rand(x, 63, z) < 0.012 && get(x, c.floor + 1, z).isAir()) {
				dig(x, c.floor, z);
			}
		}
	}

	private void dig(int x, int y, int z) {
		if (!inside(x, z)) {
			return;
		}
		BlockPos at = new BlockPos(x, y, z);
		BlockState state = (rand(x, 64, z) < 0.6 ? Blocks.SUSPICIOUS_SAND : Blocks.SUSPICIOUS_GRAVEL).defaultBlockState();
		// Both fall when nothing holds them.
		chunk.setBlockState(at.below(), Blocks.CALCITE.defaultBlockState(), false);
		chunk.setBlockState(at, state, false);
		BrushableBlockEntity dust = new BrushableBlockEntity(at, state);
		dust.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, LostWorld.id("archaeology/giants")), Noise.hash(seed, x, y, z));
		chunk.setBlockEntity(dust);
	}

	private void giant(double x, double z, Random random) {
		double a = random.nextDouble() * Math.PI * 2;
		double dx = Math.cos(a);
		double dz = Math.sin(a);
		int kind = random.nextInt(4);
		double length = 26 + random.nextDouble() * 16;
		double rib = 6 + random.nextDouble() * 5;
		if (kind == 3) {
			// A skull all by itself, large enough to walk into.
			double y = floorAt(x, z) + 3;
			ball(x, y, z, 6, BONE);
			for (double t = 3; t < 14; t += 0.7) {
				ball(x + dx * t, y - 1, z + dz * t, 4.4 - t * 0.12, BONE);
			}
			for (double t = -3; t < 12; t += 0.7) {
				ball(x + dx * t, y - 1.4, z + dz * t, 3 - t * 0.08, null);
			}
			for (int side = -1; side <= 1; side += 2) {
				ball(x + dx * 2.4 - dz * 5.1 * side, y + 2, z + dz * 2.4 + dx * 5.1 * side, 2, null);
			}
			for (double t = 5; t < 14; t += 1.6) {
				for (int side = -1; side <= 1; side += 2) {
					double tx = x + dx * t - dz * 3.4 * side;
					double tz = z + dz * t + dx * 3.4 * side;
					for (int k = 0; k < 3; k++) {
						set((int) Math.floor(tx), floorAt(tx, tz) + k, (int) Math.floor(tz), Blocks.QUARTZ_BLOCK.defaultBlockState());
					}
				}
			}
			dig((int) Math.floor(x), floorAt(x, z), (int) Math.floor(z));
			return;
		}
		double sink = kind == 1 ? rib * 0.45 : 0;
		double base = floorAt(x, z) + rib * 0.75 + 0.6 - sink;
		BlockState along = BONE.setValue(RotatedPillarBlock.AXIS, Math.abs(dx) > Math.abs(dz) ? Direction.Axis.X : Direction.Axis.Z);
		for (double t = -length / 2; t < length / 2 + 9; t += 0.45) {
			double f = t / length + 0.5;
			double px = x + dx * t;
			double pz = z + dz * t;
			// The tail sinks to the ground, the neck rises a little and droops.
			double y = f < 0.3 ? base - (0.3 - f) * (0.3 - f) * 10 * (rib * 0.7) : f > 0.85 ? base + 2.4 * Math.sin((f - 0.85) * 7) : base + Math.sin(f * Math.PI) * 1.4;
			y = Math.max(y, floorAt(px, pz) - 0.2);
			ball(px, y, pz, f < 0.3 ? 0.7 + f : 1.15, along);
			if ((int) (t * 2) % 4 == 0 && f > 0.15) {
				set((int) Math.floor(px), (int) Math.floor(y + 2), (int) Math.floor(pz), BONE);
			}
		}
		for (double t = -length * 0.22; t < length * 0.36; t += 2.6) {
			double f = t / length + 0.5;
			double size = rib * (0.5 + 0.5 * Math.sin((f - 0.2) * 4));
			boolean broken = random.nextInt(6) == 0;
			for (int side = -1; side <= 1; side += 2) {
				for (double b = 0.1; b < (broken ? 1.1 : 2.6); b += 0.07) {
					double out = Math.sin(b) * size * side;
					set((int) Math.floor(x + dx * t - dz * out), (int) Math.floor(base + 1 - (1 - Math.cos(b)) * size * 0.8), (int) Math.floor(z + dz * t + dx * out), BONE);
				}
			}
		}
		for (int i = 0; i < 4; i++) {
			double t = i < 2 ? -length * 0.24 : length * 0.33;
			int side = i % 2 == 0 ? 1 : -1;
			double lx = x + dx * t - dz * side * rib * 0.7;
			double lz = z + dz * t + dx * side * rib * 0.7;
			double ex = lx - dz * side * (3 + rib * 0.6) + dx * 2;
			double ez = lz + dx * side * (3 + rib * 0.6) + dz * 2;
			for (double k = 0; k <= 1; k += 0.05) {
				double px = lx + (ex - lx) * k;
				double pz = lz + (ez - lz) * k;
				ball(px, Math.max(floorAt(px, pz) + 0.6, base - 1 - k * rib), pz, k < 0.08 || k > 0.92 ? 1.3 : 0.85, BONE);
			}
		}
		double hx = x + dx * (length / 2 + 11);
		double hz = z + dz * (length / 2 + 11);
		double hy = Math.max(floorAt(hx, hz) + 2.4, base - sink * 0.3);
		ball(hx, hy, hz, 3.3, BONE);
		for (double t = 2; t < 8; t += 0.5) {
			ball(hx + dx * t, hy - 0.7, hz + dz * t, 2.4 - t * 0.09, BONE);
		}
		for (int side = -1; side <= 1; side += 2) {
			ball(hx + dx * 1.6 - dz * 2.8 * side, hy + 1, hz + dz * 1.6 + dx * 2.8 * side, 1.3, null);
		}
		for (int i = 0; i < 7; i++) {
			double px = x + dx * (random.nextDouble() - 0.5) * length * 0.7 - dz * (random.nextDouble() - 0.5) * rib * 1.3;
			double pz = z + dz * (random.nextDouble() - 0.5) * length * 0.7 + dx * (random.nextDouble() - 0.5) * rib * 1.3;
			int gx = (int) Math.floor(px);
			int gz = (int) Math.floor(pz);
			if (inside(gx, gz) && columns[gx - minX << 4 | gz - minZ].land == Land.GRAVEYARD && get(gx, floorAt(gx, gz) + 1, gz).isAir()) {
				dig(gx, floorAt(gx, gz), gz);
			}
		}
	}

	private void chest(int x, int y, int z, String table) {
		if (!inside(x, z)) {
			return;
		}
		BlockPos at = new BlockPos(x, y, z);
		BlockState state = Blocks.CHEST.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, y <= SeaShape.LEVEL);
		chunk.setBlockState(at.below(), Blocks.DARK_PRISMARINE.defaultBlockState(), false);
		chunk.setBlockState(at, state, false);
		clear(x, y + 1, z);
		ChestBlockEntity chest = new ChestBlockEntity(at, state);
		chest.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, LostWorld.id("chests/" + table)), Noise.hash(seed, x, y, z));
		chunk.setBlockEntity(chest);
	}

	/** Boats of hide and bone and one or two proper ships, broken on the bottom. */
	private void wrecks() {
		int cell = SeaShape.WRECK_CELL;
		for (int cx = Math.floorDiv(minX - 26, cell); cx <= Math.floorDiv(minX + 42, cell); cx++) {
			for (int cz = Math.floorDiv(minZ - 26, cell); cz <= Math.floorDiv(minZ + 42, cell); cz++) {
				Place place = shape.wreck(cx, cz);
				if (place == null || far(place.x(), place.z(), 22)) {
					continue;
				}
				double turn = rand(cx, 70, cz) * Math.PI * 2;
				double roll = 0.25 + 0.35 * rand(cx, 71, cz);
				double base = floorAt(place.x(), place.z()) + 2.5;
				double cos = Math.cos(turn);
				double sin = Math.sin(turn);
				for (int dx = -20; dx <= 20; dx++) {
					for (int dz = -20; dz <= 20; dz++) {
						int x = place.x() + dx;
						int z = place.z() + dz;
						if (!inside(x, z)) {
							continue;
						}
						for (int dy = -7; dy <= 20; dy++) {
							int y = (int) base + dy;
							double a = dx * cos + dz * sin;
							double side = -dx * sin + dz * cos;
							double c = side * Math.cos(roll) + dy * Math.sin(roll);
							double h = -side * Math.sin(roll) + dy * Math.cos(roll);
							BlockState state = hull(a, h, c, x, y, z);
							if (state != null && y < SeaShape.LEVEL + 6) {
								set(x, y, z, state);
							} else if (state == null && Math.abs(c) < 3.6 && h > -2.5 && h < 4 && a > -13 && a < 12 && y > SeaShape.BOTTOM + 8) {
								clear(x, y, z);
							}
						}
					}
				}
				for (int k = -1; k <= 1; k += 2) {
					double a = k < 0 ? -9 : 4;
					double side = 0.6 * Math.cos(roll) + 2.4 * Math.sin(roll);
					double dy = 0.6 * Math.sin(roll) - 2.4 * Math.cos(roll);
					chest((int) Math.round(place.x() + a * cos - side * sin), (int) Math.round(base + dy + 1), (int) Math.round(place.z() + a * sin + side * cos), "sunken_hoard");
				}
			}
		}
	}

	/** Shell, ribs, a deck full of holes and two stumps of masts. Null where there is nothing. */
	private BlockState hull(double a, double h, double c, int x, int y, int z) {
		double rot = rand(x, y, z);
		double wide = 5 * (1 - Math.pow(Math.min(1, Math.abs(a) / (a > 0 ? 17.0 : 14.5)), a > 0 ? 2.2 : 6));
		double out = wide * Math.sqrt(Math.clamp((h + 4.5) / 6, 0.0, 1.0));
		boolean hole = Noise.at(seed + 72, x * 0.2, y * 0.2, z * 0.2) > 0.3;
		if (Math.abs(c) <= out && h >= -4.5 && h < 4.6 && a > -14.5 && a < 17) {
			boolean shell = Math.abs(c) > out - 1.1 || h < -3.4 || a < -13.4;
			boolean frame = Math.abs(a - Math.round(a / 4) * 4) < 0.55 && Math.abs(c) > out - 1.9;
			if (frame) {
				return BONE;
			}
			if (shell) {
				return hole || rot < 0.1 ? null : (rot < 0.4 ? Blocks.DARK_OAK_PLANKS : rot < 0.5 ? Blocks.MOSS_BLOCK : Blocks.SPRUCE_PLANKS).defaultBlockState();
			}
			if (h > 1.9 && h <= 2.9) {
				return hole || rot < 0.3 ? null : Blocks.SPRUCE_PLANKS.defaultBlockState();
			}
			return null;
		}
		if (Noise.hypot(a + 4, c) < 0.8 && h > -4 && h < 15 || Noise.hypot(a - 7, c) < 0.8 && h > -4 && h < 8) {
			return Blocks.STRIPPED_SPRUCE_WOOD.defaultBlockState();
		}
		if (Math.abs(h - 10) < 0.55 && Math.abs(a + 4) < 0.6 && Math.abs(c) < 6) {
			return Blocks.STRIPPED_SPRUCE_WOOD.defaultBlockState();
		}
		return null;
	}

	/** A bowl ringed by ribs of whatever the mosasaur has eaten, its hoard in the middle. */
	private void nests(ServerLevel level) {
		Place nest = shape.nest(minX + 8, minZ + 8);
		if (far(nest.x(), nest.z(), 40)) {
			return;
		}
		for (int i = 0; i < 18; i++) {
			double a = i * Math.PI * 2 / 18;
			double tall = 11 + 9 * rand(nest.x(), 80 + i, nest.z());
			for (double t = 0; t < 1; t += 0.03) {
				double r = 30 - 12 * t * t;
				double x = nest.x() + Math.cos(a) * r;
				double z = nest.z() + Math.sin(a) * r;
				ball(x, floorAt(nest.x() + Math.cos(a) * 30, nest.z() + Math.sin(a) * 30) + t * tall, z, 1.5 - t * 0.8, BONE);
			}
		}
		for (int i = 0; i < 40; i++) {
			double a = rand(i, 82, nest.x()) * Math.PI * 2;
			double r = 4 + 20 * rand(i, 83, nest.z());
			int x = (int) Math.floor(nest.x() + Math.cos(a) * r);
			int z = (int) Math.floor(nest.z() + Math.sin(a) * r);
			set(x, floorAt(x, z) + 1, z, i % 4 == 0 ? Blocks.SEA_LANTERN.defaultBlockState() : BONE);
		}
		// The hoard lies on a dais, lit from below.
		int dais = floorAt(nest.x(), nest.z()) + 1;
		for (int dx = -7; dx <= 7; dx++) {
			for (int dz = -7; dz <= 7; dz++) {
				double r = Noise.hypot(dx, dz);
				for (int h = -3; h < 2 && r < 7.3; h++) {
					if (r < (h < 1 ? 7.3 : 5)) {
						int n = Math.floorMod(dx * 5 + dz * 3 + h, 7);
						set(nest.x() + dx, dais + h, nest.z() + dz, (r > (h < 1 ? 6.2 : 4) ? n < 2 ? Blocks.SEA_LANTERN : Blocks.DARK_PRISMARINE : n == 0 ? Blocks.GOLD_BLOCK : n < 3 ? Blocks.PRISMARINE : Blocks.PRISMARINE_BRICKS).defaultBlockState());
					} else {
						set(nest.x() + dx, dais + h, nest.z() + dz, WATER);
					}
				}
			}
		}
		for (int i = 0; i < 6; i++) {
			double a = i * Math.PI / 3 + 0.5;
			for (int h = 0; h < 4; h++) {
				set((int) Math.round(nest.x() + Math.cos(a) * 6), dais + 1 + h, (int) Math.round(nest.z() + Math.sin(a) * 6), h == 3 ? Blocks.SEA_LANTERN.defaultBlockState() : BONE);
			}
		}
		for (int i = 0; i < 3; i++) {
			double a = i * 2.1;
			int x = nest.x() + (int) (Math.cos(a) * 3);
			int z = nest.z() + (int) (Math.sin(a) * 3);
			chest(x, dais + 2, z, "mosasaur_hoard");
		}
		if (inside(nest.x(), nest.z())) {
			Mob lord = java.util.Objects.requireNonNull(LostWorld.MOSASAUR.create(level));
			lord.moveTo(nest.x() + 0.5, Math.min(floorAt(nest.x(), nest.z()) + 16, SeaShape.LEVEL - 6), nest.z() + 0.5, 0, 0);
			lord.setPersistenceRequired();
			chunk.addEntity(lord);
		}
	}

	/** The way back: a shaft of water that climbs from a basin on the islet into the roof. */
	private void springs() {
		Place spring = shape.spring(minX + 8, minZ + 8);
		if (far(spring.x(), spring.z(), 14)) {
			return;
		}
		BlockState current = LostWorld.UNDERTOW.defaultBlockState().setValue(UndertowBlock.UP, true);
		int floor = floorAt(spring.x(), spring.z());
		int roof = shape.column(spring.x(), spring.z()).ceil;
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				double r = Noise.hypot(dx, dz);
				if (r > 2.3) {
					continue;
				}
				int x = spring.x() + dx;
				int z = spring.z() + dz;
				if (!inside(x, z)) {
					continue;
				}
				int ground = shape.column(x, z).floor;
				for (int y = ground + 1; y < roof + 5; y++) {
					set(x, y, z, r < 1.6 ? current : y <= SeaShape.LEVEL ? WATER : y >= roof ? Blocks.TUFF.defaultBlockState() : AIR);
				}
			}
		}
		for (int i = 0; i < 9; i++) {
			// Standing stones lead the eye to it.
			double a = i * Math.PI * 2 / 9;
			double r = 9 + 1.2 * rand(spring.x(), 90 + i, spring.z());
			int x = (int) Math.floor(spring.x() + Math.cos(a) * r);
			int z = (int) Math.floor(spring.z() + Math.sin(a) * r);
			int y = floorAt(x, z);
			int tall = 2 + (int) (4 * rand(spring.x(), 100 + i, spring.z()));
			for (int k = 0; k <= tall; k++) {
				Block block = k == tall ? LostWorld.GLOWCAP : k % 2 == 0 ? Blocks.CHISELED_TUFF : Blocks.POLISHED_TUFF;
				set(x, y + k, z, block.defaultBlockState());
			}
		}
	}
}
