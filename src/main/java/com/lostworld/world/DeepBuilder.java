package com.lostworld.world;

import com.lostworld.Deep;
import com.lostworld.LostWorld;
import com.lostworld.block.DeepPlantBlock;
import com.lostworld.world.DeepShape.Column;
import com.lostworld.world.DeepShape.Hollow;
import com.lostworld.world.DeepShape.Land;
import com.lostworld.world.SeaShape.Place;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.ChunkAccess;

/** Turns a {@link DeepShape} into the blocks of one chunk. Whatever is wider than a chunk is drawn by every chunk it touches and clipped to it. */
final class DeepBuilder {
	private static final BlockState AIR = Blocks.CAVE_AIR.defaultBlockState();
	private static final BlockState WATER = Blocks.WATER.defaultBlockState();
	private static final BlockState PLANK = Deep.WRECK_PLANKS.defaultBlockState();
	private static final int LEVEL = DeepShape.LEVEL;

	private final DeepShape shape;
	private final long seed;
	private final ChunkAccess chunk;
	private final int minX;
	private final int minZ;
	private final Column[] columns = new Column[256];
	private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

	DeepBuilder(DeepShape shape, ChunkAccess chunk) {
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
		if (inside(x, z) && y > DeepShape.BOTTOM + 4 && y < DeepShape.TOP - 3) {
			chunk.setBlockState(pos.set(x, y, z), state, false);
		}
	}

	private void set(int x, int y, int z, Block block) {
		set(x, y, z, block.defaultBlockState());
	}

	private BlockState get(int x, int y, int z) {
		return chunk.getBlockState(pos.set(x, y, z));
	}

	/** Air above the water, water below. */
	private void clear(int x, int y, int z) {
		set(x, y, z, y <= LEVEL ? WATER : AIR);
	}

	private boolean open(int x, int y, int z) {
		BlockState state = get(x, y, z);
		return state.isAir() || state.is(Blocks.WATER);
	}

	private boolean far(double x, double z, double reach) {
		return Math.abs(x - minX - 8) > reach + 8 || Math.abs(z - minZ - 8) > reach + 8;
	}

	private Column at(double x, double z) {
		int bx = (int) Math.floor(x);
		int bz = (int) Math.floor(z);
		return inside(bx, bz) ? columns[bx - minX << 4 | bz - minZ] : shape.column(bx, bz);
	}

	private double rand(int a, int b, int c) {
		return Noise.rand(seed, a, b, c);
	}

	/** Something that grows, in water or in the air. */
	private void plant(int x, int y, int z, Block block) {
		if (inside(x, z) && open(x, y, z) && get(x, y - 1, z).isSolidRender(chunk, new BlockPos(x, y - 1, z))) {
			set(x, y, z, block.defaultBlockState().setValue(DeepPlantBlock.WATERLOGGED, y <= LEVEL));
		}
	}

	// ---- ground ------------------------------------------------------------------------------------------------

	void terrain() {
		for (int i = 0; i < 256; i++) {
			int x = minX + (i >> 4);
			int z = minZ + (i & 15);
			Column c = columns[i];
			for (int y = DeepShape.BOTTOM; y <= DeepShape.TOP; y++) {
				BlockState state;
				if (y < DeepShape.BOTTOM + 1 + (int) (3 * rand(x, y, z)) || y > DeepShape.TOP - 2) {
					state = Blocks.BEDROCK.defaultBlockState();
				} else if (y <= c.floor) {
					state = c.floor - y > 4 ? stone(x, y, z, c) : ground(x, y, z, c);
				} else if (y >= c.ceil) {
					state = roof(x, y, z, c);
				} else {
					state = y <= LEVEL ? WATER : AIR;
				}
				chunk.setBlockState(pos.set(x, y, z), state, false);
			}
		}
		net.minecraft.world.level.levelgen.Heightmap.primeHeightmaps(chunk, java.util.EnumSet.of(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG, net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG));
	}

