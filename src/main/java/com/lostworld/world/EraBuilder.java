package com.lostworld.world;

import com.lostworld.Eras;
import com.lostworld.LostWorld;
import com.lostworld.entity.Dinosaur;
import com.lostworld.world.EraShape.Column;
import com.lostworld.world.EraShape.Hall;
import com.lostworld.world.EraShape.Land;
import com.lostworld.world.EraShape.Place;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.GrowingPlantHeadBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.SnowyDirtBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.ChunkAccess;

/** Turns an {@link EraShape} into the blocks of one chunk. Whatever is wider than a chunk is drawn by every chunk it touches and clipped to it. */
final class EraBuilder {
	private static final BlockState AIR = Blocks.CAVE_AIR.defaultBlockState();
	private static final BlockState BONE = Blocks.BONE_BLOCK.defaultBlockState();
	private static final BlockState SCALE = Eras.SCALE_LOG.defaultBlockState();

	private final EraShape shape;
	private final long seed;
	private final ChunkAccess chunk;
	private final int minX;
	private final int minZ;
	private final Column[] columns = new Column[256];
	private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

	EraBuilder(EraShape shape, ChunkAccess chunk) {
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
		if (inside(x, z) && y > EraShape.BOTTOM + 4 && y < EraShape.TOP - 3) {
			chunk.setBlockState(pos.set(x, y, z), state, false);
		}
	}

	private void set(int x, int y, int z, Block block) {
		set(x, y, z, block.defaultBlockState());
	}

	private BlockState get(int x, int y, int z) {
		return chunk.getBlockState(pos.set(x, y, z));
	}

	/** Only where nothing stands yet. */
	private void fill(int x, int y, int z, BlockState state) {
		if (inside(x, z) && get(x, y, z).canBeReplaced()) {
			set(x, y, z, state);
		}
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

	private void ball(double cx, double cy, double cz, double r, double flat, BlockState state, boolean gentle) {
		for (int x = (int) Math.floor(cx - r); x <= cx + r; x++) {
			for (int z = (int) Math.floor(cz - r); z <= cz + r; z++) {
				if (!inside(x, z)) {
					continue;
				}
				for (int y = (int) Math.floor(cy - r * flat); y <= cy + r * flat; y++) {
					double dy = (y + 0.5 - cy) / flat;
					if ((x + 0.5 - cx) * (x + 0.5 - cx) + dy * dy + (z + 0.5 - cz) * (z + 0.5 - cz) <= r * r) {
						if (gentle) {
							fill(x, y, z, state);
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
			boolean open = c.open();
			for (int y = EraShape.BOTTOM; y <= EraShape.TOP; y++) {
				BlockState state;
				if (y < EraShape.BOTTOM + 1 + (int) (3 * rand(x, y, z)) || y > EraShape.TOP - 2) {
					state = Blocks.BEDROCK.defaultBlockState();
				} else if (!open || y < c.floor - 4 || y > c.ceil + 4) {
					state = stone(x, y, z, c);
				} else if (y <= c.floor) {
					state = c.land == Land.TUNNEL ? paved(x, y, z, c) : c.ice ? cold(x, y, z, c) : swamp(x, y, z, c);
				} else if (y >= c.ceil) {
					state = roof(x, y, z, c);
				} else if (c.land != Land.TUNNEL && y <= c.hall.level()) {
					state = c.ice && y == c.hall.level() && Noise.at(c.hall.seed + 50, x / 9.0, z / 9.0) < 0.42 ? Blocks.ICE.defaultBlockState() : Blocks.WATER.defaultBlockState();
				} else {
					state = AIR;
				}
				chunk.setBlockState(pos.set(x, y, z), state, false);
			}
		}
		net.minecraft.world.level.levelgen.Heightmap.primeHeightmaps(chunk, java.util.EnumSet.of(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG, net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG));
	}

	private BlockState stone(int x, int y, int z, Column c) {
		boolean deep = y < 6 + 3 * Noise.at(seed + 41, x / 13.0, z / 13.0);
		double vein = Noise.at(seed + 42, x * 0.17, y * 0.17, z * 0.17);
		if (vein > 0.64) {
			double kind = Noise.rand(seed, x >> 3, y >> 3, z >> 3);
			if (!c.ice && kind < 0.6) {
				return (deep ? Blocks.DEEPSLATE_COAL_ORE : Blocks.COAL_ORE).defaultBlockState();
			}
			return (y < -24 && kind > 0.75 ? Blocks.DEEPSLATE_DIAMOND_ORE : deep ? kind > 0.5 ? LostWorld.DEEPSLATE_AMBERITE_ORE : Blocks.DEEPSLATE_IRON_ORE : kind > 0.7 ? Blocks.LAPIS_ORE : Blocks.IRON_ORE).defaultBlockState();
		}
		if (!c.ice && Math.abs(Noise.at(seed + 43, x / 60.0, z / 60.0) * 6 + c.hall.base + 11 - y) < 1.4 && Noise.at(seed + 44, x / 11.0, y / 5.0, z / 11.0) > -0.05) {
			// Seams of coal: what is left of the forests before this one.
			return Blocks.COAL_BLOCK.defaultBlockState();
		}
		double n = Noise.at(seed + 45, x * 0.05, y * 0.12, z * 0.05);
		if (deep) {
			return (n > 0.3 ? Blocks.TUFF : Blocks.DEEPSLATE).defaultBlockState();
		}
		return (c.ice ? n > 0.28 ? Blocks.ANDESITE : n < -0.34 ? Blocks.CALCITE : Blocks.STONE : n > 0.2 ? Blocks.TUFF : n < -0.32 ? Blocks.PACKED_MUD : Blocks.STONE).defaultBlockState();
	}

	private BlockState cold(int x, int y, int z, Column c) {
		int below = c.floor - y;
		double speck = rand(x, y, z);
		if (c.glacier > 0.03 && y > c.hall.base + 1) {
			double band = Noise.at(c.hall.seed + 51, x / 30.0, y / 2.6, z / 30.0);
			return (below == 0 && c.glacier > 0.9 ? Blocks.SNOW_BLOCK : band > 0.22 ? Blocks.BLUE_ICE : band < -0.36 ? LostWorld.ANCIENT_ICE : Blocks.PACKED_ICE).defaultBlockState();
		}
		if (c.floor < c.hall.level()) {
			return below > 2 ? stone(x, y, z, c) : (speck < 0.4 ? Blocks.GRAVEL : Blocks.CLAY).defaultBlockState();
		}
		if (c.d > 0.93) {
			return below == 0 && speck < 0.4 ? Blocks.SNOW_BLOCK.defaultBlockState() : stone(x, y, z, c);
		}
		double snow = Noise.at(c.hall.seed + 52, x / 24.0, z / 24.0) + 0.2 * Noise.at(c.hall.seed + 53, x / 5.0, z / 5.0);
		if (below == 0) {
			if (c.way < 2.4 + speck && c.d > 0.5) {
				return (speck < 0.5 ? Blocks.COARSE_DIRT : Blocks.GRAVEL).defaultBlockState();
			}
			return snow > 0.16 ? Blocks.SNOW_BLOCK.defaultBlockState() : snow < -0.42 ? (speck < 0.5 ? Blocks.COARSE_DIRT : Blocks.PODZOL).defaultBlockState()
				: Blocks.GRASS_BLOCK.defaultBlockState().setValue(SnowyDirtBlock.SNOWY, dusted(x, z, c));
		}
		return (snow > 0.16 && below < 2 ? Blocks.SNOW_BLOCK : speck < 0.12 ? Blocks.GRAVEL : Blocks.DIRT).defaultBlockState();
	}

	/** A thin layer of snow over the grass. */
	private boolean dusted(int x, int z, Column c) {
		return Noise.at(c.hall.seed + 52, x / 24.0, z / 24.0) + 0.2 * Noise.at(c.hall.seed + 53, x / 5.0, z / 5.0) > 0.03;
	}

	private BlockState swamp(int x, int y, int z, Column c) {
		int below = c.floor - y;
		double speck = rand(x, y, z);
		if (c.d > 0.93) {
			return below == 0 && speck < 0.5 ? Blocks.MOSS_BLOCK.defaultBlockState() : stone(x, y, z, c);
		}
		double patch = Noise.at(c.hall.seed + 54, x / 12.0, z / 12.0);
		if (below > 2) {
			return (patch > 0.3 ? Blocks.CLAY : speck < 0.2 ? Blocks.COAL_BLOCK : Blocks.MUD).defaultBlockState();
		}
		if (c.floor <= c.hall.level()) {
			return (patch > 0.35 ? Blocks.CLAY : patch < -0.4 ? Blocks.ROOTED_DIRT : Blocks.MUD).defaultBlockState();
		}
		if (c.way < 2.2 + speck && c.d > 0.5) {
			return (speck < 0.6 ? Blocks.PACKED_MUD : Blocks.COARSE_DIRT).defaultBlockState();
		}
		return below == 0 ? (patch > 0.18 ? Blocks.MOSS_BLOCK : patch < -0.3 ? Blocks.MUD : speck < 0.75 ? Blocks.PODZOL : Blocks.GRASS_BLOCK).defaultBlockState() : (speck < 0.3 ? Blocks.ROOTED_DIRT : Blocks.DIRT).defaultBlockState();
	}

	/** Slabs laid by whoever dug the tunnels, worn away in the middle of nowhere. */
	private BlockState paved(int x, int y, int z, Column c) {
		if (y == c.floor && c.d > 1.01) {
			double worn = Noise.at(seed + 46, x / 9.0, z / 9.0) + 0.35 * rand(x, 47, z);
			if (c.way < 2.6 && worn > -0.12 || arch(c) || Math.abs(c.along) < 9 && worn > -0.3) {
				return (rand(x, 48, z) < 0.24 ? Eras.TUNNEL_TILES : Eras.TUNNEL_BRICKS).defaultBlockState();
			}
			if (worn < -0.3) {
				return Blocks.GRAVEL.defaultBlockState();
			}
		}
		return stone(x, y, z, c);
	}

	/** Every so often an arch holds the tunnel up. */
	private static boolean arch(Column c) {
		return c.d > 1.03 && Math.abs(c.along) > 12 && Math.floorMod(c.along, 23) < 2;
	}

	private BlockState roof(int x, int y, int z, Column c) {
		if (c.land == Land.TUNNEL) {
			return stone(x, y, z, c);
		}
		if (c.ice) {
			// Where the sun gets through, thickest over the middle.
			double sun = Noise.at(c.hall.seed + 55, x / 27.0, z / 27.0) + 0.55 - c.d * 0.95;
			return (sun > 0.18 ? LostWorld.SUNLIT_ICE : c.d < 0.86 ? sun > -0.1 ? LostWorld.ANCIENT_ICE : Blocks.PACKED_ICE : Blocks.STONE).defaultBlockState();
		}
		return y == c.ceil && rand(x, 56, z) < 0.22 ? Blocks.MOSS_BLOCK.defaultBlockState() : y == c.ceil && rand(x, 57, z) < 0.012 ? LostWorld.GLOWWORMS.defaultBlockState() : stone(x, y, z, c);
	}

	// ---- everything that stands on it --------------------------------------------------------------------------

	void furnish(ServerLevel level) {
		Hall hall = shape.hallAt(minX + 8, minZ + 8);
		tunnels();
		if (!far(hall.middle.x(), hall.middle.z(), hall.radius * 1.3)) {
			gate(hall);
			if (hall.ice) {
				icicles(hall);
				den(level, hall);
				huts(hall);
				rocks(hall);
				spruces(hall);
				frost(hall);
			} else {
				hollow(level, hall);
				if (!far(hall.huts.x(), hall.huts.z(), Camp.REACH)) {
					new Camp(chunk, seed, hall.huts.bx(), at(hall.huts.x(), hall.huts.z()).floor + 1, hall.huts.bz(), Direction.from2DDataValue((int) (rand(hall.i, 60, hall.j) * 4)), Camp.Style.JUNGLE).pitch("era_camp");
				}
				trunks(hall);
				giants(hall);
				ferns(hall);
				undergrowth();
			}
		}
	}

	private void chest(int x, int y, int z, String table) {
		if (!inside(x, z)) {
			return;
		}
		BlockPos at = new BlockPos(x, y, z);
		BlockState state = Blocks.CHEST.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.from2DDataValue((int) (rand(x, y, z) * 4)));
		chunk.setBlockState(at, state, false);
		set(x, y + 1, z, AIR);
		ChestBlockEntity chest = new ChestBlockEntity(at, state);
		chest.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, LostWorld.id("chests/" + table)), Noise.hash(seed, x, y, z));
		chunk.setBlockEntity(chest);
	}

	/** Lives here from the beginning and stays. */
	private void beast(ServerLevel level, EntityType<? extends Dinosaur> type, double x, double y, double z, boolean lord) {
		if (!inside((int) Math.floor(x), (int) Math.floor(z))) {
			return;
		}
		Dinosaur one = java.util.Objects.requireNonNull(type.create(level));
		one.moveTo(x, y, z, (float) (rand((int) x, 61, (int) z) * 360), 0);
		one.setPersistenceRequired();
		if (lord) {
			one.crown();
		}
		chunk.addEntity(one);
	}

	/** Stones in the shape of the tunnel, with a light on either side that tells which age lies ahead. */
	private void tunnels() {
		for (int i = 0; i < 256; i++) {
			Column c = columns[i];
			if (c.land != Land.TUNNEL || !c.open()) {
				continue;
			}
			int x = minX + (i >> 4);
			int z = minZ + (i & 15);
			boolean frost = c.t < 0.5 == c.fromIce;
			if (arch(c)) {
				for (int y = c.floor + 1; y < c.ceil; y++) {
					double q = c.way / (c.wide - 1.5);
					double h = (y - c.floor - 0.5) / (c.ceil - c.floor - 2.2);
					if (q * q * q + h * h * h > 1 || q > 1) {
						boolean lamp = (y == c.floor + 3 || y == c.floor + 4) && c.way < c.wide - 0.6;
						set(x, y, z, lamp ? frost ? Eras.FROST_RUNE : Eras.COAL_RUNE : rand(x, y, z) < 0.12 ? Eras.TUNNEL_RELIEF : Eras.TUNNEL_BRICKS);
					}
				}
			} else if (Math.abs(c.along) < 12) {
				room(x, z, c);
			} else if (rand(x, 62, z) < 0.035) {
				set(x, c.floor + 1, z, rand(x, 63, z) < 0.5 ? Blocks.STONE_BUTTON.defaultBlockState().setValue(BlockStateProperties.ATTACH_FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR) : Blocks.CAVE_AIR.defaultBlockState());
			} else if (rand(x, 64, z) < 0.05 && c.way > 2) {
				hang(x, c.ceil - 1, z, 1 + (int) (rand(x, 65, z) * 2));
			}
		}
	}

	private void hang(int x, int y, int z, int length) {
		for (int k = 0; k < length; k++) {
			set(x, y - k, z, Blocks.POINTED_DRIPSTONE.defaultBlockState().setValue(BlockStateProperties.VERTICAL_DIRECTION, Direction.DOWN)
				.setValue(BlockStateProperties.DRIPSTONE_THICKNESS, k == length - 1 ? net.minecraft.world.level.block.state.properties.DripstoneThickness.TIP : net.minecraft.world.level.block.state.properties.DripstoneThickness.FRUSTUM));
		}
	}

	/** Halfway between two ages: a pillar with the beasts of both, a lamp of amber and what somebody left. */
	private void room(int x, int z, Column c) {
		int s = c.along;
		if (Math.abs(s) < 2 && c.way < 1.6) {
			boolean core = s == 0 && c.way < 0.6;
			for (int y = c.floor + 1; y < c.ceil + 1; y++) {
				int up = y - c.floor;
				set(x, y, z, core ? Eras.TUNNEL_BRICKS : up == 2 || up == 3 ? Eras.TUNNEL_RELIEF : up == 5 ? s < 0 == c.fromIce ? Eras.FROST_RUNE : Eras.COAL_RUNE : Eras.TUNNEL_BRICKS);
			}
			return;
		}
		if (c.way > c.wide - 2.2 && Math.floorMod(s, 5) == 0) {
			for (int y = c.floor + 1; y < Math.min(c.ceil, c.floor + 5); y++) {
				set(x, y, z, y == c.floor + 4 ? Eras.AMBER_LAMP : Eras.TUNNEL_BRICKS);
			}
		}
		if (s == 6 && c.way >= 4 && c.way < 5 && rand(c.hall.i, 66, c.hall.j) < 0.8) {
			chest(x, c.floor + 1, z, "tunnel_cache");
		}
	}

	/** The way back up: an arch on a round floor. */
	private void gate(Hall hall) {
		if (far(hall.gate.x(), hall.gate.z(), 8)) {
			return;
		}
		int gx = hall.gate.bx();
		int gz = hall.gate.bz();
		int y = hall.base + 1;
		for (int dx = -6; dx <= 6; dx++) {
			for (int dz = -6; dz <= 6; dz++) {
				double r = Noise.hypot(dx, dz);
				if (r < 6.3) {
					set(gx + dx, y, gz + dz, r > 5.2 || (dx * 3 + dz * 5 & 7) == 0 ? Eras.TUNNEL_TILES : Eras.TUNNEL_BRICKS);
					for (int k = 1; k < 9; k++) {
						set(gx + dx, y + k, gz + dz, AIR);
					}
				}
			}
		}
		portal(this::set, gx, y + 1, gz, true);
		for (int side = -1; side <= 1; side += 2) {
			for (int end = -1; end <= 1; end += 2) {
				for (int k = 1; k < 4; k++) {
					set(gx + side * 4, y + k, gz + end * 4, k == 3 ? Eras.AMBER_LAMP : Eras.TUNNEL_BRICKS);
				}
			}
		}
	}

	interface Pen {
		void put(int x, int y, int z, BlockState state);
	}

	/** An opening three wide and four high in a frame of old stones, across the x axis or the z axis. */
	static void portal(Pen pen, int x, int y, int z, boolean alongX) {
		for (int a = -3; a <= 3; a++) {
			for (int k = 0; k < 7; k++) {
				int side = Math.abs(a);
				BlockState state;
				if (side < 2 && k < 4) {
					state = Eras.GATE.defaultBlockState();
				} else if (side == 3 && k > 4 || side == 2 && k > 5) {
					continue;
				} else {
					state = (side == 2 && k == 2 ? a < 0 ? Eras.FROST_RUNE : Eras.COAL_RUNE : side == 0 && k == 5 ? Eras.AMBER_LAMP : side == 3 && k > 0 && k < 4 || side == 1 && k == 5 ? Eras.TUNNEL_RELIEF : Eras.TUNNEL_BRICKS).defaultBlockState();
				}
				pen.put(x + (alongX ? a : 0), y + k, z + (alongX ? 0 : a), state);
			}
		}
	}

	// ---- age of ice --------------------------------------------------------------------------------------------

	private interface Spot {
		void at(int x, int z, int cx, int cz);
	}

	/** One jittered point in each square of a grid, wherever it may reach into this chunk. */
	private void scatter(int size, int reach, int salt, Spot spot) {
		for (int cx = Math.floorDiv(minX - reach, size); cx <= Math.floorDiv(minX + 16 + reach, size); cx++) {
			for (int cz = Math.floorDiv(minZ - reach, size); cz <= Math.floorDiv(minZ + 16 + reach, size); cz++) {
				int x = cx * size + (int) (rand(cx, salt, cz) * size);
				int z = cz * size + (int) (rand(cx, salt + 1, cz) * size);
				if (!far(x, z, reach)) {
					spot.at(x, z, cx, cz);
				}
			}
		}
	}

	/** Room for something this wide, away from the gate, the huts, the special place and the paths. */
	private boolean room(Hall hall, Column c, int x, int z, double wide) {
		return c.hall == hall && c.land != Land.TUNNEL && c.d < 0.9 && hall.gate.to(x, z) > 9 + wide && hall.huts.to(x, z) > 14 + wide && hall.den.to(x, z) > (hall.ice ? 15 : 13) + wide && !(c.way < 4 + wide && c.d > 0.4);
	}

	private void icicles(Hall hall) {
		scatter(11, 4, 70, (x, z, cx, cz) -> {
			Column c = at(x, z);
			if (c.land != Land.STEPPE || c.d > 0.93 || rand(cx, 72, cz) > 0.55) {
				return;
			}
			double wide = 1 + 2.4 * rand(cx, 73, cz);
			int length = (int) (3 + 4.4 * wide * (0.6 + rand(cx, 74, cz)));
			length = Math.min(length, (c.ceil - c.floor) / 2);
			for (int k = -3; k < length; k++) {
				double r = wide * (1 - Math.max(0, k) / (double) length);
				ball(x + 0.5, c.ceil - k, z + 0.5, Math.max(0.55, r), 0.6, (k * 5 + cx & 3) == 0 ? Blocks.BLUE_ICE.defaultBlockState() : Blocks.PACKED_ICE.defaultBlockState(), true);
			}
		});
	}

	private void rocks(Hall hall) {
		scatter(26, 5, 76, (x, z, cx, cz) -> {
			Column c = at(x, z);
			if (!room(hall, c, x, z, 4) || rand(cx, 78, cz) > 0.5 || c.floor < hall.level() || c.glacier > 0) {
				return;
			}
			double r = 1.4 + 2.4 * rand(cx, 79, cz);
			for (int k = 0; k < 3; k++) {
				ball(x + (rand(cx, 80 + k, cz) - 0.5) * 3, c.floor + r * 0.4, z + (rand(cz, 80 + k, cx) - 0.5) * 3, r * (1 - 0.22 * k), 0.85, (k == 1 ? Blocks.MOSSY_COBBLESTONE : k == 2 ? Blocks.COBBLESTONE : Blocks.ANDESITE).defaultBlockState(), false);
			}
		});
	}

	private void spruces(Hall hall) {
		scatter(8, 6, 84, (x, z, cx, cz) -> {
			Column c = at(x, z);
			double grove = Noise.at(hall.seed + 58, x / 34.0, z / 34.0);
			if (!room(hall, c, x, z, 3) || c.floor < hall.level() + 1 || rand(cx, 86, cz) > (c.glacier > 0 ? 0 : Noise.smooth(-0.1, 0.35, grove) * 0.85 + 0.03)) {
				return;
			}
			int tall = 8 + (int) (9 * rand(cx, 87, cz));
			int top = c.floor + tall;
			if (top > c.ceil - 3) {
				return;
			}
			BlockState leaf = Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 2);
			for (int k = 0; k <= tall - 2; k++) {
				// Tiers: each one starts wide and narrows, the lowest are the widest.
				double share = (double) k / (tall - 2);
				double r = k == 0 ? 0 : 0.6 + 3.2 * share * (0.55 + 0.45 * ((k % 3) / 2.0));
				for (int dx = -4; dx <= 4; dx++) {
					for (int dz = -4; dz <= 4; dz++) {
						if (dx * dx + dz * dz <= r * r + 0.3) {
							fill(x + dx, top + 1 - k, z + dz, leaf);
						}
					}
				}
			}
			for (int y = c.floor + 1; y <= top; y++) {
				set(x, y, z, Blocks.SPRUCE_LOG);
			}
			set(x, c.floor, z, Blocks.DIRT);
		});
	}

	/** Grass, dead shrubs and a layer of snow on whatever lies open. */
	private void frost(Hall hall) {
		for (int i = 0; i < 256; i++) {
			int x = minX + (i >> 4);
			int z = minZ + (i & 15);
			Column c = columns[i];
			if (c.land != Land.STEPPE || c.floor < hall.level()) {
				continue;
			}
			int y = Math.min(c.floor + 22, c.ceil - 2);
			while (y > c.floor && get(x, y, z).isAir()) {
				y--;
			}
			BlockState top = get(x, y, z);
			boolean snow = Block.isFaceFull(top.getCollisionShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO), Direction.UP) && !top.is(Blocks.ICE) && !top.is(Blocks.BLUE_ICE) && !top.is(Blocks.PACKED_ICE) && !top.is(Eras.TUNNEL_BRICKS) && !top.is(Eras.TUNNEL_TILES);
			double roll = rand(x, 90, z);
			if (y > c.floor && y < c.ceil - 3) {
				if (snow && top.is(Blocks.SPRUCE_LEAVES) || snow && roll < 0.7) {
					set(x, y + 1, z, Blocks.SNOW.defaultBlockState());
				}
			} else if (top.is(Blocks.GRASS_BLOCK) && !top.getValue(SnowyDirtBlock.SNOWY)) {
				if (roll < 0.34) {
					set(x, y + 1, z, Blocks.SHORT_GRASS);
				} else if (roll < 0.36) {
					set(x, y + 1, z, rand(x, 91, z) < 0.5 ? Blocks.ALLIUM : Blocks.DANDELION);
				}
			} else if (top.is(Blocks.PODZOL) || top.is(Blocks.COARSE_DIRT)) {
				if (roll < 0.05) {
					set(x, y + 1, z, Blocks.DEAD_BUSH);
				} else if (roll < 0.075) {
					set(x, y + 1, z, Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(BlockStateProperties.AGE_3, 2 + (int) (rand(x, 92, z) * 2)));
				}
			} else if (snow && (top.is(Blocks.SNOW_BLOCK) || top.is(Blocks.GRASS_BLOCK))) {
				set(x, y + 1, z, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, top.is(Blocks.SNOW_BLOCK) ? 1 + (int) (2.4 * Math.max(0, Noise.at(hall.seed + 59, x / 7.0, z / 7.0) + 0.4)) : 1));
			}
		}
	}

	/** A cave in the wall of the glacier, floor strewn with bones. */
	private void den(ServerLevel level, Hall hall) {
		if (far(hall.den.x(), hall.den.z(), 44)) {
			return;
		}
		int floor = hall.base + 1;
		double ax = Math.cos(hall.turn);
		double az = Math.sin(hall.turn);
		for (double s = 34; s >= 0; s -= 1) {
			double bend = 2.4 * Math.sin(s / 5.5);
			double r = s < 1 ? 0 : 3.9 + 0.5 * Math.sin(s) + Noise.smooth(12, 26, s) * 1.6;
			carve(hall.den.x() - ax * s - az * bend, floor, hall.den.z() - az * s + ax * bend, r, 1.3);
		}
		carve(hall.den.x(), floor, hall.den.z(), 9.5, 0.86);
		for (int k = 0; k < 46; k++) {
			double a = rand(hall.i * 50 + k, 94, hall.j) * Math.PI * 2;
			double r = 8.4 * Math.sqrt(rand(hall.i * 50 + k, 95, hall.j));
			int x = (int) Math.floor(hall.den.x() + Math.cos(a) * r);
			int z = (int) Math.floor(hall.den.z() + Math.sin(a) * r);
			if (inside(x, z) && get(x, floor + 1, z).isAir()) {
				BlockState bone = BONE.setValue(RotatedPillarBlock.AXIS, k % 2 == 0 ? Direction.Axis.X : Direction.Axis.Z);
				set(x, floor + 1, z, k % 5 == 0 ? Blocks.SKELETON_SKULL.defaultBlockState().setValue(BlockStateProperties.ROTATION_16, k % 16) : k % 3 == 0 ? Blocks.BROWN_CARPET.defaultBlockState() : bone);
			}
		}
		// Ribs of a mammoth, half in the ice.
		for (int k = -2; k <= 2; k++) {
			for (double q = 0; q < 1; q += 0.06) {
				double w = 6.4 * Math.sin(q * Math.PI * 0.62);
				for (int side = -1; side <= 1; side += 2) {
					double px = hall.den.x() + ax * k * 2.6 - az * side * w;
					double pz = hall.den.z() + az * k * 2.6 + ax * side * w;
					set((int) Math.floor(px), floor + 1 + (int) (6.4 * (1 - q)), (int) Math.floor(pz), BONE);
				}
			}
		}
		chest((int) Math.floor(hall.den.x() + ax * 6.5), floor + 1, (int) Math.floor(hall.den.z() + az * 6.5), "lion_den");
		beast(level, Eras.CAVE_LION, hall.den.x() + 0.5, floor + 1, hall.den.z() + 0.5, true);
		beast(level, Eras.CAVE_LION, hall.den.x() + 0.5 - az * 4, floor + 1, hall.den.z() + 0.5 + ax * 4, false);
		beast(level, Eras.CAVE_LION, hall.den.x() + 0.5 - ax * 8, floor + 1, hall.den.z() + 0.5 - az * 8, false);
	}

	/** Cuts a room with a level floor into the ice, never above the glacier. */
	private void carve(double cx, int floor, double cz, double r, double flat) {
		for (int x = (int) Math.floor(cx - r); x <= cx + r; x++) {
			for (int z = (int) Math.floor(cz - r); z <= cz + r; z++) {
				if (!inside(x, z)) {
					continue;
				}
				for (int y = floor; y <= floor + r * flat + 1; y++) {
					double dy = (y - floor) / flat;
					if ((x + 0.5 - cx) * (x + 0.5 - cx) + dy * dy + (z + 0.5 - cz) * (z + 0.5 - cz) <= r * r) {
						set(x, y, z, y == floor ? rand(x, 96, z) < 0.4 ? Blocks.PACKED_ICE.defaultBlockState() : Blocks.SNOW_BLOCK.defaultBlockState() : AIR);
					}
				}
			}
		}
	}

	/** Four houses of mammoth bones and hides around a fire. */
	private void huts(Hall hall) {
		if (far(hall.huts.x(), hall.huts.z(), 20)) {
			return;
		}
		int y = hall.base + 1;
		int hx = hall.huts.bx();
		int hz = hall.huts.bz();
		for (int dx = -5; dx <= 5; dx++) {
			for (int dz = -5; dz <= 5; dz++) {
				if (dx * dx + dz * dz < 28) {
					set(hx + dx, y, hz + dz, rand(hx + dx, 97, hz + dz) < 0.5 ? Blocks.COARSE_DIRT : Blocks.PACKED_MUD);
				}
			}
		}
		set(hx, y + 1, hz, Blocks.CAMPFIRE);
		for (int k = 0; k < 4; k++) {
			double a = Math.PI / 4 + k * Math.PI / 2;
			hut(hall, k, hx + (int) Math.round(Math.cos(a) * 11), y, hz + (int) Math.round(Math.sin(a) * 11));
			double b = k * Math.PI / 2 + 0.3;
			int sx = hx + (int) Math.round(Math.cos(b) * 3.4);
			int sz = hz + (int) Math.round(Math.sin(b) * 3.4);
			set(sx, y + 1, sz, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, k % 2 == 0 ? Direction.Axis.Z : Direction.Axis.X));
		}
		// Meat drying on a rack.
		for (int k = -2; k <= 2; k++) {
			set(hx + 6, y + 3, hz + k, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
			if (Math.abs(k) == 2) {
				set(hx + 6, y + 1, hz + k, Blocks.SPRUCE_FENCE);
				set(hx + 6, y + 2, hz + k, Blocks.SPRUCE_FENCE);
			} else {
				set(hx + 6, y + 2, hz + k, Blocks.RED_WOOL);
			}
		}
	}

	private void hut(Hall hall, int k, int x, int y, int z) {
		if (far(x, z, 6)) {
			return;
		}
		double open = Math.atan2(hall.huts.bz() - z, hall.huts.bx() - x);
		for (int dx = -5; dx <= 5; dx++) {
			for (int dz = -5; dz <= 5; dz++) {
				for (int h = 0; h <= 5; h++) {
					double r = Math.sqrt(dx * dx + dz * dz + h * h * 0.98);
					double a = Math.atan2(dz, dx);
					double off = Math.abs(Math.atan2(Math.sin(a - open), Math.cos(a - open)));
					double flat = Noise.hypot(dx, dz);
					if (r > 4.6) {
						continue;
					}
					if (h == 0) {
						set(x + dx, y, z + dz, Blocks.PACKED_MUD);
					} else if (r > 3.6) {
						boolean door = off * flat < 1.2 && h < 3;
						boolean rib = Math.abs(a / (Math.PI / 4) - Math.round(a / (Math.PI / 4))) < 0.17;
						set(x + dx, y + h, z + dz, door ? AIR : h == 1 && !rib ? (rand(x + dx, h, z + dz) < 0.3 ? BONE : Blocks.MUDDY_MANGROVE_ROOTS.defaultBlockState()) : rib || h > 3 && flat < 1.2 ? BONE : rand(x + dx, h, z + dz) < 0.3 ? Blocks.TERRACOTTA.defaultBlockState() : Blocks.BROWN_WOOL.defaultBlockState());
					} else {
						set(x + dx, y + h, z + dz, h == 1 && (dx + dz & 1) == 0 && flat < 2.4 ? Blocks.BROWN_CARPET.defaultBlockState() : AIR);
					}
				}
			}
		}
		// Two tusks over the door.
		for (int side = -1; side <= 1; side += 2) {
			for (double q = 0; q < 1; q += 0.1) {
				double out = 4.6 + 1.3 * Math.sin(q * Math.PI);
				double across = side * (2.2 - 2 * q * q);
				set((int) Math.floor(x + 0.5 + Math.cos(open) * out - Math.sin(open) * across), y + 1 + (int) (q * 4), (int) Math.floor(z + 0.5 + Math.sin(open) * out + Math.cos(open) * across), BONE);
			}
		}
		int bx = x - (int) Math.round(Math.cos(open) * 2.3);
		int bz = z - (int) Math.round(Math.sin(open) * 2.3);
		if (k == 0 || k == 2) {
			chest(bx, y + 1, bz, "mammoth_hut");
		} else {
			set(bx, y + 1, bz, k == 1 ? Blocks.CRAFTING_TABLE : Blocks.CARTOGRAPHY_TABLE);
		}
		set(x, y + 3, z, Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true));
	}

	// ---- age of coal -------------------------------------------------------------------------------------------

	/** Trees like nothing alive: a bare pole with a skin of diamonds, forked only at the very top. */
	private void giants(Hall hall) {
		scatter(12, 9, 100, (x, z, cx, cz) -> {
			Column c = at(x, z);
			if (!room(hall, c, x, z, 4) || c.floor < hall.level() - 1 || rand(cx, 102, cz) > 0.72) {
				return;
			}
			int tall = 17 + (int) (17 * rand(cx, 103, cz));
			int top = Math.min(c.floor + tall, c.ceil - 7);
			if (top < c.floor + 12) {
				return;
			}
			int foot = Integer.MAX_VALUE;
			for (int k = 0; k < 4; k++) {
				foot = Math.min(foot, at(x + (k & 1), z + (k >> 1)).floor);
			}
			for (int y = foot; y <= top; y++) {
				for (int k = 0; k < 4; k++) {
					set(x + (k & 1), y, z + (k >> 1), rand(x + k, y, z) < 0.012 && y > c.floor + 2 ? Eras.AMBER_BLOCK.defaultBlockState() : SCALE);
				}
			}
			for (int k = 0; k < 8; k++) {
				// Roots like the feet of a tent.
				double a = k * Math.PI / 4 + 0.4;
				for (double r = 1.2; r < 3.4; r += 0.6) {
					int rx = (int) Math.floor(x + 1 + Math.cos(a) * r);
					int rz = (int) Math.floor(z + 1 + Math.sin(a) * r);
					int ground = at(rx, rz).floor;
					for (int y = ground; y <= c.floor + 2.4 - r; y++) {
						set(rx, y, rz, SCALE);
					}
				}
			}
			int forks = 3 + (int) (3 * rand(cx, 104, cz));
			for (int f = 0; f < forks; f++) {
				double a = (f + rand(cx, 105, cz)) * Math.PI * 2 / forks;
				double reach = 3 + 2.6 * rand(cx + f, 106, cz);
				double rise = 2.5 + 2.5 * rand(cx + f, 107, cz);
				for (double q = 0; q <= 1; q += 0.12) {
					set((int) Math.floor(x + 1 + Math.cos(a) * reach * q), (int) Math.floor(top + rise * q), (int) Math.floor(z + 1 + Math.sin(a) * reach * q), SCALE);
				}
				tuft(x + 1 + Math.cos(a) * reach, top + rise, z + 1 + Math.sin(a) * reach, 2.5 + 0.9 * rand(cx + f, 108, cz));
			}
			tuft(x + 1, top + 2.6, z + 1, 2.4);
		});
	}

	private void tuft(double x, double y, double z, double r) {
		ball(x, y + 0.6, z, r, 0.72, Eras.SCALE_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 3), true);
		for (int k = 0; k < 7; k++) {
			// Long needles hang over the edge.
			double a = k * Math.PI * 2 / 7 + x;
			int lx = (int) Math.floor(x + Math.cos(a) * r * 0.92);
			int lz = (int) Math.floor(z + Math.sin(a) * r * 0.92);
			for (int h = 0; h < 2 + (k & 1); h++) {
				fill(lx, (int) Math.floor(y) - h, lz, Eras.SCALE_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 4));
			}
		}
	}

	private void ferns(Hall hall) {
		scatter(9, 6, 110, (x, z, cx, cz) -> {
			Column c = at(x, z);
			if (!room(hall, c, x, z, 3) || c.floor < hall.level() || rand(cx, 112, cz) > 0.5) {
				return;
			}
			int tall = 4 + (int) (6 * rand(cx, 113, cz));
			for (int k = 1; k <= tall; k++) {
				fill(x, c.floor + k, z, LostWorld.FERN_TRUNK.defaultBlockState());
			}
			BlockState frond = LostWorld.FERN_FRONDS.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
			int top = c.floor + tall + 1;
			fill(x, top, z, frond);
			for (int k = 0; k < 8; k++) {
				double a = k * Math.PI / 4 + rand(cx, 114, cz);
				double reach = 3.2 + 1.4 * rand(cx + k, 115, cz);
				for (double r = 0.8; r < reach; r += 0.5) {
					double sag = 0.9 * Math.sin(r / reach * Math.PI * 0.55) - 2.6 * Math.pow(r / reach, 3);
					fill((int) Math.floor(x + 0.5 + Math.cos(a) * r), (int) Math.floor(top + sag), (int) Math.floor(z + 0.5 + Math.sin(a) * r), frond);
				}
			}
		});
	}

	/** Fallen giants, hollow inside: the roads of the millipedes. */
	private void trunks(Hall hall) {
		scatter(54, 17, 120, (x, z, cx, cz) -> {
			Column c = at(x, z);
			if (!room(hall, c, x, z, 8) || rand(cx, 122, cz) > 0.8 || c.d > 0.8) {
				return;
			}
			double turn = rand(cx, 123, cz) * Math.PI;
			double ax = Math.cos(turn);
			double az = Math.sin(turn);
			double half = 9 + 6 * rand(cx, 124, cz);
			double wide = 2.7 + 0.8 * rand(cx, 125, cz);
			double y = Math.max(c.floor, hall.level()) + wide * 0.62;
			Direction.Axis axis = Math.abs(ax) > Math.abs(az) ? Direction.Axis.X : Direction.Axis.Z;
			for (int bx = (int) (x - half - 4); bx <= x + half + 4; bx++) {
				for (int bz = (int) (z - half - 4); bz <= z + half + 4; bz++) {
					if (!inside(bx, bz)) {
						continue;
					}
					double s = (bx + 0.5 - x) * ax + (bz + 0.5 - z) * az;
					double off = -(bx + 0.5 - x) * az + (bz + 0.5 - z) * ax;
					if (Math.abs(s) > half + 1.6 * Noise.at(hall.seed + 60, off, y)) {
						continue;
					}
					for (int by = (int) (y - wide - 1); by <= y + wide + 1; by++) {
						double r = Noise.hypot(off, by + 0.5 - y);
						if (r > wide) {
							continue;
						}
						if (r > wide - 1.15) {
							if (Noise.at(hall.seed + 61, bx / 3.0, by / 3.0, bz / 3.0) < 0.5 || by < y) {
								set(bx, by, bz, SCALE.setValue(RotatedPillarBlock.AXIS, axis));
							}
							if (by + 0.5 > y + wide - 1.4) {
								fill(bx, by + 1, bz, rand(bx, 126, bz) < 0.6 ? Blocks.MOSS_CARPET.defaultBlockState() : AIR);
							}
						} else {
							set(bx, by, bz, by + 0.5 < y - wide + 2 ? Blocks.PODZOL.defaultBlockState() : AIR);
						}
					}
				}
			}
		});
	}

	/** The stump of the greatest tree of all. Something with very many legs has moved in. */
	private void hollow(ServerLevel level, Hall hall) {
		if (far(hall.den.x(), hall.den.z(), 13)) {
			return;
		}
		int floor = hall.base + 1;
		double open = Math.atan2(hall.middle.z() - hall.den.z(), hall.middle.x() - hall.den.x());
		for (int dx = -12; dx <= 12; dx++) {
			for (int dz = -12; dz <= 12; dz++) {
				int x = hall.den.bx() + dx;
				int z = hall.den.bz() + dz;
				if (!inside(x, z)) {
					continue;
				}
				double r = Noise.hypot(dx, dz);
				double a = Math.atan2(dz, dx);
				double off = Math.abs(Math.atan2(Math.sin(a - open), Math.cos(a - open)));
				double flute = 0.5 * Math.sin(a * 9);
				double tall = 17 + 6 * Noise.at(hall.seed + 62, Math.cos(a) * 2, Math.sin(a) * 2) + 2 * rand((int) (a * 6), 130, hall.i);
				for (int h = 0; h < tall; h++) {
					double wide = 9.4 + flute + 2.4 * Math.exp(-h / 2.0);
					if (r > wide) {
						continue;
					}
					boolean wall = r > wide - 2.2 - 0.6 * Math.exp(-h / 2.0);
					boolean door = off * r < 2.6 - 0.12 * h * h && h > 0 && h < 5;
					if (h == 0) {
						set(x, floor, z, rand(x, 131, z) < 0.5 ? Blocks.PODZOL : Blocks.ROOTED_DIRT);
					} else if (wall && !door) {
						set(x, floor + h, z, rand(x, floor + h, z) < 0.02 ? Eras.AMBER_BLOCK.defaultBlockState() : SCALE);
					} else {
						set(x, floor + h, z, AIR);
					}
				}
			}
		}
		for (int k = 0; k < 24; k++) {
			double a = rand(hall.i * 40 + k, 132, hall.j) * Math.PI * 2;
			double r = 6.2 * Math.sqrt(rand(hall.i * 40 + k, 133, hall.j));
			int x = (int) Math.floor(hall.den.x() + Math.cos(a) * r);
			int z = (int) Math.floor(hall.den.z() + Math.sin(a) * r);
			if (Noise.hypot(x - hall.den.x(), z - hall.den.z()) > 2.5) {
				set(x, floor + 1, z, k % 6 == 0 ? Eras.AMBER_BLOCK.defaultBlockState() : k % 3 == 0 ? Blocks.BROWN_MUSHROOM.defaultBlockState() : Blocks.MOSS_CARPET.defaultBlockState());
			}
		}
		chest((int) Math.floor(hall.den.x() - Math.cos(open) * 5), floor + 1, (int) Math.floor(hall.den.z() - Math.sin(open) * 5), "great_hollow");
		beast(level, Eras.ARTHROPLEURA, hall.den.x() + 0.5, floor + 1, hall.den.z() + 0.5, true);
		beast(level, Eras.ARTHROPLEURA, hall.den.x() + 0.5 + Math.cos(open) * 12, floor + 1, hall.den.z() + 0.5 + Math.sin(open) * 12, false);
	}

	private void undergrowth() {
		for (int i = 0; i < 256; i++) {
			int x = minX + (i >> 4);
			int z = minZ + (i & 15);
			Column c = columns[i];
			if (c.land != Land.COAL_FOREST || c.d > 0.94 || c.hall.den.to(x, z) < 11 || c.hall.huts.to(x, z) < Camp.REACH - 1) {
				continue;
			}
			int y = c.floor + 1;
			int water = c.hall.level();
			double roll = rand(x, 140, z);
			double thick = Noise.at(c.hall.seed + 63, x / 10.0, z / 10.0);
			if (roll > 0.993 && get(x, c.ceil - 1, z).isAir()) {
				int length = 3 + (int) (rand(x, 141, z) * 14);
				for (int k = 0; k < length; k++) {
					BlockState vine = k == length - 1 ? Blocks.CAVE_VINES.defaultBlockState().setValue(GrowingPlantHeadBlock.AGE, 25) : Blocks.CAVE_VINES_PLANT.defaultBlockState();
					fill(x, c.ceil - 1 - k, z, vine.setValue(BlockStateProperties.BERRIES, rand(x, 142 + k, z) < 0.08));
				}
			}
			if (!get(x, y, z).canBeReplaced() || get(x, c.floor, z).is(Eras.TUNNEL_BRICKS) || get(x, c.floor, z).is(Eras.TUNNEL_TILES)) {
				continue;
			}
			if (c.floor < water) {
				if (thick > 0.12 && roll < 0.3 && c.floor >= water - 2 && c.way > 3) {
					reed(x, y, z, 4 + (int) (9 * rand(x, 143, z)));
				} else if (roll < 0.36 && thick < 0 && get(x, water + 1, z).isAir()) {
					set(x, water + 1, z, Blocks.LILY_PAD);
				} else if (roll < 0.42) {
					set(x, y, z, Blocks.SEAGRASS);
				}
				continue;
			}
			if (c.way < 3 && c.d > 0.5) {
				continue;
			}
			if (thick > 0.2 && roll < 0.13) {
				reed(x, y, z, 3 + (int) (7 * rand(x, 143, z)));
			} else if (roll < 0.09) {
				if (get(x, y + 1, z).isAir()) {
					set(x, y, z, LostWorld.GIANT_FERN.defaultBlockState());
					set(x, y + 1, z, LostWorld.GIANT_FERN.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER));
				}
			} else if (roll < 0.19) {
				set(x, y, z, Blocks.FERN);
			} else if (roll < 0.27) {
				set(x, y, z, LostWorld.HORSETAIL);
			} else if (roll < 0.34) {
				set(x, y, z, Blocks.MOSS_CARPET);
			} else if (roll < 0.345) {
				set(x, y, z, LostWorld.DAWN_BLOOM);
			}
		}
	}

	/** Horsetails as tall as houses. They root in mud under shallow water, too. */
	private void reed(int x, int y, int z, int tall) {
		set(x, y - 1, z, Blocks.MUD);
		for (int k = 0; k < tall; k++) {
			if (!get(x, y + k, z).canBeReplaced()) {
				return;
			}
			set(x, y + k, z, Eras.CALAMITE.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, get(x, y + k, z).is(Blocks.WATER)));
		}
	}
}