	private BlockState stone(int x, int y, int z, Column c) {
		double ore = Noise.at(seed + 31, x * 0.16, y * 0.16, z * 0.16);
		if (c.land == Land.SMOKERS && ore > 0.5) {
			return Deep.ORICHALCUM_ORE.defaultBlockState();
		}
		if (ore > 0.68) {
			return Blocks.DEEPSLATE_GOLD_ORE.defaultBlockState();
		}
		if (ore < -0.68) {
			return (Noise.rand(seed, x >> 3, y >> 3, z >> 3) < 0.5 ? Blocks.DEEPSLATE_DIAMOND_ORE : Blocks.DEEPSLATE_LAPIS_ORE).defaultBlockState();
		}
		double n = Noise.at(seed + 30, x * 0.05, y * 0.14, z * 0.05);
		return (n > 0.3 ? Blocks.TUFF : n < -0.3 ? Blocks.SMOOTH_BASALT : n < -0.24 ? Blocks.BLACKSTONE : Blocks.DEEPSLATE).defaultBlockState();
	}

	private BlockState roof(int x, int y, int z, Column c) {
		if (y == c.ceil) {
			double swarm = Noise.at(seed + 32, x / 40.0, z / 40.0);
			double much = c.airy() ? 0.03 + 0.05 * Noise.smooth(0, 0.5, swarm) : 0.002 + 0.02 * Noise.smooth(0.15, 0.6, swarm);
			if (rand(x, 33, z) < much) {
				return LostWorld.GLOWWORMS.defaultBlockState();
			}
		}
		return stone(x, y, z, c);
	}

	private BlockState ground(int x, int y, int z, Column c) {
		int below = c.floor - y;
		double speck = rand(x, y, z);
		double patch = Noise.at(seed + 34, x / 14.0, z / 14.0);
		if (c.floor > LEVEL && c.land != Land.VAULT) {
			int kind = c.hollow == null ? 1 : c.hollow.kind();
			if (kind == 2) {
				return (patch > 0.25 ? Blocks.AMETHYST_BLOCK : patch < -0.3 ? Blocks.SMOOTH_BASALT : Blocks.CALCITE).defaultBlockState();
			}
			if (c.floor <= LEVEL + 1) {
				return (speck < 0.3 ? Blocks.GRAVEL : speck < 0.5 ? Blocks.CLAY : Blocks.SAND).defaultBlockState();
			}
			return below > 0 ? (below > 2 ? Blocks.TUFF : Blocks.ROOTED_DIRT).defaultBlockState() : (patch < -0.35 ? Blocks.MUD : patch > 0.45 ? Blocks.TUFF : Blocks.MOSS_BLOCK).defaultBlockState();
		}
		return switch (c.land) {
			case SMOKERS -> {
				double crack = Math.abs(Noise.at(seed + 35, x / 21.0, z / 21.0));
				if (crack < 0.035 && below < 2) {
					yield Blocks.MAGMA_BLOCK.defaultBlockState();
				}
				yield (crack < 0.08 ? Blocks.BLACKSTONE : patch > 0.18 ? Deep.VENT_ROCK : patch < -0.28 ? Blocks.SMOOTH_BASALT : speck < 0.5 ? Blocks.TUFF : Blocks.GRAVEL).defaultBlockState();
			}
			case GRAVES -> (patch > 0.3 ? Blocks.CLAY : patch < -0.34 ? Blocks.GRAVEL : speck < 0.12 ? Blocks.SOUL_SAND : Blocks.MUD).defaultBlockState();
			case VAULT -> (patch > 0.34 ? Blocks.DARK_PRISMARINE : patch < -0.3 ? Blocks.BLACKSTONE : speck < 0.3 ? Blocks.TUFF : Blocks.DEEPSLATE).defaultBlockState();
			default -> {
				if (Math.abs(patch) > 0.42) {
					yield stone(x, y, z, c);
				}
				yield (patch < -0.12 ? Blocks.CLAY : speck < 0.3 ? Blocks.GRAVEL : speck < 0.75 ? Blocks.TUFF : Blocks.MUD).defaultBlockState();
			}
		};
	}

	// ---- everything that stands on it --------------------------------------------------------------------------

	void furnish() {
		smokers();
		graves();
		hollow();
		rift();
		vault();
		for (int i = 0; i < 256; i++) {
			growth(minX + (i >> 4), minZ + (i & 15), columns[i]);
		}
	}

	/** Small life on the ground: thick by the vents, in lone meadows on the plain. */
	private void growth(int x, int z, Column c) {
		int y = c.floor + 1;
		if (!open(x, y, z)) {
			return;
		}
		double roll = rand(x, 40, z);
		double grove = Noise.at(seed + 41, x / 17.0, z / 17.0);
		if (c.floor <= LEVEL) {
			double worms = c.land == Land.SMOKERS ? 0.02 + 0.5 * Noise.smooth(0.12, 0.4, grove) : 0;
			double lamps = c.land == Land.SMOKERS || c.land == Land.VAULT ? 0.004 : c.land == Land.GRAVES ? 0.006 : 0.002 + 0.2 * Noise.smooth(0.3, 0.55, grove);
			if (roll < worms) {
				plant(x, y, z, Deep.TUBE_WORMS);
			} else if (roll > 1 - lamps) {
				plant(x, y, z, Deep.GLOW_POLYP);
			}
			return;
		}
		if (c.land == Land.VAULT) {
			if (roll < 0.14) {
				plant(x, y, z, Deep.GLOW_POLYP);
			}
			return;
		}
		int kind = c.hollow == null ? 1 : c.hollow.kind();
		boolean moss = get(x, y - 1, z).is(Blocks.MOSS_BLOCK);
		if (roll < 0.05) {
			plant(x, y, z, Deep.GLOW_POLYP);
		} else if (kind == 2) {
			if (roll < 0.17 && get(x, y - 1, z).is(Blocks.AMETHYST_BLOCK)) {
				set(x, y, z, (roll < 0.1 ? Blocks.AMETHYST_CLUSTER : Blocks.LARGE_AMETHYST_BUD).defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.UP));
			}
		} else if (moss) {
			if (roll < 0.3) {
				set(x, y, z, Blocks.MOSS_CARPET);
			} else if (roll < 0.36) {
				set(x, y, z, roll < 0.33 ? Blocks.AZALEA : Blocks.FLOWERING_AZALEA);
			} else if (roll < 0.55) {
				set(x, y, z, Blocks.SHORT_GRASS);
			}
		}
		// Vines with glowing berries hang from the dome.
		if (kind != 2 && rand(x, 42, z) < 0.03 + 0.09 * Noise.smooth(0, 0.4, grove) && c.ceil - c.floor > 9) {
			int length = 2 + (int) (rand(x, 43, z) * Math.min(9, c.ceil - c.floor - 7));
			for (int k = 1; k <= length; k++) {
				boolean berries = rand(x, 44 + k, z) < 0.4;
				set(x, c.ceil - k, z, (k == length ? Blocks.CAVE_VINES : Blocks.CAVE_VINES_PLANT).defaultBlockState().setValue(CaveVines.BERRIES, berries));
			}
		}
	}

	private void chest(int x, int y, int z, String table) {
		if (!inside(x, z)) {
			return;
		}
		BlockPos at = new BlockPos(x, y, z);
		BlockState state = Blocks.CHEST.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, y <= LEVEL);
		if (!get(x, y - 1, z).isSolidRender(chunk, at.below())) {
			set(x, y - 1, z, Blocks.DARK_PRISMARINE);
		}
		chunk.setBlockState(at, state, false);
		clear(x, y + 1, z);
		ChestBlockEntity chest = new ChestBlockEntity(at, state);
		chest.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, LostWorld.id("chests/" + table)), Noise.hash(seed, x, y, z));
		chunk.setBlockEntity(chest);
	}

	// ---- smokers -----------------------------------------------------------------------------------------------

	private void smokers() {
		Place field = shape.field(minX + 8.0, minZ + 8.0);
		if (far(field.x(), field.z(), DeepShape.FIELD_RADIUS + 12)) {
			return;
		}
		int cell = 19;
		for (int cx = Math.floorDiv(minX - 9, cell); cx <= Math.floorDiv(minX + 25, cell); cx++) {
			for (int cz = Math.floorDiv(minZ - 9, cell); cz <= Math.floorDiv(minZ + 25, cell); cz++) {
				int x = cx * cell + (int) (rand(cx, 50, cz) * cell);
				int z = cz * cell + (int) (rand(cx, 51, cz) * cell);
				double r = field.to(x, z);
				if (r > DeepShape.FIELD_RADIUS - 14 || r < 17 || far(x, z, 9) || rand(cx, 52, cz) < 0.16) {
					continue;
				}
				double near = 1 - r / DeepShape.FIELD_RADIUS;
				chimney(x, z, 7 + (int) (rand(cx, 53, cz) * (12 + 26 * near)), 1.6 + 1.7 * rand(cx, 54, cz) + near);
				if (rand(cx, 55, cz) < 0.4) {
					chimney(x + 5, z + (rand(cx, 56, cz) < 0.5 ? 3 : -4), 4 + (int) (rand(cx, 57, cz) * 9), 1.5);
				}
			}
		}
		// The mother of them all: three towers on one foot, and what has gathered between them.
		for (int i = 0; i < 3; i++) {
			double a = i * 2.09 + rand(field.x(), 58, field.z());
			chimney(field.x() + (int) Math.round(Math.cos(a) * 7), field.z() + (int) Math.round(Math.sin(a) * 7), 58 - i * 11, 5.4 - 0.6 * i);
		}
		int y = at(field.x(), field.z()).floor + 1;
		chest(field.x(), y, field.z(), "vent_hoard");
		if (inside(field.x(), field.z())) {
			clear(field.x(), y + 2, field.z());
		}
	}

	/** Built up by the hot water itself: a crooked stem, wider where it once ended, with ledges like shelves of fungus. */
	private void chimney(int x, int z, int tall, double wide) {
		int reach = (int) Math.ceil(wide * 1.7) + 2;
		if (far(x, z, reach)) {
			return;
		}
		int ground = at(x, z).floor;
		double bend = rand(x, 60, z) * 6.28;
		double lean = 0.05 * rand(x, 61, z) * tall;
		for (int k = -3; k <= tall; k++) {
			double t = Math.max(0, k) / (double) tall;
			double mx = x + Math.cos(bend) * lean * t * t;
			double mz = z + Math.sin(bend) * lean * t * t;
			double r = wide * (1.25 - 0.85 * t) * (1 + 0.16 * Math.sin(k * 0.8 + x)) + (k < 2 ? 0.9 : 0);
			int step = 5 + (int) (3 * rand(x, 62, z));
			boolean ledge = k > 3 && k % step == 0 && t < 0.88;
			for (int bx = (int) Math.floor(mx - r - 2); bx <= mx + r + 2; bx++) {
				for (int bz = (int) Math.floor(mz - r - 2); bz <= mz + r + 2; bz++) {
					if (!inside(bx, bz)) {
						continue;
					}
					double d = Noise.hypot(bx + 0.5 - mx, bz + 0.5 - mz);
					double side = Math.atan2(bz - mz, bx - mx);
					double shelf = ledge ? 1.5 * Math.max(0, Math.sin(side + k)) : 0;
					double rough = d + 0.5 * (rand(bx, k, bz) - 0.5);
					if (rough < r + shelf) {
						double n = rand(bx, 63 + k, bz);
						boolean core = d < Math.max(0.8, r * 0.42) && k >= tall - 1;
						set(bx, ground + k, bz, core && k == tall ? LostWorld.SMOKER : core ? Blocks.MAGMA_BLOCK : rough < r - 1.2 ? n < 0.22 ? Deep.ORICHALCUM_ORE : Blocks.BLACKSTONE
							: n < 0.045 ? Deep.ORICHALCUM_ORE : n < 0.5 ? Deep.VENT_ROCK : n < 0.6 ? Blocks.RAW_COPPER_BLOCK : n < 0.82 ? Blocks.SMOOTH_BASALT : Blocks.BLACKSTONE);
						if (shelf > 0 && rough > r && rand(bx, 64 + k, bz) < 0.4) {
							plant(bx, ground + k + 1, bz, Deep.TUBE_WORMS);
						}
					}
				}
			}
		}
	}

	// ---- ships -------------------------------------------------------------------------------------------------

	enum Ship {
		/** Low, open and narrow, a dragon at the bow. */
		LONGSHIP(15, 3.4, 3.2),
		/** Castles fore and aft and three masts. */
		GALLEON(19, 5.6, 6.4),
		/** Iron, with a funnel and a deck house. */
		STEAMER(24, 5, 6);

		final double half;
		final double beam;
		final double side;

		Ship(double half, double beam, double side) {
			this.half = half;
			this.beam = beam;
			this.side = side;
		}
	}

	private void graves() {
		Place grave = shape.grave(minX + 8.0, minZ + 8.0);
		if (far(grave.x(), grave.z(), DeepShape.GRAVE_RADIUS + 34)) {
			return;
		}
		// The flagship lies almost upright in the middle of the others.
		wreck(grave.x(), grave.z(), Ship.GALLEON, 1.75, rand(grave.x(), 70, grave.z()) * 6.28, 0.14, "flagship");
		for (int ring = 0; ring < 2; ring++) {
			int count = ring == 0 ? 6 : 9;
			for (int i = 0; i < count; i++) {
				double a = (i + 0.7 * rand(i, 71 + ring, grave.x())) * 6.28 / count;
				double r = ring == 0 ? 56 + 8 * rand(i, 73, grave.z()) : 90 + 10 * rand(i, 74, grave.z());
				int x = grave.x() + (int) Math.round(Math.cos(a) * r);
				int z = grave.z() + (int) Math.round(Math.sin(a) * r);
				double kind = rand(x, 75, z);
				Ship ship = i == 1 + ring * 3 ? Ship.STEAMER : kind < 0.42 ? Ship.LONGSHIP : kind < 0.85 ? Ship.GALLEON : Ship.STEAMER;
				double roll = (rand(x, 76, z) < 0.5 ? -1 : 1) * (0.12 + 0.75 * rand(x, 77, z));
				wreck(x, z, ship, 0.9 + 0.25 * rand(x, 78, z), rand(x, 79, z) * 6.28, roll, "ship_hoard");
			}
		}
	}

	private void wreck(int x, int z, Ship ship, double size, double turn, double roll, String table) {
		int reach = (int) Math.ceil(ship.half * size) + 3;
		if (far(x, z, reach)) {
			return;
		}
		double base = at(x, z).floor + ship.side * size * 0.5;
		double cos = Math.cos(turn);
		double sin = Math.sin(turn);
		double cr = Math.cos(roll);
		double sr = Math.sin(roll);
		int up = (int) Math.ceil(size * 25);
		boolean broken = rand(x, 80, z) < 0.55 && table.equals("ship_hoard");
		for (int bx = Math.max(minX, x - reach); bx <= Math.min(minX + 15, x + reach); bx++) {
			for (int bz = Math.max(minZ, z - reach); bz <= Math.min(minZ + 15, z + reach); bz++) {
				double dx = bx - x;
				double dz = bz - z;
				double along = (dx * cos + dz * sin) / size;
				if (Math.abs(along) > ship.half + 1.5) {
					continue;
				}
				for (int dy = -(int) (ship.side * size) - 2; dy <= up; dy++) {
					int y = (int) base + dy;
					double a = along;
					double across = (-dx * sin + dz * cos) / size;
					double h = dy / size;
					if (broken) {
						// Broken in two: the stern has slid aside and tipped back.
						if (a > -1.6 && a < 0.6) {
							continue;
						}
						if (a < 0) {
							across -= 1.8;
							h -= (a + 1) * 0.16 - 0.6;
						}
					}
					double c = across * cr + h * sr;
					double k = -across * sr + h * cr;
					Object got = hull(ship, a, k, c, size, bx, y, bz);
					if (got == null) {
						continue;
					}
					if (got == Boolean.TRUE) {
						if (y > at(bx, bz).floor - 1) {
							clear(bx, y, bz);
						}
					} else if (y < at(bx, bz).ceil - 1) {
						BlockState state = (BlockState) got;
						set(bx, y, bz, state.hasProperty(BlockStateProperties.WATERLOGGED) ? state.setValue(BlockStateProperties.WATERLOGGED, y <= LEVEL) : state);
					}
				}
			}
		}
		// What it carried lies on the low side of the hold.
		int holds = table.equals("flagship") ? 3 : ship == Ship.LONGSHIP ? 1 : 2;
		for (int i = 0; i < holds; i++) {
			double a = (i == 0 ? -0.45 : i == 1 ? 0.4 : -0.1) * ship.half;
			double shift = broken && a < 0 ? 1.8 : 0;
			double low = -ship.side * 0.5 + 1.3 / size;
			double across = -low * sr + shift;
			double h = low * cr + (broken && a < 0 ? (a + 1) * 0.16 - 0.6 : 0);
			chest((int) Math.round(x + (a * cos - across * sin) * size), (int) Math.round(base + h * size), (int) Math.round(z + (a * sin + across * cos) * size), i == 0 ? table : "ship_hoard");
		}
	}

	/** What a ship has at a place of its own: a block, TRUE for room to be cleared, null for nothing. a runs from stern to bow, h up from the middle of the hull, c across. */
	private Object hull(Ship ship, double a, double h, double c, double size, int x, int y, int z) {
		double half = ship.half;
		double side = ship.side * 0.5;
		double t = a / half;
		double thick = Math.max(0.62, 1.05 / size);
		double one = 0.52 / size;
		double rot = rand(x, y, z);
		boolean hole = Noise.at(seed + 81, x * 0.17, y * 0.17, z * 0.17) > (ship == Ship.STEAMER ? 0.42 : 0.33);
		// The sheer: ends higher than the middle.
		double rise = ship == Ship.LONGSHIP ? 1.9 * Math.pow(Math.abs(t), 3) * 2 : ship == Ship.GALLEON ? (a < -half * 0.45 ? 3.4 : a > half * 0.55 ? 1.9 : 0) : 0.9 * Math.max(0, t) * Math.max(0, t);
		double top = side + rise;
		double fine = a > 0 ? Math.pow(Math.min(1, t), ship == Ship.STEAMER ? 3.4 : 2.2) : Math.pow(Math.min(1, -t), ship == Ship.LONGSHIP ? 2.4 : 6);
		double wide = ship.beam * (1 - fine);
		double out = wide * Math.pow(Math.clamp((h + side) / (side * 1.3), 0.0, 1.0), ship == Ship.STEAMER ? 0.25 : 0.55);
		BlockState wood = (rot < 0.55 ? Deep.WRECK_PLANKS : rot < 0.75 ? Blocks.DARK_OAK_PLANKS : rot < 0.9 ? Blocks.SPRUCE_PLANKS : Blocks.MOSS_BLOCK).defaultBlockState();
		BlockState iron = (rot < 0.5 ? Blocks.WAXED_WEATHERED_CUT_COPPER : rot < 0.62 ? Blocks.WAXED_EXPOSED_COPPER : rot < 0.86 ? Blocks.WAXED_OXIDIZED_CUT_COPPER : Blocks.RAW_IRON_BLOCK).defaultBlockState();
		BlockState skin = ship == Ship.STEAMER ? iron : wood;
		if (Math.abs(t) <= 1 && h >= -side - one && h <= top && Math.abs(c) <= out + one) {
			boolean shell = Math.abs(c) > out + one - thick || h < -side - one + thick || t < -1 + thick / half;
			boolean frame = Math.abs(a - Math.round(a / 3) * 3) < one && Math.abs(c) > out + one - 2 * thick;
			if (shell) {
				if (hole || rot < 0.05) {
					return frame ? Blocks.STRIPPED_DARK_OAK_WOOD.defaultBlockState() : Boolean.TRUE;
				}
				boolean trim = h > top - 2 * one;
				return trim && ship == Ship.GALLEON ? Blocks.STRIPPED_SPRUCE_WOOD.defaultBlockState() : trim && ship == Ship.STEAMER ? Blocks.WAXED_COPPER_BLOCK.defaultBlockState() : skin;
			}
			double deck = ship == Ship.LONGSHIP ? -side + 1.6 : top - 1.4;
			if (Math.abs(h - deck) < one) {
				return hole || rot < 0.16 ? Boolean.TRUE : ship == Ship.STEAMER ? iron : PLANK;
			}
			if (ship == Ship.GALLEON && size > 1.4 && Math.abs(h) < one) {
				// A second deck in the large one.
				return hole || rot < 0.2 ? Boolean.TRUE : PLANK;
			}
			return Boolean.TRUE;
		}
		if (ship == Ship.STEAMER) {
			// Deck house, bridge and funnel.
			if (a > -8 && a < 5 && Math.abs(c) < 2.9 && h > side - 1.4 && h < side + 2.6) {
				boolean wall = a < -8 + thick || a > 5 - thick || Math.abs(c) > 2.9 - thick || h > side + 2.6 - thick;
				return !wall || hole ? Boolean.TRUE : Math.abs(h - side - 0.8) < one && Math.round(a * 1.3) % 3 == 0 ? Blocks.LIGHT_GRAY_STAINED_GLASS.defaultBlockState() : iron;
			}
			double funnel = Noise.hypot(a + 2.5, c);
			if (funnel < 1.9 && h >= side + 2 && h < side + 9.5) {
				return funnel < 1.9 - thick ? Boolean.TRUE : h > side + 7 && h < side + 8.4 ? Blocks.RED_TERRACOTTA.defaultBlockState() : iron;
			}
			return mast(a, c, h, side, 9, 9, false, one);
		}
		if (ship == Ship.LONGSHIP) {
			if (Math.abs(c) < one && t > 0.93 && t < 1.06 && h > 0 && h < side + 6.4 || Math.abs(c) < one && t > 0.98 && t < 1.17 && h > side + 5 && h < side + 6.6) {
				return Blocks.STRIPPED_DARK_OAK_WOOD.defaultBlockState();
			}
			return mast(a, c, h, -side, 0, 11, true, one);
		}
		// A lantern at the stern still burns.
		if (Math.abs(c) < one && Math.abs(a + half - 1.2) < one && h > top && h < top + 2.6) {
			return h > top + 1.2 ? Deep.GHOST_LANTERN.defaultBlockState() : Blocks.DARK_OAK_FENCE.defaultBlockState();
		}
		// Bowsprit.
		if (a > half - 1 && a < half + 6 && Math.abs(c) < one && Math.abs(h - side - 1.6 - (a - half) * 0.4) < one) {
			return Blocks.STRIPPED_SPRUCE_WOOD.defaultBlockState();
		}
		Object got = mast(a, c, h, -side, 1.4, 19, true, one);
		got = got == null ? mast(a, c, h, -side, 11, 12, false, one) : got;
		return got == null ? mast(a, c, h, -side, -10.6, 14, false, one) : got;
	}

	/** A mast with yards and what is left of a sail. */
	private Object mast(double a, double c, double h, double foot, double where, double tall, boolean sail, double one) {
		double top = foot + tall;
		if (h < foot || h > top) {
			return null;
		}
		if (Math.abs(a - where) < Math.max(one, 0.5) && Math.abs(c) < Math.max(one, 0.5)) {
			return Blocks.STRIPPED_SPRUCE_WOOD.defaultBlockState();
		}
		double yard = top - 2.5;
		double low = top - 8.5;
		if (Math.abs(a - where - 0.8) < one) {
			if ((Math.abs(h - yard) < one || tall > 13 && Math.abs(h - low) < one) && Math.abs(c) < 6) {
				return Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Y);
			}
			if (sail && h < yard && h > low && Math.abs(c) < 5.2 && Noise.at(seed + 82, a * 0.4 + c * 0.45, h * 0.4) > (yard - h) * 0.09 - 0.25) {
				return (Math.floorMod((int) Math.floor(c / 2), 2) == 0 ? Blocks.LIGHT_GRAY_WOOL : Blocks.GRAY_WOOL).defaultBlockState();
			}
		}
		return null;
	}

	// ---- domes -------------------------------------------------------------------------------------------------

	private void hollow() {
		Hollow hollow = shape.hollow(minX + 8.0, minZ + 8.0);
		if (hollow == null || hollow.kind() == 0 || far(hollow.x(), hollow.z(), hollow.radius() + 6)) {
			return;
		}
		int x = hollow.x();
		int z = hollow.z();
		int y = at(x, z).floor + 1;
		switch (hollow.kind()) {
			case 2 -> {
				// Great crystals lean out of the ground around the hoard.
				for (int i = 0; i < 7; i++) {
					double a = i * 0.9 + rand(x, 90 + i, z);
					double r = 5 + 4 * rand(x, 97 + i, z);
					double long1 = 4 + 5 * rand(x, 104 + i, z);
					double px = x + Math.cos(a) * r;
					double pz = z + Math.sin(a) * r;
					double foot = at(px, pz).floor;
					for (double t = 0; t < long1; t += 0.4) {
						double w = 1.2 * (1 - t / long1) + 0.4;
						double cx = px + Math.cos(a) * t * 0.45;
						double cz = pz + Math.sin(a) * t * 0.45;
						for (int bx = (int) Math.floor(cx - w); bx <= cx + w; bx++) {
							for (int bz = (int) Math.floor(cz - w); bz <= cz + w; bz++) {
								if (Noise.hypot(bx + 0.5 - cx, bz + 0.5 - cz) < w) {
									set(bx, (int) (foot + t), bz, i % 3 == 0 ? Blocks.CALCITE : Blocks.AMETHYST_BLOCK);
								}
							}
						}
					}
				}
				chest(x, y, z, "hollow_cache");
			}
			case 3 -> new Camp(chunk, seed, x, y, z, Direction.from2DDataValue((int) (rand(x, 220, z) * 4)), Camp.Style.CASTAWAY).pitch("hollow_camp");
			default -> {
				// One great tree of light.
				for (int k = 0; k < 9; k++) {
					set(x + (k > 5 ? 1 : 0), y - 1 + k, z, LostWorld.GLOWCAP_STEM);
				}
				for (int bx = x - 5; bx <= x + 6; bx++) {
					for (int bz = z - 5; bz <= z + 5; bz++) {
						double d = Noise.hypot(bx - x - 0.8, bz - z);
						int top = y + 9 - (int) (d * d * 0.13);
						if (d < 5.2) {
							set(bx, top, bz, d < 1.6 ? LostWorld.GLOWCAP : LostWorld.DUSKCAP);
							if (d > 4 && rand(bx, 112, bz) < 0.5) {
								set(bx, top - 1, bz, LostWorld.GLOWCAP);
							}
						}
					}
				}
				chest(x + 3, at(x + 3, z + 1).floor + 1, z + 1, "hollow_cache");
			}
		}
	}

	// ---- the rift ----------------------------------------------------------------------------------------------

	interface Pen {
		void put(int x, int y, int z, BlockState state);
	}

	/** A ring of black stone that stands across the way from north to south, night inside it. */
	static void ring(Pen pen, int x, int y, int z, int ground) {
		for (int dx = -5; dx <= 5; dx++) {
			for (int dy = -5; dy <= 5; dy++) {
				double r = Noise.hypot(dx, dy);
				if (r < 3.7) {
					pen.put(x + dx, y + dy, z, Deep.RIFT_GATE.defaultBlockState());
				} else if (r < 5.3) {
					boolean rune = Math.abs(dx) == 5 && dy == 0 || Math.abs(dy) == 5 && dx == 0 || Math.abs(dx) == 3 && Math.abs(dy) == 3;
					for (int k = rune ? -1 : 0; k <= (rune ? 1 : 0); k++) {
						pen.put(x + dx, y + dy, z + k, (rune ? Deep.RIFT_RUNE : Deep.RIFT_STONE).defaultBlockState());
					}
				}
			}
		}
		for (int leg = -3; leg <= 3; leg += 2) {
			for (int k = y - (Math.abs(leg) == 1 ? 6 : 5); k >= ground; k--) {
				for (int w = -1; w <= 1; w++) {
					pen.put(x + leg, k, z + w, Deep.RIFT_STONE.defaultBlockState());
				}
			}
		}
	}

	private void rift() {
		Place rift = shape.rift(minX + 8.0, minZ + 8.0);
		if (rift == null || far(rift.x(), rift.z(), 60)) {
			return;
		}
		Place ring = DeepShape.ring(rift);
		int y = LEVEL - 8;
		for (int x = ring.x() - 7; x <= ring.x() + 7; x++) {
			for (int z = ring.z() - 4; z <= ring.z() + 9; z++) {
				for (int k = y - 6; inside(x, z) && k <= LEVEL; k++) {
					clear(x, k, z);
				}
			}
		}
		if (!far(ring.x(), ring.z(), 7)) {
			ring((x, k, z, state) -> set(x, k, z, state), ring.x(), y, ring.z(), at(ring.x(), ring.z()).floor - 1);
		}
		// Whoever came through first lived on the island for a while.
		int floor = at(rift.x(), rift.z()).floor + 1;
		if (!far(rift.x(), rift.z(), Camp.REACH)) {
			new Camp(chunk, seed, rift.x(), floor, rift.z(), Direction.SOUTH, Camp.Style.CASTAWAY).pitch("rift_camp");
		}
		// Lanterns show the way from the ring to the shore.
		int shore = (int) DeepShape.landing(rift).shore();
		for (int i = -1; i <= 1; i += 2) {
			int x = rift.x() + i * 3;
			int z = rift.z() + shore - 3;
			int g = at(x, z).floor;
			set(x, g + 1, z, Deep.RIFT_STONE);
			set(x, g + 2, z, Deep.RIFT_STONE);
			set(x, g + 3, z, Deep.GHOST_LANTERN.defaultBlockState());
		}
	}

	// ---- the vault ---------------------------------------------------------------------------------------------

	private void vault() {
		Place vault = shape.vault(minX + 8.0, minZ + 8.0);
		if (far(vault.x(), vault.z(), DeepShape.VAULT_RADIUS)) {
			return;
		}
		for (int i = 0; i < 3; i++) {
			Place isle = shape.isle(vault, i);
			if (far(isle.x(), isle.z(), 8)) {
				continue;
			}
			int y = at(isle.x(), isle.z()).floor + 1;
			for (int k = 0; k < 4; k++) {
				set(isle.x() + 2, y + k - 1, isle.z(), k == 3 ? Deep.GHOST_LANTERN.defaultBlockState() : Deep.RIFT_STONE.defaultBlockState());
			}
			chest(isle.x(), y, isle.z(), "vault_isle");
		}
	}
}
