package com.lostworld.world;

import java.util.Random;

import com.lostworld.LostWorld;
import com.lostworld.block.SunlitIceBlock;
import com.lostworld.world.Cavern.Column;
import com.lostworld.world.Cavern.Fluid;
import com.lostworld.world.Cavern.Point;
import com.lostworld.world.Cavern.Zone;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.BigDripleafBlock;
import net.minecraft.world.level.block.BigDripleafStemBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Turns a {@link Cavern} into blocks for a single chunk. Objects wider than a chunk (trees, skeletons, the bridge)
 * are drawn by every chunk they touch and clipped to it.
 */
public final class CavernBuilder {
	private static final BlockState AIR = Blocks.CAVE_AIR.defaultBlockState();
	private static final BlockState LIGHT = Blocks.LIGHT.defaultBlockState();
	private static final BlockState STONE = Blocks.STONE.defaultBlockState();
	private static final BlockState DEEPSLATE = Blocks.DEEPSLATE.defaultBlockState();
	private static final int DEEPEST_ROOT = 22;
	private static final BlockState WATER = Blocks.WATER.defaultBlockState();
	private static final BlockState LAVA = Blocks.LAVA.defaultBlockState();
	private static final BlockState PACKED_ICE = Blocks.PACKED_ICE.defaultBlockState();
	private static final BlockState BLUE_ICE = Blocks.BLUE_ICE.defaultBlockState();
	private static final BlockState SNOW = Blocks.SNOW_BLOCK.defaultBlockState();
	private static final BlockState ICE = LostWorld.ANCIENT_ICE.defaultBlockState();
	private static final BlockState BONE = Blocks.BONE_BLOCK.defaultBlockState();
	private static final BlockState WOOD = LostWorld.ANCIENT_WOOD.defaultBlockState();
	private static final BlockState DEAD_WOOD = LostWorld.WITHERED_WOOD.defaultBlockState();
	private static final BlockState LEAVES = LostWorld.ANCIENT_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
	private static final BlockState FERN_LEAVES = LostWorld.FERN_FRONDS.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
	/** One sheet of light above the undergrowth and one above the treetops. */
	private static final int LIGHT_HEIGHT = 5;
	private static final int CANOPY_LIGHT_HEIGHT = 50;

	private final Cavern cavern;
	private final ChunkAccess chunk;
	private final WorldGenRegion region;
	private final int minX;
	private final int minZ;
	private final Column[] columns = new Column[256];
	private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

	private final LavaBuilder lava;
	private final GlacierBuilder glacier;

	private CavernBuilder(Cavern cavern, ChunkAccess chunk, WorldGenRegion region) {
		this.cavern = cavern;
		this.chunk = chunk;
		this.region = region;
		this.minX = chunk.getPos().getMinBlockX();
		this.minZ = chunk.getPos().getMinBlockZ();
		this.lava = new LavaBuilder(this, cavern);
		this.glacier = new GlacierBuilder(this, cavern);
	}

	public static void build(ChunkGenerator generator, ChunkAccess chunk, WorldGenRegion region) {
		CavernLocator locator = ((CavernHost) generator.getBiomeSource()).lostworld$getLocator();
		if (locator == null || !((CavernChunk) chunk).lostworld$begin()) {
			return;
		}
		Cavern cavern = locator.near(chunk.getPos().getMiddleBlockX(), chunk.getPos().getMiddleBlockZ(), 32);
		if (cavern != null) {
			locator.writeBiomes(chunk);
			new CavernBuilder(cavern, chunk, region).run();
		}
	}

	private void run() {
		boolean any = false;
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				Column c = cavern.column(minX + x, minZ + z);
				columns[x << 4 | z] = c;
				any |= c.d < 1.07 || c.shaftDist < 24;
			}
		}
		if (!any) {
			return;
		}
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				terrain(minX + x, minZ + z, columns[x << 4 | z]);
			}
		}
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				Column c = columns[x << 4 | z];
				if (c.shaftDist < 24) {
					shaft(minX + x, minZ + z, c);
				}
			}
		}
		skyWindow();
		lava.run();
		landmarks();
		hotSprings();
		trees();
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				undergrowth(minX + x, minZ + z, columns[x << 4 | z]);
				dread(minX + x, minZ + z, columns[x << 4 | z]);
			}
		}
		maze();
		arena();
		camps();
		glacierGate();
		glacier.run();
		gateCamps();
		animals();
		glacier.herds();
		// Comes last, so that everything below is laid out as it always was.
		SkyBuilder.paint(new Tier(), SkyShape.of(cavern), chunk.getPos());
	}

	/** This chunk, for the islands under the dome. */
	private final class Tier implements SkyBuilder.Canvas {
		@Override
		public boolean inside(int x, int z) {
			return CavernBuilder.this.inside(x, z);
		}

		@Override
		public BlockState get(BlockPos at) {
			return chunk.getBlockState(at);
		}

		@Override
		public void set(BlockPos at, BlockState state) {
			chunk.setBlockState(at, state, false);
		}

		@Override
		public void chest(BlockPos at, String table) {
			CavernBuilder.this.chest(at.getX(), at.getY(), at.getZ(), table);
		}

		@Override
		public void add(EntityType<? extends Mob> type, net.minecraft.world.phys.Vec3 at, float yaw) {
			if (inside((int) Math.floor(at.x), (int) Math.floor(at.z))) {
				Mob mob = create(type);
				mob.moveTo(at.x, at.y, at.z, yaw, 0);
				CavernBuilder.this.add(mob);
			}
		}
	}

	// ---- block access ------------------------------------------------------------------------------------------

	/** Block to place at a position. */
	@FunctionalInterface
	interface Material {
		BlockState at(int x, int y, int z);
	}

	@FunctionalInterface
	interface Slice {
		void at(int x, int z, Column column);
	}

	void columns(Slice action) {
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				action.at(minX + x, minZ + z, columns[x << 4 | z]);
			}
		}
	}

	int minX() {
		return minX;
	}

	int minZ() {
		return minZ;
	}

	boolean inside(int x, int z) {
		return x >= minX && x < minX + 16 && z >= minZ && z < minZ + 16;
	}

	void set(int x, int y, int z, BlockState state) {
		if (inside(x, z)) {
			chunk.setBlockState(pos.set(x, y, z), state, false);
		}
	}

	BlockState get(int x, int y, int z) {
		return chunk.getBlockState(pos.set(x, y, z));
	}

	static boolean isEmpty(BlockState state) {
		return state.isAir() || state.is(Blocks.LIGHT);
	}

	void setIfEmpty(int x, int y, int z, BlockState state) {
		if (inside(x, z) && isEmpty(get(x, y, z))) {
			set(x, y, z, state);
		}
	}

	private static BlockState rock(int y) {
		return y < 0 ? DEEPSLATE : STONE;
	}

	// ---- terrain -----------------------------------------------------------------------------------------------

	private void terrain(int x, int z, Column c) {
		if (c.d >= 1.07) {
			return;
		}
		int surface = chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x & 15, z & 15);
		if (c.d < 1 && c.roof > surface) {
			boolean bare = cavern.peak(x, z) > 2.5 + 2 * Noise.at(cavern.seed + 103, x * 0.1, z * 0.1);
			double steep = bare ? glacierSlope(x, z, c) : 0;
			for (int y = surface + 1; y <= c.roof; y++) {
				set(x, y, z, bare ? cliff(x, y, z, c.roof - y, steep) : y >= c.roof - 2 ? glacierTop(x, y, z, c, c.roof - y) : glacierCore(x, y, z));
			}
			surface = c.roof;
			if (!bare) {
				glacierDress(x, z, c);
			} else if (steep < 1.3) {
				set(x, c.roof + 1, z, Blocks.SNOW.defaultBlockState().setValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS, 1 + (int) (4 * Noise.rand(cavern.seed, x, 56, z))));
			}
		} else if (surface > 55) {
			tundra(x, z, c, surface);
		}
		int sealFrom = Math.max(-59, c.floor - 8);
		int sealTo = c.ceil + 9;
		if (c.d > 0.9 || !c.open()) {
			// Walls and rock pillars are solid all the way down; vanilla caves would hollow them out.
			sealFrom = -59;
			sealTo = Math.max(sealTo, cavern.top + 8);
		}
		sealTo = Math.min(sealTo, surface - 1);
		for (int y = sealFrom; y <= sealTo; y++) {
			BlockState old = get(x, y, z);
			if (old.isAir() || !old.getFluidState().isEmpty()) {
				set(x, y, z, rock(y));
			}
		}
		if (!c.open()) {
			// Rock faces are visible from the side, so they get the same treatment as ledges.
			if (c.d < 1.02) {
				for (int y = sealFrom + 4; y <= sealTo; y++) {
					set(x, y, z, stone(x, y, z, c));
				}
			}
			return;
		}

		double slope = slope(x, z, c);
		int ground = c.fluid == Fluid.NONE ? c.floor : Math.max(c.floor, c.fluidLevel);
		for (int y = c.floor + 1; y < c.ceil; y++) {
			BlockState state = AIR;
			if (c.fluid != Fluid.NONE && y <= c.fluidLevel) {
				state = c.fluid == Fluid.WATER ? WATER : LAVA;
			} else if (y <= c.fallTop) {
				state = c.fluid == Fluid.WATER ? WATER.setValue(LiquidBlock.LEVEL, 8) : y == c.fallTop ? LAVA : LAVA.setValue(LiquidBlock.LEVEL, 8);
			} else if (c.zone == Zone.CHASM && !c.rift && y <= Cavern.GAS_LEVEL && c.floor < Cavern.GAS_LEVEL) {
				state = LostWorld.LAUGHING_GAS.defaultBlockState();
			} else if ((y == ground + LIGHT_HEIGHT || y == ground + CANOPY_LIGHT_HEIGHT) && c.fluid != Fluid.LAVA && c.ceil - y > 3) {
				state = LIGHT;
			}
			set(x, y, z, state);
		}
		if (c.plate > c.floor) {
			for (int y = c.floor + 1; c.trunk && y < c.plate - 1; y++) {
				set(x, y, z, DEAD_WOOD);
			}
			boolean moss = Noise.at(cavern.seed + 24, x * 0.2, z * 0.2) > 0.2;
			set(x, c.plate - 1, z, STONE);
			set(x, c.plate, z, (moss ? Blocks.MOSS_BLOCK : Noise.rand(cavern.seed, x, 52, z) < 0.3 ? Blocks.ANDESITE : Blocks.STONE).defaultBlockState());
			set(x, c.plate + LIGHT_HEIGHT, z, LIGHT);
		}
		if (c.d > 0.7 && c.fluid != Fluid.LAVA) {
			ledges(x, z, c);
		}
		floor(x, z, c, slope);
		ceiling(x, z, c);
	}

	private static boolean burnt(Column c) {
		return c.zone == Zone.LAVA || c.zone == Zone.ASH || c.zone == Zone.ARENA;
	}

	/** Bare rock in the style of the land it belongs to. */
	private BlockState stone(int x, int y, int z, Column c) {
		// The two kinds of rock interlock in tongues a few blocks deep instead of meeting at a straight seam.
		double heat = c.heat + (Math.abs(c.heat) < 24 ? 16 * Noise.at(cavern.seed + 119, x * 0.07, y * 0.07, z * 0.07) + 7 * Noise.at(cavern.seed + 120, x * 0.23, y * 0.23, z * 0.23) : 0);
		return heat > 0 ? lava.rock(x, y, z) : wall(x, y, z);
	}

	/** Slope of the ice sheet, measured on the formula because the neighbours may lie in another chunk. */
	private double glacierSlope(int x, int z, Column c) {
		double here = cavern.glacier(x, z, c.d);
		return Math.max(Math.abs(cavern.glacier(x + 1, z, c.d) - here), Math.abs(cavern.glacier(x, z + 1, c.d) - here));
	}

	/** Banded ice: old snowfalls pressed into layers, with dirty streaks. */
	private BlockState glacierCore(int x, int y, int z) {
		double bend = 5 * Noise.at(cavern.seed + 96, x * 0.02, z * 0.02);
		int band = Math.floorMod((int) Math.floor(y + bend), 11);
		double n = Noise.at(cavern.seed + 25, x * 0.05, y * 0.12, z * 0.05);
		if (band == 0 && n > -0.25) {
			return Blocks.LIGHT_BLUE_CONCRETE_POWDER.defaultBlockState();
		}
		return band < 4 && n > -0.1 || n > 0.3 ? BLUE_ICE : n < -0.32 ? ICE : PACKED_ICE;
	}

	/** Rock of the peaks: layered and dark, white where snow can lie. */
	private BlockState cliff(int x, int y, int z, int below, double steep) {
		double n = Noise.at(cavern.seed + 104, x * 0.05, y * 0.1, z * 0.05);
		if (below < 2 && steep < 1.5 + 0.6 * n || below < 5 && n > 0.36) {
			return SNOW;
		}
		int band = Math.floorMod((int) (y + 7 * Noise.at(cavern.seed + 105, x * 0.025, z * 0.025) + x * 0.15), 13);
		return (band < 2 ? Blocks.CALCITE : band < 5 ? Blocks.TUFF : n > 0.15 ? Blocks.ANDESITE : n < -0.3 ? Blocks.COBBLED_DEEPSLATE : Blocks.STONE).defaultBlockState();
	}

	private BlockState glacierTop(int x, int y, int z, Column c, int below) {
		double slope = glacierSlope(x, z, c);
		if (slope > 1.1) {
			return glacierCore(x, y, z);
		}
		double wind = Noise.at(cavern.seed + 97, x * 0.045 + z * 0.02, z * 0.014);
		double moraine = Math.abs(Noise.at(cavern.seed + 98, x * 0.009, z * 0.009));
		double speck = Noise.rand(cavern.seed, x, 53, z);
		if (moraine < 0.022 + 0.012 * speck && below == 0) {
			return (speck < 0.4 ? Blocks.GRAVEL : speck < 0.7 ? Blocks.COBBLESTONE : Blocks.ANDESITE).defaultBlockState();
		}
		if (wind > 0.24 + 0.06 * speck) {
			return wind > 0.42 ? BLUE_ICE : PACKED_ICE;
		}
		return wind < -0.3 && below == 0 ? Blocks.CALCITE.defaultBlockState() : SNOW;
	}

	/** Drifts, frozen reeds of ice and glowing cracks on the open glacier. */
	private void glacierDress(int x, int z, Column c) {
		double speck = Noise.rand(cavern.seed, x, 54, z);
		double slope = glacierSlope(x, z, c);
		double vein = Math.abs(Noise.at(cavern.seed + 99, x * 0.02, z * 0.02));
		if (vein < 0.012 && slope < 1.1) {
			set(x, c.roof, z, glowing(LostWorld.SUNLIT_ICE, PACKED_ICE));
		} else if (slope < 0.7) {
			double drift = 0.5 + Noise.at(cavern.seed + 100, x * 0.07, z * 0.07);
			int layers = (int) (drift * 6);
			if (layers > 0 && get(x, c.roof, z).is(Blocks.SNOW_BLOCK)) {
				set(x, c.roof + 1, z, Blocks.SNOW.defaultBlockState().setValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS, Math.min(7, layers)));
			} else if (speck < 0.006) {
				int height = 2 + (int) (speck * 600);
				for (int k = 1; k <= height; k++) {
					set(x, c.roof + k, z, k == height ? ICE : PACKED_ICE);
				}
			}
		}
	}

	/** Where natural ground pokes through the glacier it is frozen ground, not a lawn; the edge is ragged. */
	private void tundra(int x, int z, Column c, int surface) {
		double cold = Noise.smooth(1.07, 0.96, c.d) + 0.35 * Noise.at(cavern.seed + 101, x * 0.05, z * 0.05);
		double speck = Noise.rand(cavern.seed, x, 55, z);
		if (cold < 0.25 + 0.3 * speck) {
			return;
		}
		if (!get(x, surface + 1, z).getFluidState().isEmpty()) {
			return;
		}
		double n = Noise.at(cavern.seed + 102, x * 0.06, z * 0.06);
		BlockState top = n > 0.3 ? PACKED_ICE : n < -0.35 ? Blocks.GRAVEL.defaultBlockState() : n < -0.22 ? Blocks.COARSE_DIRT.defaultBlockState() : SNOW;
		set(x, surface, z, top);
		set(x, surface - 1, z, n > 0.3 ? BLUE_ICE : SNOW);
		// Hillsides show several blocks of soil; freeze those too.
		for (int k = 2; k <= 7; k++) {
			if (get(x, surface - k, z).is(net.minecraft.tags.BlockTags.DIRT)) {
				set(x, surface - k, z, k % 4 == 0 ? Blocks.CALCITE.defaultBlockState() : k < 4 ? SNOW : PACKED_ICE);
			}
		}
		if (top == SNOW && speck < 0.8) {
			set(x, surface + 1, z, Blocks.SNOW.defaultBlockState().setValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS, 1 + (int) (speck * 4)));
		}
	}

	/** What decides about the rock shelves over one spot: the wall they grow from and how welcome they are. */
	private record Shelf(int x, int z, Column column, double[] wall, double welcome, int bottom) {
	}

	/** Null where no shelf can be. */
	private Shelf shelf(int x, int z, Column c) {
		double welcome = c.clear * Noise.smooth(14, 28, c.shaftDist);
		if (welcome < 0.05 || c.fluid == Fluid.LAVA) {
			return null;
		}
		double[] wall = cavern.nearestWall(x, z, c.d);
		if (wall[2] > 40) {
			return null;
		}
		if (wall[2] > 5) {
			// Where halves of the cavern meet, neighbours can disagree about which wall is theirs: shelves thin out there.
			double[] half = cavern.nearestWall((int) Math.floor((x + wall[0]) / 2), (int) Math.floor((z + wall[1]) / 2), -1);
			welcome *= 1 - Noise.smooth(3, 9, Noise.hypot(half[0] - wall[0], half[1] - wall[1]));
			welcome *= 1 - Noise.smooth(0.03, 0.09, Math.abs(1 - cavern.wallDistance(wall[0], wall[1])));
		}
		return welcome < 0.05 ? null : new Shelf(x, z, c, wall, welcome, Math.max(c.floor + 5, c.fallTop + 5));
	}

	private boolean isShelf(Shelf s, int y) {
		if (y <= s.bottom || y >= s.column.ceil) {
			return false;
		}
		double n = Noise.at(cavern.seed + 26, s.wall[0] * 0.03, y * 0.075, s.wall[1] * 0.03);
		double reach = 34 * Noise.smooth(0.08, 0.7, n) * s.welcome * Noise.smooth(s.bottom, s.bottom + 6, y)
			+ (n > 0.08 ? 3.5 * Noise.at(cavern.seed + 27, s.x * 0.11, y * 0.2, s.z * 0.11) : 0);
		return s.wall[2] < reach;
	}

	/**
	 * Rock shelves growing out of the walls. How far one reaches is read off the wall behind it, so it thins out towards
	 * a rounded edge, and a block is only set when the whole way back to the wall is rock as well.
	 */
	private void ledges(int x, int z, Column c) {
		Shelf shelf = shelf(x, z, c);
		if (shelf == null) {
			return;
		}
		Column[] roots = null;
		Shelf[] inner = null;
		boolean above = false;
		for (int y = c.ceil - 1; y > shelf.bottom; y--) {
			boolean solid = isShelf(shelf, y);
			if (solid && roots == null) {
				double[] wall = shelf.wall;
				int n = (int) Math.ceil(wall[2] / 2);
				roots = new Column[n];
				inner = new Shelf[n];
				for (int i = 0; i < n; i++) {
					double t = (i + 1.0) / n;
					int ax = (int) Math.floor(x + (wall[0] - x) * t);
					int az = (int) Math.floor(z + (wall[1] - z) * t);
					roots[i] = inside(ax, az) ? columns[ax - minX << 4 | az - minZ] : cavern.column(ax, az);
					inner[i] = roots[i].open() ? shelf(ax, az, roots[i]) : null;
				}
			}
			for (int i = 0; solid && i < roots.length; i++) {
				Column root = roots[i];
				if (!root.open() || y <= root.floor || y >= root.ceil) {
					// Into the rock: whatever lies behind it holds this block.
					break;
				}
				solid = inner[i] != null && isShelf(inner[i], y);
			}
			boolean green = !burnt(c) && y < cavern.top * 0.6;
			if (solid) {
				set(x, y, z, !above && green ? Blocks.MOSS_BLOCK.defaultBlockState() : stone(x, y, z, c));
				if (!above && green && y + 1 < c.ceil && Noise.rand(cavern.seed, x, y + 2000, z) < 0.3) {
					set(x, y + 1, z, Blocks.FERN.defaultBlockState());
				}
			} else if (above && !burnt(c) && Noise.rand(cavern.seed, x, y + 3000, z) < 0.05) {
				int length = 2 + (int) (Noise.rand(cavern.seed, x, y + 4000, z) * 6);
				for (int k = 0; k < length && y - k > shelf.bottom; k++) {
					set(x, y - k, z, (k == length - 1 || y - k - 1 <= shelf.bottom ? Blocks.CAVE_VINES : Blocks.CAVE_VINES_PLANT).defaultBlockState());
				}
				y -= length;
			}
			above = solid;
		}
	}

	private double slope(int x, int z, Column c) {
		int max = 0;
		int[][] around = {{2, 0}, {-2, 0}, {0, 2}, {0, -2}};
		for (int[] o : around) {
			Column n = inside(x + o[0], z + o[1]) ? columns[x + o[0] - minX << 4 | z + o[1] - minZ] : cavern.column(x + o[0], z + o[1]);
			max = Math.max(max, c.floor - (n.open() ? n.floor : c.floor));
		}
		return max / 2.0;
	}

	/** Ore pockets that show on cliffs, pillars, boulders and the outer wall; deeper seams come from the vanilla ore features. */
	private BlockState ore(int x, int y, int z) {
		int size = 6;
		int cx = Math.floorDiv(x, size);
		int cy = Math.floorDiv(y, size);
		int cz = Math.floorDiv(z, size);
		if (Noise.rand(cavern.seed + 70, cx, cy, cz) > 0.16) {
			return null;
		}
		double dx = Math.floorMod(x, size) - 1 - 3 * Noise.rand(cavern.seed + 71, cx, cy, cz);
		double dy = Math.floorMod(y, size) - 1 - 3 * Noise.rand(cavern.seed + 72, cx, cy, cz);
		double dz = Math.floorMod(z, size) - 1 - 3 * Noise.rand(cavern.seed + 73, cx, cy, cz);
		if (dx * dx + dy * dy + dz * dz > 0.8 + 2.4 * Noise.rand(cavern.seed + 74, x, y, z)) {
			return null;
		}
		double pick = Noise.rand(cavern.seed + 75, cx, cy, cz);
		Block block;
		if (y < -16) {
			block = pick > 0.93 ? LostWorld.DEEPSLATE_AMBERITE_ORE : pick < 0.015 ? Blocks.DEEPSLATE_DIAMOND_ORE : pick < 0.13 ? Blocks.DEEPSLATE_REDSTONE_ORE : pick < 0.22 ? Blocks.DEEPSLATE_GOLD_ORE
				: pick < 0.32 ? Blocks.DEEPSLATE_LAPIS_ORE : pick < 0.7 ? Blocks.DEEPSLATE_IRON_ORE : Blocks.DEEPSLATE_COPPER_ORE;
		} else {
			block = pick < 0.04 ? Blocks.EMERALD_ORE : pick < 0.12 ? Blocks.LAPIS_ORE : pick < 0.2 ? Blocks.GOLD_ORE
				: pick < 0.48 ? Blocks.COAL_ORE : pick < 0.74 ? Blocks.COPPER_ORE : Blocks.IRON_ORE;
		}
		return block.defaultBlockState();
	}

	private BlockState wall(int x, int y, int z) {
		BlockState ore = ore(x, y, z);
		if (ore != null) {
			return ore;
		}
		double n = Noise.at(cavern.seed + 20, x * 0.07, y * 0.16, z * 0.07);
		double frost = (y - (cavern.top - 34)) / 22.0 + n;
		if (frost > 0.6) {
			return n > 0.25 ? BLUE_ICE : n < -0.2 ? ICE : PACKED_ICE;
		}
		if (n > 0.28) {
			return Blocks.MOSS_BLOCK.defaultBlockState();
		}
		if (n > 0.08) {
			return Blocks.MOSSY_COBBLESTONE.defaultBlockState();
		}
		return n < -0.3 ? Blocks.TUFF.defaultBlockState() : Math.floorMod(y + (int) (n * 6), 9) < 2 ? Blocks.ANDESITE.defaultBlockState() : STONE;
	}

	private void floor(int x, int z, Column c, double slope) {
		double n = Noise.at(cavern.seed + 21, x * 0.08, z * 0.08);
		double speck = Noise.rand(cavern.seed, x, 51, z);
		BlockState top;
		BlockState under = Blocks.DIRT.defaultBlockState();
		switch (c.zone) {
			case LAVA -> {
				top = c.floor < LAVA_EDGE && speck < 0.25 ? Blocks.MAGMA_BLOCK.defaultBlockState()
					: n > 0.15 ? Blocks.BLACKSTONE.defaultBlockState()
					: speck < 0.5 ? Blocks.BASALT.defaultBlockState() : Blocks.SMOOTH_BASALT.defaultBlockState();
				under = Blocks.BLACKSTONE.defaultBlockState();
				if (c.crust) {
					top = (speck < 0.4 ? LostWorld.CRUMBLING_BASALT : speck < 0.6 ? Blocks.MAGMA_BLOCK : Blocks.BLACKSTONE).defaultBlockState();
					under = LAVA;
				} else if (slope > 1.4) {
					top = lava.rock(x, c.floor, z);
				} else if (c.floor > LAVA_EDGE && speck > 0.72) {
					top = LostWorld.ASH_BLOCK.defaultBlockState();
				}
			}
			case ASH -> {
				double crack = Math.abs(Noise.at(cavern.seed + 116, x * 0.045, z * 0.045)) + 0.3 * Math.abs(Noise.at(cavern.seed + 117, x * 0.13, z * 0.13));
				top = slope > 1.6 ? lava.rock(x, c.floor, z)
					: crack < 0.028 ? Blocks.MAGMA_BLOCK.defaultBlockState()
					: (n > 0.22 ? Blocks.BASALT : n < -0.28 ? Blocks.COARSE_DIRT : speck < 0.12 ? Blocks.GRAVEL : speck < 0.2 ? Blocks.BLACKSTONE : LostWorld.ASH_BLOCK).defaultBlockState();
				under = (slope > 1.6 ? Blocks.SMOOTH_BASALT : Blocks.TUFF).defaultBlockState();
			}
			case CHASM -> {
				top = c.floor < -46 && n > 0.2 ? Blocks.SCULK.defaultBlockState() : c.floor < -46 && n < -0.3 ? Blocks.SOUL_SOIL.defaultBlockState() : abyss(x, c.floor, z);
				under = DEEPSLATE;
			}
			case PLATES -> {
				top = (n > 0.1 ? Blocks.MOSS_BLOCK : speck < 0.3 ? Blocks.COARSE_DIRT : Blocks.TUFF).defaultBlockState();
				under = Blocks.TUFF.defaultBlockState();
			}
			case LAKE, RIVER -> {
				if (slope > 1.6) {
					top = wall(x, c.floor, z);
					under = STONE;
					break;
				}
				top = c.fluid == Fluid.WATER && c.floor < c.fluidLevel ? (n > 0.1 ? Blocks.CLAY : n < -0.15 ? Blocks.GRAVEL : Blocks.SAND).defaultBlockState()
					: (n > 0 ? Blocks.MUD : Blocks.MOSS_BLOCK).defaultBlockState();
			}
			case ARENA -> {
				double crack = Math.abs(Noise.at(cavern.seed + 110, x * 0.07, z * 0.07));
				top = (crack < 0.035 ? Blocks.MAGMA_BLOCK : n > 0.2 ? Blocks.BLACKSTONE : n < -0.2 ? Blocks.BASALT : speck < 0.2 ? Blocks.GRAVEL : Blocks.SMOOTH_BASALT).defaultBlockState();
				under = Blocks.BLACKSTONE.defaultBlockState();
			}
			case NEST -> {
				top = (n > 0.12 ? Blocks.HAY_BLOCK : speck < 0.6 ? Blocks.PACKED_MUD : Blocks.COARSE_DIRT).defaultBlockState();
			}
			case SHAFT -> {
				top = c.shaftDist < 11 + 2 * n ? PACKED_ICE : c.shaftDist < 13 ? SNOW : Blocks.GRASS_BLOCK.defaultBlockState();
			}
			default -> {
				if (slope > 1.6) {
					top = wall(x, c.floor, z);
					under = STONE;
				} else {
					top = (n > 0.22 ? Blocks.MOSS_BLOCK : n < -0.3 ? Blocks.PODZOL : speck < 0.04 ? Blocks.ROOTED_DIRT : Blocks.GRASS_BLOCK).defaultBlockState();
				}
			}
		}
		set(x, c.floor, z, top);
		int depth = slope > 1 ? (int) Math.min(60, slope * 2 + 3) : 3;
		for (int i = 1; i <= depth && c.floor - i > -60; i++) {
			boolean soil = i <= 2 && c.zone != Zone.JUNGLE || i <= 2 && slope <= 1.6;
			BlockState state = soil ? under
				: c.zone == Zone.CHASM ? abyss(x, c.floor - i, z)
				: c.zone == Zone.PLATES ? under
				: burnt(c) ? lava.rock(x, c.floor - i, z)
				: wall(x, c.floor - i, z);
			set(x, c.floor - i, z, state);
		}
	}

	/** Walls of the chasm: black, layered, split by amber veins that glow in the murk. */
	private BlockState abyss(int x, int y, int z) {
		double vein = Math.abs(Noise.at(cavern.seed + 111, x * 0.05, y * 0.05, z * 0.05)) + 0.5 * Math.abs(Noise.at(cavern.seed + 112, x * 0.04, y * 0.07, z * 0.04));
		double speck = Noise.rand(cavern.seed + 113, x, y, z);
		if (vein < 0.045) {
			return speck < 0.3 ? LostWorld.DEEPSLATE_AMBERITE_ORE.defaultBlockState() : speck < 0.6 ? Blocks.MAGMA_BLOCK.defaultBlockState() : Blocks.BLACKSTONE.defaultBlockState();
		}
		double n = Noise.at(cavern.seed + 114, x * 0.06, y * 0.2, z * 0.06);
		if (n > 0.3) {
			return Blocks.BLACKSTONE.defaultBlockState();
		}
		if (n < -0.32) {
			return Blocks.SMOOTH_BASALT.defaultBlockState();
		}
		return speck < 0.05 ? LostWorld.CRUMBLING_BASALT.defaultBlockState() : Math.floorMod(y, 7) == 0 ? Blocks.BASALT.defaultBlockState() : speck < 0.3 ? Blocks.COBBLED_DEEPSLATE.defaultBlockState() : DEEPSLATE;
	}

	private static final int LAVA_EDGE = Cavern.LAVA_LEVEL + 4;

	private void ceiling(int x, int z, Column c) {
		int depth = c.d > 0.94 ? 22 : c.d > 0.86 ? 10 : 5;
		for (int y = c.ceil; y <= c.ceil + depth; y++) {
			if (c.d > 0.86 || burnt(c) && c.d > 0.7 + 0.1 * Noise.at(cavern.seed + 118, x * 0.05, z * 0.05)) {
				set(x, y, z, stone(x, y, z, c));
				continue;
			}
			double n = Noise.at(cavern.seed + 22, x * 0.06, y * 0.06, z * 0.06);
			BlockState ice = n > 0.18 ? BLUE_ICE : n < -0.12 ? ICE : PACKED_ICE;
			// Single blocks strewn over the lowest layer: even light everywhere, and no bright lines that give the source away.
			set(x, y, z, y == c.ceil && Noise.rand(cavern.seed + 23, x, 0, z) < 0.022 ? glowing(LostWorld.SUNLIT_ICE, ice) : ice);
		}
	}

	/** The glowing twin of a kind of ice, which looks no different from it. */
	static BlockState glowing(net.minecraft.world.level.block.Block block, BlockState ice) {
		return block.defaultBlockState().setValue(SunlitIceBlock.LOOK, ice.is(Blocks.PACKED_ICE) ? 1 : ice.is(Blocks.BLUE_ICE) ? 2 : 0);
	}

	/** Light sources in the dome that throw visible sunbeams. */
	private void skyWindow() {
		int size = 40;
		int gx = Math.floorDiv(minX, size);
		int gz = Math.floorDiv(minZ, size);
		for (int i = 0; i <= 1; i++) {
			for (int j = 0; j <= 1; j++) {
				int cx = gx + i;
				int cz = gz + j;
				int x = (int) ((cx + Noise.rand(cavern.seed, cx, 61, cz)) * size);
				int z = (int) ((cz + Noise.rand(cavern.seed, cx, 62, cz)) * size);
				if (!inside(x, z)) {
					continue;
				}
				Column c = columns[x - minX << 4 | z - minZ];
				if (c.d < 0.84 && c.ceil - c.floor > 35 && c.zone != Zone.SHAFT && c.shaftDist > 16) {
					BlockState there = get(x, c.ceil, z);
					BlockState beam = there.is(LostWorld.SUNLIT_ICE) ? LostWorld.SUNBEAM_ICE.defaultBlockState().setValue(SunlitIceBlock.LOOK, there.getValue(SunlitIceBlock.LOOK)) : glowing(LostWorld.SUNBEAM_ICE, there);
					set(x, c.ceil, z, beam);
					chunk.setBlockEntity(LostWorld.SUNBEAM_ICE_ENTITY.create(new BlockPos(x, c.ceil, z), beam));
				}
			}
		}
	}

	// ---- entrance ----------------------------------------------------------------------------------------------

	private void shaft(int x, int z, Column c) {
		int surface = chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x & 15, z & 15) + 1;
		double r = c.shaftDist;
		double ragged = r + 1.3 * Noise.at(cavern.seed + 30, x * 0.2, z * 0.2);
		int ramp = cavern.rampHalfBlocks(x, z);
		int turn = Cavern.SHAFT_PITCH * 2;
		if (r < Cavern.SHAFT_RADIUS) {
			for (int y = c.ceil; y <= surface + 12; y++) {
				if (!get(x, y, z).isAir()) {
					set(x, y, z, AIR);
				}
			}
			int coreTop = surface - 6 - (int) (r * 2);
			for (int y = c.floor + 1; y <= surface; y++) {
				if (r < Cavern.SHAFT_CORE) {
					if (y <= coreTop) {
						set(x, y, z, frozen(x, y, z));
					}
					continue;
				}
				int k = Math.floorMod(ramp - 2 * y, turn);
				boolean edge = r > Cavern.SHAFT_RADIUS - 1 && y < c.ceil - 2;
				if (k == 1) {
					set(x, y, z, edge ? ICE : LostWorld.ANCIENT_ICE_SLAB.defaultBlockState());
				} else if (k >= 2 && k <= 4) {
					set(x, y, z, k <= 3 ? ICE : PACKED_ICE);
				} else if (k == 10 && r > 8 && y > c.ceil) {
					set(x, y, z, Blocks.LIGHT.defaultBlockState().setValue(net.minecraft.world.level.block.LightBlock.LEVEL, 10));
				}
			}
		} else if (ragged < Cavern.SHAFT_RADIUS + 4) {
			for (int y = c.ceil; y < surface; y++) {
				set(x, y, z, frozen(x, y, z));
			}
			if (surface > 40) {
				set(x, surface - 1, z, SNOW);
			}
		} else {
			// Ring of broken ice thrown up around the hole.
			if (get(x, surface - 1, z).getFluidState().isEmpty()) {
				double fade = (r - 14) / 10;
				if (Noise.rand(cavern.seed, x, 71, z) > fade) {
					set(x, surface - 1, z, SNOW);
				}
			}
			int size = 7;
			int gx = Math.floorDiv(x, size);
			int gz = Math.floorDiv(z, size);
			for (int i = -1; i <= 1; i++) {
				for (int j = -1; j <= 1; j++) {
					double px = (gx + i + Noise.rand(cavern.seed, gx + i, 72, gz + j)) * size;
					double pz = (gz + j + Noise.rand(cavern.seed, gx + i, 73, gz + j)) * size;
					double pr = Noise.hypot(px - cavern.shaft.x(), pz - cavern.shaft.z());
					if (pr < 15 || pr > 21 || Noise.rand(cavern.seed, gx + i, 74, gz + j) < 0.3) {
						continue;
					}
					int length = 6 + (int) (12 * Noise.rand(cavern.seed, gx + i, 75, gz + j));
					for (int y = -3; y < length; y++) {
						double lean = y * 0.28 / pr;
						double cx = px + (px - cavern.shaft.x()) * lean;
						double cz = pz + (pz - cavern.shaft.z()) * lean;
						if (Noise.hypot(x - cx, z - cz) < 2.4 * (1 - (double) y / length) + 0.3) {
							set(x, surface + y, z, y < 2 ? PACKED_ICE : frozen(x, surface + y, z));
						}
					}
				}
			}
		}
	}

	private BlockState frozen(int x, int y, int z) {
		double n = Noise.at(cavern.seed + 31, x * 0.13, y * 0.13, z * 0.13);
		BlockState ice = n > 0.2 ? BLUE_ICE : n < -0.1 ? ICE : PACKED_ICE;
		return Noise.rand(cavern.seed + 32, x, y, z) < 0.03 ? glowing(LostWorld.SUNLIT_ICE, ice) : ice;
	}

	// ---- landmarks ---------------------------------------------------------------------------------------------

	private int floorAt(double x, double z) {
		return cavern.column((int) Math.floor(x), (int) Math.floor(z)).floor;
	}

	boolean far(double x, double z, double reach) {
		return Math.abs(x - minX - 8) > reach + 8 || Math.abs(z - minZ - 8) > reach + 8;
	}

	private void ball(double cx, double cy, double cz, double r, BlockState state) {
		ball(cx, cy, cz, r, (x, y, z) -> state);
	}

	void ball(double cx, double cy, double cz, double r, Material material) {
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
						set(x, y, z, material.at(x, y, z));
					}
				}
			}
		}
	}

	private void landmarks() {
		// The skeleton bridge: the way from the entrance into the valley.
		Point from = cavern.besideRift(-Cavern.BRIDGE_HALF, 0);
		Point to = cavern.besideRift(Cavern.BRIDGE_HALF, 0);
		if (!far((from.x() + to.x()) / 2, (from.z() + to.z()) / 2, 72)) {
			skeleton(from.x(), floorAt(from.x(), from.z()) + 1, from.z(), to.x(), floorAt(to.x(), to.z()) + 1, to.z(), 11, true);
		}
		stoneBridge();

		// Remains lying in the jungle.
		for (int i = 0; i < 34; i++) {
			double around = Noise.rand(cavern.seed, i, 82, 0) * Math.PI * 2;
			double out = 0.85 * Math.sqrt(Noise.rand(cavern.seed, i, 83, 0));
			Point p = cavern.toWorld(Math.cos(around) * out, Math.sin(around) * out);
			if (far(p.x(), p.z(), 36)) {
				continue;
			}
			Column at = cavern.column((int) Math.floor(p.x()), (int) Math.floor(p.z()));
			if (!at.open() || at.zone != Zone.JUNGLE || at.shaftDist < 50) {
				continue;
			}
			double a = Noise.rand(cavern.seed, i, 81, 0) * Math.PI * 2;
			double x2 = p.x() + Math.cos(a) * 22;
			double z2 = p.z() + Math.sin(a) * 22;
			skeleton(p.x(), floorAt(p.x(), p.z()) + 6, p.z(), x2, floorAt(x2, z2) + 6, z2, 6, false);
		}
		boneLine();
		for (int i = 0; i < 96; i++) {
			arch(i);
		}
		nest();
	}

	/** A crooked rib of rock that the chasm has left standing, narrow in the middle. */
	private void stoneBridge() {
		double v = cavern.plan.bridge;
		double u = cavern.chasmCenter(v);
		double half = Cavern.BRIDGE_HALF / Cavern.RADIUS;
		Point from = cavern.toWorld(u - half, v);
		Point to = cavern.toWorld(u + half, v);
		if (far((from.x() + to.x()) / 2, (from.z() + to.z()) / 2, 60)) {
			return;
		}
		double dx = to.x() - from.x();
		double dz = to.z() - from.z();
		double y1 = floorAt(from.x(), from.z());
		double y2 = floorAt(to.x(), to.z());
		for (double t = 0; t <= 1; t += 0.007) {
			double middle = Math.sin(t * Math.PI);
			double sway = 0.09 * middle * Noise.at(cavern.seed + 283, t * 3.1, 0.5);
			double thick = 5.2 - 2.6 * middle + 0.8 * Noise.at(cavern.seed + 284, t * 9, 0.5);
			double x = from.x() + dx * t - dz * sway;
			double z = from.z() + dz * t + dx * sway;
			double y = y1 + (y2 - y1) * t + 4 * middle - thick + 0.4;
			for (int bx = (int) Math.floor(x - thick); bx <= x + thick; bx++) {
				for (int bz = (int) Math.floor(z - thick); bz <= z + thick; bz++) {
					// Flat above, bulging below.
					double r = Noise.hypot(bx + 0.5 - x, bz + 0.5 - z) / thick;
					for (int by = (int) Math.floor(y - thick); r < 1 && inside(bx, bz) && by <= y + thick * 0.95; by++) {
						if (by > y || Noise.hypot(r, (y - by) / thick) < 1) {
							set(bx, by, bz, abyss(bx, by, bz));
						}
					}
				}
			}
		}
	}

	/** Natural rock arches; some of them end up spanning a river. */
	private void arch(int i) {
		double a = Noise.rand(cavern.seed, i, 151, 0) * Math.PI * 2;
		double r = 0.85 * Math.sqrt(Noise.rand(cavern.seed, i, 152, 0));
		Point p = cavern.toWorld(Math.cos(a) * r, Math.sin(a) * r);
		double half = 11 + 13 * Noise.rand(cavern.seed, i, 153, 0);
		if (far(p.x(), p.z(), half + 8)) {
			return;
		}
		double turn = Noise.rand(cavern.seed, i, 154, 0) * Math.PI;
		double dx = Math.cos(turn) * half;
		double dz = Math.sin(turn) * half;
		Column from = cavern.column((int) (p.x() - dx), (int) (p.z() - dz));
		Column to = cavern.column((int) (p.x() + dx), (int) (p.z() + dz));
		Column middle = cavern.column((int) p.x(), (int) p.z());
		double rise = half * (0.9 + 0.5 * Noise.rand(cavern.seed, i, 155, 0));
		boolean fits = from.zone == Zone.JUNGLE && to.zone == Zone.JUNGLE && from.open() && to.open() && middle.open() && middle.shaftDist > half + 26
			&& middle.zone != Zone.NEST && middle.ceil > Math.max(from.floor, to.floor) + rise + 14 && Math.abs(from.floor - to.floor) < 14
			&& middle.floor < Math.max(from.floor, to.floor) + rise * 0.4 && cavern.pillarDistance(p.x(), p.z()) > half + 4;
		if (!fits) {
			return;
		}
		double sway = 7 * (Noise.rand(cavern.seed, i, 156, 0) - 0.5);
		for (double t = -1.04; t <= 1.04; t += 0.6 / half) {
			double x = p.x() + dx * t - Math.sin(turn) * sway * (1 - t * t);
			double z = p.z() + dz * t + Math.cos(turn) * sway * (1 - t * t);
			double y = from.floor + (to.floor - from.floor) * (t + 1) / 2 + rise * Math.sqrt(Math.max(0, 1 - t * t)) - (Math.abs(t) > 1 ? 3 : 0);
			double thick = 2 + 2.6 * t * t + 0.9 * Noise.at(cavern.seed + 28, i * 9.7, t * 4);
			rockBall(x, y, z, thick);
		}
	}

	private void rockBall(double cx, double cy, double cz, double r) {
		for (int x = (int) Math.floor(cx - r); x <= cx + r; x++) {
			for (int z = (int) Math.floor(cz - r); z <= cz + r; z++) {
				if (!inside(x, z)) {
					continue;
				}
				for (int y = (int) Math.floor(cy - r); y <= cy + r; y++) {
					if (Noise.hypot(Noise.hypot(x + 0.5 - cx, y + 0.5 - cy), z + 0.5 - cz) <= r) {
						set(x, y, z, wall(x, y, z));
					}
				}
			}
		}
	}

	/** Old bones slung on vines across the chasm, the "cable car" of the film. */
	private void boneLine() {
		double v = cavern.plan.boneLine;
		double u = cavern.chasmCenter(v);
		Point a = cavern.toWorld(u - 40 / Cavern.RADIUS, v);
		Point b = cavern.toWorld(u + 40 / Cavern.RADIUS, v);
		if (far((a.x() + b.x()) / 2, (a.z() + b.z()) / 2, 46)) {
			return;
		}
		double ya = floorAt(a.x(), a.z()) + 6;
		double yb = floorAt(b.x(), b.z()) + 6;
		for (int k = 0; k <= 7; k++) {
			set((int) Math.floor(a.x()), (int) ya - k, (int) Math.floor(a.z()), WOOD);
			set((int) Math.floor(b.x()), (int) yb - k, (int) Math.floor(b.z()), WOOD);
		}
		double length = Noise.hypot(b.x() - a.x(), b.z() - a.z());
		int lastDrop = 0;
		for (double t = 0; t <= length; t += 0.4) {
			double f = t / length;
			int x = (int) Math.floor(a.x() + (b.x() - a.x()) * f);
			int z = (int) Math.floor(a.z() + (b.z() - a.z()) * f);
			int y = (int) Math.floor(ya + (yb - ya) * f - 3 * Math.sin(f * Math.PI));
			set(x, y, z, Blocks.MANGROVE_ROOTS.defaultBlockState());
			if (t > 4 && t < length - 4 && t - lastDrop > 4) {
				lastDrop = (int) t;
				int drop = 2 + (int) (Noise.rand(cavern.seed, lastDrop, 95, 0) * 3);
				for (int k = 1; k <= drop; k++) {
					set(x, y - k, z, Blocks.CAVE_VINES_PLANT.defaultBlockState());
				}
				for (int k = 1; k <= 3; k++) {
					set(x, y - drop - k, z, BONE);
				}
			}
		}
	}

	/** Spine from the tail to the head, ribs curving down, a skull at the far end. */
	void skeleton(double x1, double y1, double z1, double x2, double y2, double z2, double rib, boolean bridge) {
		double length = Noise.hypot(x2 - x1, z2 - z1);
		double dx = (x2 - x1) / length;
		double dz = (z2 - z1) / length;
		BlockState along = BONE.setValue(RotatedPillarBlock.AXIS, Math.abs(dx) > Math.abs(dz) ? Direction.Axis.X : Direction.Axis.Z);
		for (double t = 0; t <= length; t += 0.4) {
			double f = t / length;
			double arch = Math.sin(f * Math.PI) * (bridge ? -1.5 : 2);
			double x = x1 + dx * t;
			double z = z1 + dz * t;
			double y = y1 + (y2 - y1) * f + arch;
			if (bridge) {
				for (double s = -1.5; s <= 1.5; s += 0.5) {
					set((int) Math.floor(x - dz * s), (int) Math.floor(y), (int) Math.floor(z + dx * s), along);
				}
			} else {
				ball(x, y, z, 0.9, along);
			}
		}
		for (double t = length * 0.15; t < length * 0.85; t += 3) {
			double f = t / length;
			double size = rib * (0.55 + 0.45 * Math.sin(f * Math.PI));
			double y = y1 + (y2 - y1) * f + Math.sin(f * Math.PI) * (bridge ? -1.5 : 2);
			for (int side = -1; side <= 1; side += 2) {
				for (double a = 0.1; a < 2.5; a += 0.08) {
					double out = Math.sin(a) * size * side + (bridge ? side : 0);
					double down = (1 - Math.cos(a)) * size * 0.75;
					set((int) Math.floor(x1 + dx * t - dz * out), (int) Math.floor(y - down), (int) Math.floor(z1 + dz * t + dx * out), BONE);
				}
			}
		}
		// Skull: cranium, snout, eye sockets.
		double hx = x2 + dx * 3;
		double hz = z2 + dz * 3;
		double hy = y2 + (bridge ? 2 : 0);
		if (bridge) {
			// The bridge ends between the jaws, so keep a walkway clear on both sides of the head.
			hx += dx * 2;
			hz += dz * 2;
		}
		ball(hx, hy, hz, 3.4, BONE);
		for (double t = 2; t < 8; t += 0.5) {
			ball(hx + dx * t, hy - 0.6, hz + dz * t, 2.4 - t * 0.08, BONE);
		}
		for (int side = -1; side <= 1; side += 2) {
			ball(hx + dx * 1.6 - dz * 2.9 * side, hy + 1.1, hz + dz * 1.6 + dx * 2.9 * side, 1.3, AIR);
			ball(hx + dx * 7.6 - dz * 1.4 * side, hy + 0.9, hz + dz * 7.6 + dx * 1.4 * side, 0.8, AIR);
		}
	}

	private void nest() {
		Point p = cavern.toWorld(cavern.plan.nest);
		if (far(p.x(), p.z(), 14)) {
			return;
		}
		for (int i = 0; i < 60; i++) {
			double a = i / 60.0 * Math.PI * 2;
			double r = 9 + Noise.rand(cavern.seed, i, 91, 0) * 2.5;
			double x = p.x() + Math.cos(a) * r;
			double z = p.z() + Math.sin(a) * r;
			int y = floorAt(x, z) + 1 + (int) (Noise.rand(cavern.seed, i, 92, 0) * 2.5);
			BlockState log = Blocks.STRIPPED_JUNGLE_LOG.defaultBlockState()
				.setValue(RotatedPillarBlock.AXIS, Math.abs(Math.sin(a)) > 0.7 ? Direction.Axis.X : Direction.Axis.Z);
			for (int k = -2; k <= 2; k++) {
				set((int) Math.floor(x - Math.sin(a) * k), y, (int) Math.floor(z + Math.cos(a) * k), log);
				set((int) Math.floor(x - Math.sin(a) * k), y - 1, (int) Math.floor(z + Math.cos(a) * k), log);
			}
		}
		int clutch = 4 + (int) (Noise.rand(cavern.seed, 0, 93, 0) * 3);
		for (int i = 0; i < clutch; i++) {
			double a = i * Math.PI * 2 / clutch;
			int x = (int) Math.floor(p.x() + Math.cos(a) * 2.5);
			int z = (int) Math.floor(p.z() + Math.sin(a) * 2.5);
			set(x, floorAt(x, z) + 1, z, LostWorld.DINO_EGG.defaultBlockState());
		}
	}

	// ---- plants ------------------------------------------------------------------------------------------------

	private void trees() {
		int cx = minX >> 4;
		int cz = minZ >> 4;
		for (int i = -1; i <= 1; i++) {
			for (int j = -1; j <= 1; j++) {
				Random random = new Random(Noise.hash(cavern.seed + 40, cx + i, 0, cz + j));
				for (int n = 0; n < 8; n++) {
					int x = (cx + i << 4) + random.nextInt(16);
					int z = (cz + j << 4) + random.nextInt(16);
					long treeSeed = random.nextLong();
					Column c = cavern.column(x, z);
					if (!c.open() || c.zone != Zone.JUNGLE || c.d > 0.93 || c.shaftDist < 22 || !clearing(x, z, n)) {
						continue;
					}
					Random tree = new Random(treeSeed);
					double thick = Noise.at(cavern.seed + 41, x * 0.018, z * 0.018);
					int room = c.ceil - c.floor;
					boolean glade = Noise.at(cavern.seed + 46, x * 0.013, z * 0.013) > 0.16;
					if (glade && n < 5 && tree.nextInt(7) > 0) {
						continue;
					}
					if (n == 7) {
						if (tree.nextInt(5) == 0) {
							fallenTrunk(x, z, tree);
						}
						continue;
					}
					if (n == 0 && thick > -0.12 && room > 44) {
						giantTree(x, c.floor, z, tree);
					} else if (n <= 2 && room > 24) {
						treeFern(x, c.floor, z, tree);
					} else if (n == 3 && thick > -0.05 && room > 12) {
						bush(x, c.floor, z, tree);
					} else if (n == 5 && (tree.nextInt(4) == 0 || Noise.at(cavern.seed + 45, x * 0.03, z * 0.03) > 0.25)) {
						boulder(x, c.floor, z, tree);
					} else if (n == 6 && tree.nextInt(9) == 0 && room > 30) {
						stalagmite(x, c.floor, z, tree);
					} else if (n == 4 && thick < -0.2 && room > 16) {
						mushroom(x, c.floor, z, tree);
					}
				}
			}
		}
	}

	/** Keeps big plants off the landmarks so that they can be seen and walked. */
	private boolean clearing(int x, int z, int kind) {
		double u = cavern.u(x, z);
		double v = cavern.v(x, z);
		double reach = kind == 0 ? 40 : kind <= 2 ? 33 : 30;
		if (v > cavern.plan.start - 0.04 && Math.abs(u - cavern.chasmCenter(v)) * Cavern.RADIUS < reach) {
			return false;
		}
		if (Noise.hypot(u - cavern.plan.nest.u(), v - cavern.plan.nest.v()) * Cavern.RADIUS < reach + 10) {
			return false;
		}
		double[] rift = cavern.atRift(x, z);
		if (rift[2] > -20 && Math.abs(rift[0]) < reach || Math.abs(rift[1]) < 26 && rift[0] > -90 && rift[0] < 74) {
			return false;
		}
		// Whoever steps off the bridge looks out over an open valley.
		if (kind <= 2 && rift[0] > 0 && rift[0] < 150 && Math.abs(rift[1]) < 24 + rift[0] * 0.35) {
			return false;
		}
		for (double[] spring : cavern.springs()) {
			// Trunks, roots and all: nothing grows into the terraces.
			if (Noise.hypot(x - spring[0], z - spring[1]) < (kind == 0 || kind == 7 ? 23 : 17)) {
				return false;
			}
		}
		// The approach to the rock bridge.
		return Math.abs(v - cavern.plan.bridge) * Cavern.RADIUS > 24 || Math.abs(u - cavern.chasmCenter(cavern.plan.bridge)) * Cavern.RADIUS > 74;
	}

	private void giantTree(int x, int y, int z, Random random) {
		int height = 22 + random.nextInt(random.nextInt(4) == 0 ? 24 : 12);
		double leanX = (random.nextDouble() - 0.5) * 5;
		double leanZ = (random.nextDouble() - 0.5) * 5;
		for (int i = -3; i <= height; i++) {
			double f = Math.max(0, (double) i / height);
			double r = 1.9 - 0.9 * f + (i < 5 ? (5 - Math.max(i, 0)) * 0.16 : 0);
			disc(x + leanX * f * f, y + i, z + leanZ * f * f, r, WOOD, false);
		}
		// On a slope the foot goes down to the ground on the low side too.
		for (int i = -3; i <= 3; i++) {
			for (int j = -3; j <= 3; j++) {
				if (Noise.hypot(i, j) <= 2.7) {
					root(x + i, y - 4, z + j);
				}
			}
		}
		int roots = 5 + random.nextInt(3);
		for (int i = 0; i < roots; i++) {
			double a = (i + random.nextDouble() * 0.6) / roots * Math.PI * 2;
			for (double t = 1; t < 7; t += 0.4) {
				double top = 5.5 - t * 1.05;
				int rx = (int) Math.floor(x + 0.5 + Math.cos(a) * t);
				int rz = (int) Math.floor(z + 0.5 + Math.sin(a) * t);
				if (inside(rx, rz) && floorAt(rx, rz) < y - DEEPEST_ROOT) {
					// Nothing to hold on to out there.
					break;
				}
				for (int k = -3; k <= top; k++) {
					set(rx, y + k, rz, WOOD);
				}
				root(rx, y - 4, rz);
			}
		}
		int branches = 4 + random.nextInt(3);
		for (int i = 0; i < branches; i++) {
			double a = (i + random.nextDouble() * 0.5) / branches * Math.PI * 2;
			double reach = 5 + random.nextDouble() * 3.5;
			double start = height * (0.68 + random.nextDouble() * 0.25);
			double f = start / height;
			double bx = x + 0.5 + leanX * f * f;
			double bz = z + 0.5 + leanZ * f * f;
			for (double t = 0; t < reach; t += 0.5) {
				set((int) Math.floor(bx + Math.cos(a) * t), (int) (y + start + t * 0.55), (int) Math.floor(bz + Math.sin(a) * t), WOOD);
			}
			canopy(bx + Math.cos(a) * reach, y + start + reach * 0.55 + 1, bz + Math.sin(a) * reach, 3.6 + random.nextDouble() * 1.8, random);
		}
		canopy(x + 0.5 + leanX, y + height + 1, z + 0.5 + leanZ, 5.5, random);
	}

	/** Wood from here down to the ground, if that is not too far. */
	private void root(int x, int y, int z) {
		if (inside(x, z)) {
			int floor = floorAt(x, z);
			for (int k = y; k > floor && k > y - DEEPEST_ROOT; k--) {
				set(x, k, z, WOOD);
			}
		}
	}

	private void disc(double cx, double y, double cz, double r, BlockState state, boolean onlyEmpty) {
		for (int x = (int) Math.floor(cx - r); x <= cx + r + 1; x++) {
			for (int z = (int) Math.floor(cz - r); z <= cz + r + 1; z++) {
				if (Noise.hypot(x - cx, z - cz) <= r) {
					if (onlyEmpty) {
						setIfEmpty(x, (int) y, z, state);
					} else {
						set(x, (int) y, z, state);
					}
				}
			}
		}
	}

	private void canopy(double cx, double cy, double cz, double r, Random random) {
		long salt = random.nextLong();
		for (int x = (int) Math.floor(cx - r); x <= cx + r; x++) {
			for (int z = (int) Math.floor(cz - r); z <= cz + r; z++) {
				if (!inside(x, z)) {
					continue;
				}
				double flat = Noise.hypot(x + 0.5 - cx, z + 0.5 - cz) / r;
				if (flat > 1) {
					continue;
				}
				double thickness = 2.6 * Math.sqrt(1 - flat * flat);
				for (int y = (int) Math.floor(cy - thickness * 0.5); y <= cy + thickness; y++) {
					if (Noise.rand(salt, x, y, z) > 0.12) {
						setIfEmpty(x, y, z, LEAVES);
					}
				}
				if (Noise.rand(salt, x, 1000, z) < 0.07) {
					int length = 3 + (int) (Noise.rand(salt, x, 1001, z) * 9);
					int bottom = (int) Math.floor(cy - thickness * 0.5) - 1;
					Direction side = Direction.from2DDataValue((int) (Noise.rand(salt, x, 1002, z) * 4));
					BlockState vine = Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(side), true);
					for (int k = 0; k < length && isEmpty(get(x, bottom - k, z)); k++) {
						set(x, bottom - k, z, vine);
					}
				}
			}
		}
	}

	/** Curved trunk with a crown of long drooping fronds, the plant that says "dinosaurs". */
	private void treeFern(int x, int y, int z, Random random) {
		int height = 6 + random.nextInt(9);
		double a = random.nextDouble() * Math.PI * 2;
		double bend = 1 + random.nextDouble() * 3;
		double tx = x + 0.5;
		double tz = z + 0.5;
		int lastX = x;
		int lastZ = z;
		for (int i = 0; i <= height; i++) {
			double f = (double) i / height;
			tx = x + 0.5 + Math.cos(a) * bend * f * f;
			tz = z + 0.5 + Math.sin(a) * bend * f * f;
			int bx = (int) Math.floor(tx);
			int bz = (int) Math.floor(tz);
			if (bx != lastX || bz != lastZ) {
				// Overlap one block where the trunk steps sideways, otherwise it falls apart into diagonal pieces.
				set(bx, y + i - 1, bz, LostWorld.FERN_TRUNK.defaultBlockState());
				set(lastX, y + i, lastZ, LostWorld.FERN_TRUNK.defaultBlockState());
			}
			set(bx, y + i, bz, LostWorld.FERN_TRUNK.defaultBlockState());
			lastX = bx;
			lastZ = bz;
		}
		int fronds = 7 + random.nextInt(3);
		double turn = random.nextDouble() * Math.PI;
		for (int i = 0; i < fronds; i++) {
			double b = turn + i * Math.PI * 2 / fronds;
			double reach = 4.5 + random.nextDouble() * 2;
			for (double t = 0; t < reach; t += 0.4) {
				double f = t / reach;
				double rise = 1 + 1.6 * Math.sin(f * 2.2) - 2.6 * f * f * f;
				double wide = f > 0.25 && f < 0.75 ? 0.6 : 0;
				for (double s = -wide; s <= wide; s += 0.6) {
					setIfEmpty(
						(int) Math.floor(tx + Math.cos(b) * t - Math.sin(b) * s),
						y + height + (int) Math.floor(rise),
						(int) Math.floor(tz + Math.sin(b) * t + Math.cos(b) * s),
						FERN_LEAVES);
				}
			}
		}
	}

	/** Blocks fallen from the roof, as under the skylights of Son Doong. */
	private void boulder(int x, int y, int z, Random random) {
		double r = 1.4 + random.nextDouble() * random.nextDouble() * 4.5;
		double flat = 0.6 + random.nextDouble() * 0.5;
		long salt = random.nextLong();
		int reach = (int) r + 2;
		for (int i = -reach; i <= reach; i++) {
			for (int j = -reach; j <= reach; j++) {
				for (int k = -reach; k <= reach; k++) {
					double lump = 0.35 * Noise.at(salt, i * 0.35, k * 0.35, j * 0.35);
					if (Math.sqrt(i * i + j * j + k * k / (flat * flat)) / r + lump < 1) {
						set(x + i, y + k + (int) (r * 0.3), z + j, wall(x + i, y + k, z + j));
					}
				}
			}
		}
	}

	/** A dead giant lying where it fell, draped over the ground and overgrown. */
	private void fallenTrunk(int x, int z, Random random) {
		double a = random.nextDouble() * Math.PI * 2;
		int length = 8 + random.nextInt(8);
		double y = floorAt(x, z) + 1.4;
		double slope = Math.clamp((floorAt(x + Math.cos(a) * length, z + Math.sin(a) * length) + 1.4 - y) / length, -0.5, 0.5);
		Direction.Axis axis = Math.abs(Math.cos(a)) > 0.7 ? Direction.Axis.X : Direction.Axis.Z;
		for (double t = 0; t < length; t += 0.5) {
			ball(x + Math.cos(a) * t, y + slope * t, z + Math.sin(a) * t, 1.5, LostWorld.ANCIENT_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis));
			if (random.nextInt(3) > 0) {
				setIfEmpty((int) Math.floor(x + Math.cos(a) * t), (int) Math.floor(y + slope * t + 1.6), (int) Math.floor(z + Math.sin(a) * t), Blocks.MOSS_CARPET.defaultBlockState());
			}
		}
	}

	private void stalagmite(int x, int y, int z, Random random) {
		int height = 6 + random.nextInt(14);
		double base = 1.4 + height * 0.13;
		for (int k = -3; k < height; k++) {
			double r = base * Math.pow(1 - Math.max(0, k) / (double) height, 0.8) + (k % 4 == 0 ? 0.4 : 0);
			disc(x, y + k, z, r, (random.nextInt(3) == 0 ? Blocks.CALCITE : Blocks.DRIPSTONE_BLOCK).defaultBlockState(), false);
		}
	}

	/** Travertine terraces: warm turquoise pools that climb to one side, each behind a pale rim of its own. */
	private void hotSprings() {
		double[] radius = {12, 8.8, 5.8, 3};
		for (double[] spring : cavern.springs()) {
			if (far(spring[0], spring[1], 18)) {
				continue;
			}
			int x = (int) spring[0];
			int z = (int) spring[1];
			int y = cavern.column(x, z).floor;
			long salt = Noise.hash(cavern.seed, x, 274, z);
			int reach = 17;
			int[][] level = new int[reach * 2 + 1][reach * 2 + 1];
			for (int i = -reach; i <= reach; i++) {
				for (int j = -reach; j <= reach; j++) {
					for (int k = 0; k < radius.length; k++) {
						double px = i - Math.cos(spring[2]) * k * 1.9;
						double pz = j - Math.sin(spring[2]) * k * 1.9;
						double a = Math.atan2(pz, px);
						double r = Noise.hypot(px, pz) + 1.9 * Noise.at(salt + k, Math.cos(a) * 1.5, Math.sin(a) * 1.5) + 0.5 * Noise.at(salt + 9, i * 0.3, j * 0.3);
						if (r < radius[k]) {
							level[i + reach][j + reach] = k + 1;
						}
					}
				}
			}
			for (int i = 1 - reach; i < reach; i++) {
				for (int j = 1 - reach; j < reach; j++) {
					int own = level[i + reach][j + reach];
					if (own == 0 || !inside(x + i, z + j)) {
						continue;
					}
					boolean rim = false;
					for (int p = -1; p <= 1; p++) {
						for (int q = -1; q <= 1; q++) {
							rim |= level[i + reach + p][j + reach + q] < own;
						}
					}
					// Mineral colours run in clean rings: ochre at the foot, white at the source.
					BlockState bed = (own == 1 ? Blocks.SMOOTH_SANDSTONE : own == 2 ? Blocks.SMOOTH_QUARTZ : Blocks.CALCITE).defaultBlockState();
					for (int k = -6; k < own; k++) {
						set(x + i, y + k, z + j, k == own - 1 || k < 0 ? bed : Blocks.SMOOTH_SANDSTONE.defaultBlockState());
					}
					boolean vent = !rim && Noise.rand(salt, i, 2, j) < 0.035 || i == Math.round(Math.cos(spring[2]) * 5.7) && j == Math.round(Math.sin(spring[2]) * 5.7);
					if (vent) {
						set(x + i, y + own - 1, z + j, LostWorld.STEAM_VENT.defaultBlockState());
					}
					set(x + i, y + own, z + j, rim ? (own == 1 ? Blocks.SMOOTH_SANDSTONE : Blocks.CALCITE).defaultBlockState() : WATER);
					for (int k = own + 1; k <= 9; k++) {
						set(x + i, y + k, z + j, k == own + 4 ? LIGHT : AIR);
					}
				}
			}
		}
	}

	private void bush(int x, int y, int z, Random random) {
		double r = 1.8 + random.nextDouble() * 1.4;
		set(x, y + 1, z, WOOD);
		for (int i = (int) -r - 1; i <= r + 1; i++) {
			for (int j = (int) -r - 1; j <= r + 1; j++) {
				for (int k = 0; k <= r; k++) {
					if (i * i + j * j + k * k * 1.8 < r * r) {
						setIfEmpty(x + i, y + 1 + k, z + j, r > 2.6 ? FERN_LEAVES : LEAVES);
					}
				}
			}
		}
	}

	private void mushroom(int x, int y, int z, Random random) {
		int height = 5 + random.nextInt(6);
		double r = 2.5 + random.nextDouble() * 2;
		BlockState cap = (random.nextBoolean() ? Blocks.RED_MUSHROOM_BLOCK : Blocks.BROWN_MUSHROOM_BLOCK).defaultBlockState();
		for (int i = 0; i <= height; i++) {
			set(x, y + i, z, Blocks.MUSHROOM_STEM.defaultBlockState());
		}
		disc(x, y + height + 1, z, r, cap, true);
		disc(x, y + height + 2, z, r - 1.2, cap, true);
		for (int i = -5; i <= 5; i++) {
			for (int j = -5; j <= 5; j++) {
				double d = Noise.hypot(i, j);
				if (d <= r + 0.7 && d > r - 0.5) {
					setIfEmpty(x + i, y + height, z + j, cap);
				}
			}
		}
	}

	private void undergrowth(int x, int z, Column c) {
		if (!c.open() || burnt(c)) {
			return;
		}
		hanging(x, z, c);
		int y = c.floor + 1;
		double roll = Noise.rand(cavern.seed, x, 101, z);
		if (c.zone == Zone.LAKE && c.fluid == Fluid.WATER && c.floor == c.fluidLevel - 1 && Noise.at(cavern.seed + 44, x * 0.08, z * 0.08) > 0.05 && roll < 0.2) {
			set(x, y, z, Blocks.BIG_DRIPLEAF_STEM.defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED, true));
			set(x, y + 1, z, Blocks.BIG_DRIPLEAF.defaultBlockState());
			return;
		}
		if (c.zone == Zone.LAKE && c.fluid == Fluid.WATER) {
			if (roll > 0.72 && c.fluidLevel - c.floor > 1) {
				set(x, y, z, Blocks.SEAGRASS.defaultBlockState());
			}
			if (roll < 0.14 && Noise.at(cavern.seed + 47, x * 0.06, z * 0.06) > 0.2 && isEmpty(get(x, c.fluidLevel + 1, z))) {
				set(x, c.fluidLevel + 1, z, Blocks.LILY_PAD.defaultBlockState());
			}
			return;
		}
		if (c.fluid != Fluid.NONE || !isEmpty(get(x, y, z)) || !isEmpty(get(x, y + 1, z))) {
			return;
		}
		BlockState ground = get(x, c.floor, z);
		boolean soil = ground.is(net.minecraft.tags.BlockTags.DIRT);
		if (!soil || c.zone == Zone.NEST) {
			return;
		}
		double patch = Noise.at(cavern.seed + 42, x * 0.09, z * 0.09);
		double flowers = Noise.at(cavern.seed + 43, x * 0.05, z * 0.05);
		if (roll < 0.10 + Math.max(0, patch) * 0.5) {
			tall(x, y, z, LostWorld.GIANT_FERN);
		} else if (roll < 0.34) {
			set(x, y, z, Blocks.FERN.defaultBlockState());
		} else if (roll < 0.50) {
			set(x, y, z, Blocks.SHORT_GRASS.defaultBlockState());
		} else if (roll < 0.56) {
			set(x, y, z, LostWorld.HORSETAIL.defaultBlockState());
		} else if (roll < 0.60 && ground.is(Blocks.MOSS_BLOCK)) {
			set(x, y, z, Blocks.MOSS_CARPET.defaultBlockState());
		} else if (roll > 0.994) {
			set(x, y, z, LostWorld.SNAPPER_PLANT.defaultBlockState());
		} else if (roll > 0.94 && flowers > 0.15) {
			set(x, y, z, LostWorld.DAWN_BLOOM.defaultBlockState());
		} else if (roll > 0.93) {
			Direction side = Direction.from2DDataValue((int) (Noise.rand(cavern.seed, x, 102, z) * 4));
			set(x, y, z, Blocks.BIG_DRIPLEAF_STEM.defaultBlockState().setValue(BigDripleafStemBlock.FACING, side));
			set(x, y + 1, z, Blocks.BIG_DRIPLEAF.defaultBlockState().setValue(BigDripleafBlock.FACING, side));
		} else if (roll > 0.927) {
			set(x, y, z, Blocks.FLOWERING_AZALEA.defaultBlockState());
		}
	}

	// ---- the chasm and other places worth the trip --------------------------------------------------------------

	/** Small horrors of the chasm floor and its lips. */
	private void dread(int x, int z, Column c) {
		if (c.zone != Zone.CHASM || !c.open() || c.fluid != Fluid.NONE) {
			return;
		}
		int y = c.floor + 1;
		double roll = Noise.rand(cavern.seed, x, 191, z);
		double v = cavern.v(x, z);
		double pit = Noise.hypot(cavern.u(x, z) - cavern.chasmCenter(cavern.plan.rootmaw), v - cavern.plan.rootmaw) * Cavern.RADIUS;
		if (pit < 24) {
			if (c.floor < -44) {
				set(x, c.floor, z, (roll < 0.35 ? Blocks.MYCELIUM : roll < 0.7 ? Blocks.MUDDY_MANGROVE_ROOTS : Blocks.MOSS_BLOCK).defaultBlockState());
				if (pit > 9 && roll > 0.93) {
					set(x, y, z, LostWorld.SNAPPER_PLANT.defaultBlockState());
				}
			}
			return;
		}
		if (c.floor < -46) {
			if (roll < 0.004) {
				set(x, c.floor, z, Blocks.SOUL_SOIL.defaultBlockState());
				set(x, y, z, Blocks.SOUL_FIRE.defaultBlockState());
			} else if (roll < 0.008) {
				set(x, y, z, BONE);
				set(x, y + 1, z, BONE);
				set(x, y + 2, z, Blocks.SKELETON_SKULL.defaultBlockState().setValue(net.minecraft.world.level.block.SkullBlock.ROTATION, (int) (roll * 100000) & 15));
			} else if (roll < 0.03) {
				set(x, y, z, Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, roll < 0.02 ? Direction.Axis.X : Direction.Axis.Z));
			} else if (roll < 0.035) {
				set(x, y, z, Blocks.COBWEB.defaultBlockState());
			}
		} else if (roll < 0.03) {
			// A dead tree clawing out over the drop.
			int height = 3 + (int) (roll * 200);
			double lean = Noise.rand(cavern.seed, x, 192, z) * Math.PI * 2;
			for (int k = 0; k < height && roll < 0.006; k++) {
				double reach = k * k * 0.09;
				set((int) Math.floor(x + 0.5 + Math.cos(lean) * reach), y + k, (int) Math.floor(z + 0.5 + Math.sin(lean) * reach), DEAD_WOOD);
			}
			if (roll >= 0.006 && isEmpty(get(x, y, z))) {
				set(x, y, z, Blocks.DEAD_BUSH.defaultBlockState());
			}
		}
	}

	private boolean mazeOpen(int i, int j) {
		// true: towards the entrance, false: sideways. A binary tree, so every cell can be reached.
		return j == 5 || i > 0 && Noise.rand(cavern.seed, i, 201, j) < 0.5;
	}

	/** Bone maze on the chasm floor: walls of ribs, chests in the dead ends. */
	private void maze() {
		int cell = 7;
		int rows = (int) ((cavern.plan.mazeTo - cavern.plan.mazeFrom) * Cavern.RADIUS / cell);
		for (int lx = 0; lx < 16; lx++) {
			for (int lz = 0; lz < 16; lz++) {
				int x = minX + lx;
				int z = minZ + lz;
				Column c = columns[lx << 4 | lz];
				double v = cavern.v(x, z);
				if (c.zone != Zone.CHASM || c.floor > -44 || v < cavern.plan.mazeFrom || v >= cavern.plan.mazeTo) {
					continue;
				}
				double s = (v - cavern.plan.mazeFrom) * Cavern.RADIUS;
				double t = (cavern.u(x, z) - cavern.chasmCenter(v)) * Cavern.RADIUS + cell * 3;
				int i = (int) (s / cell);
				int j = (int) Math.floor(t / cell);
				if (i >= rows || j < 0 || j > 5) {
					continue;
				}
				double inS = s - i * cell;
				double inT = t - j * cell;
				boolean entry = i == 0 && j == 2;
				boolean back = inS < 1.5 && !(mazeOpen(i, j) && i > 0 || entry);
				boolean side = inT > cell - 1.5 && j < 5 && mazeOpen(i, j);
				boolean post = inS < 1.5 && inT > cell - 1.5;
				if (back || side || post) {
					int height = post ? 11 : 6 + (int) (3 * Noise.rand(cavern.seed, x, 202, z));
					for (int y = c.floor + 1; y <= c.floor + height; y++) {
						double n = Noise.rand(cavern.seed + 203, x, y, z);
						set(x, y, z, post || n < 0.55 ? BONE : n < 0.8 ? Blocks.BLACKSTONE.defaultBlockState() : Blocks.SCULK.defaultBlockState());
					}
					continue;
				}
				if ((int) inS == 4 && (int) inT == 2 && centre(x, z, i, j, cell)) {
					int ways = 1 + (i + 1 < rows && mazeOpen(i + 1, j) ? 1 : 0) + (j > 0 && !mazeOpen(i, j - 1) ? 1 : 0);
					if (ways == 1 && Noise.rand(cavern.seed, i, 204, j) < 0.6) {
						lost(x, c.floor + 1, z);
						chest(x, c.floor + 1, z, "bone_maze");
					} else if (Noise.rand(cavern.seed, i, 205, j) < 0.3) {
						set(x, c.floor + 1, z, Blocks.SOUL_LANTERN.defaultBlockState());
					}
				}
			}
		}
	}

	/** True for exactly one column of a maze cell: the one holding its middle. */
	private boolean centre(int x, int z, int i, int j, int cell) {
		double v = cavern.plan.mazeFrom + (i * cell + 4.5) / Cavern.RADIUS;
		Point p = cavern.toWorld(cavern.chasmCenter(v) + (j * cell + 2.5 - cell * 3) / Cavern.RADIUS, v);
		return (int) Math.floor(p.x()) == x && (int) Math.floor(p.z()) == z;
	}

	void camp(int x, int y, int z, Direction ahead, String table) {
		if (!far(x, z, Camp.REACH)) {
			new Camp(chunk, cavern.seed, x, y, z, ahead, Camp.Style.ICE).bivouac(table, true);
		}
	}

	void chest(int x, int y, int z, String table) {
		if (!inside(x, z)) {
			return;
		}
		BlockPos at = new BlockPos(x, y, z);
		BlockState state = Blocks.CHEST.defaultBlockState();
		chunk.setBlockState(at, state, false);
		set(x, y + 1, z, AIR);
		ChestBlockEntity chest = new ChestBlockEntity(at, state);
		chest.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, LostWorld.id("chests/" + table)), Noise.hash(cavern.seed, x, y, z));
		chunk.setBlockEntity(chest);
	}

	/** Curved basalt horns around Ashfang's ring. The hoard under it stays hidden until its master falls (RisingChest). */
	private void arena() {
		Point p = cavern.toWorld(cavern.plan.arena);
		if (far(p.x(), p.z(), Cavern.ARENA_RADIUS + 14)) {
			return;
		}
		int horns = 14;
		for (int i = 0; i < horns; i++) {
			if (i % 7 == 0) {
				continue;
			}
			double a = i * Math.PI * 2 / horns;
			double height = 15 + 9 * Noise.rand(cavern.seed, i, 211, 0);
			for (double t = 0; t < 1; t += 0.02) {
				double r = Cavern.ARENA_RADIUS + 5 - 11 * t * t;
				double thick = 2.6 * (1 - t) + 0.5;
				ball(p.x() + Math.cos(a) * r, Cavern.ARENA_FLOOR + t * height, p.z() + Math.sin(a) * r, thick,
					((int) (t * 50) % 9 == 4 ? Blocks.MAGMA_BLOCK : (int) (t * 50) % 3 == 0 ? Blocks.BLACKSTONE : Blocks.SMOOTH_BASALT).defaultBlockState());
			}
		}
	}

	/** Abandoned explorer camps in the jungle and hoards on the lava islands. */
	private void camps() {
		for (int i = 0; i < 90; i++) {
			Point p = campAt(i);
			if (far(p.x(), p.z(), Camp.REACH) || !campable(p, i) || crowded(p, i)) {
				continue;
			}
			int x = (int) Math.floor(p.x());
			int z = (int) Math.floor(p.z());
			Direction ahead = Direction.from2DDataValue(i & 3);
			if (i >= 50) {
				new Camp(chunk, cavern.seed, x, floorAt(x, z) + 1, z, ahead, Camp.Style.ASH).bivouac("lava_hoard", true);
			} else {
				new Camp(chunk, cavern.seed, x, floorAt(x, z) + 1, z, ahead, i % 3 == 0 ? Camp.Style.HUNTER : Camp.Style.JUNGLE).pitch("explorer_camp");
			}
		}
	}

	private Point campAt(int i) {
		if (i >= 50) {
			return cavern.toWorld(cavern.plan.lava.u() + 0.2 * (Noise.rand(cavern.seed, i, 223, 0) - 0.5), cavern.plan.lava.v() + 0.2 * (Noise.rand(cavern.seed, i, 224, 0) - 0.5));
		}
		double a = Noise.rand(cavern.seed, i, 221, 0) * Math.PI * 2;
		double r = 0.88 * Math.sqrt(Noise.rand(cavern.seed, i, 222, 0));
		return cavern.toWorld(Math.cos(a) * r, Math.sin(a) * r);
	}

	private boolean campable(Point p, int i) {
		int x = (int) Math.floor(p.x());
		int z = (int) Math.floor(p.z());
		Column c = cavern.column(x, z);
		if (i >= 50) {
			return c.zone == Zone.LAVA && c.fluid == Fluid.NONE && !c.crust && c.floor < Cavern.LAVA_LEVEL + 19 && i % 3 == 0;
		}
		return c.open() && c.zone == Zone.JUNGLE && c.fluid == Fluid.NONE && clearing(x, z, 5) && Math.abs(floorAt(x + 4, z) - floorAt(x - 4, z)) <= 3
			&& Math.abs(floorAt(x, z + 4) - floorAt(x, z - 4)) <= 3;
	}

	/** Another camp stands here already: the one with the lower number keeps the place. */
	private boolean crowded(Point p, int i) {
		for (int k = i < 50 ? 0 : 50; k < i; k++) {
			Point other = campAt(k);
			if (Noise.hypot(other.x() - p.x(), other.z() - p.z()) < (i < 50 ? 26 : 12) && campable(other, k)) {
				return true;
			}
		}
		return false;
	}

	/** Somebody did not find the way out of the maze. */
	private void lost(int x, int y, int z) {
		Block[] things = {Blocks.SOUL_LANTERN, Blocks.SKELETON_SKULL, Blocks.CANDLE, Blocks.COBWEB, Blocks.GRAY_CARPET, Blocks.BROWN_CARPET, Blocks.BONE_BLOCK, Blocks.COBWEB};
		for (int i = 0; i < 8; i++) {
			int bx = x + (int) Math.round(Math.cos(i * Math.PI / 4));
			int bz = z + (int) Math.round(Math.sin(i * Math.PI / 4));
			if (!inside(bx, bz) || !get(bx, y, bz).isAir() || get(bx, y - 1, bz).isAir()) {
				continue;
			}
			BlockState state = things[(i * 3 + Math.floorMod(x, 8)) % 8].defaultBlockState();
			if (state.is(Blocks.CANDLE)) {
				state = state.setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 3).setValue(net.minecraft.world.level.block.CandleBlock.LIT, true);
			}
			set(bx, y, bz, state);
			if (state.getBlock() instanceof net.minecraft.world.level.block.EntityBlock block) {
				chunk.setBlockEntity(block.newBlockEntity(new BlockPos(bx, y, bz), state));
			}
		}
	}

	/** Two camps of those who found the hole, one on each side of the avenue. Pitched last, so that no ice grows through them. */
	private final int[][] gateCamps = new int[2][];

	private void gateCamps() {
		Point s = cavern.shaft;
		for (int i = 0; i < 2; i++) {
			int[] at = gateCamps[i];
			if (at != null && !far(at[0], at[2], Camp.REACH)) {
				new Camp(chunk, cavern.seed, at[0], at[1], at[2], Camp.toward(s.x() - at[0], s.z() - at[2]), Camp.Style.ICE).pitch(i == 0 ? "glacier_entrance" : "glacier_cache");
			}
		}
	}

	/** The way in: an avenue of leaning ice blades and arches that leads up to the hole, with a frozen cache on both sides. */
	private void glacierGate() {
		Point s = cavern.shaft;
		if (far(s.x(), s.z(), 90)) {
			return;
		}
		double turn = Math.atan2(s.z() - cavern.centerZ, s.x() - cavern.centerX);
		double dx = Math.cos(turn);
		double dz = Math.sin(turn);
		for (int i = 0; i < 5; i++) {
			double t = 28 + i * 10;
			double half = 9 + i * 0.8;
			double height = 17 - i * 1.6;
			for (double a = 0; a <= Math.PI; a += 0.025) {
				// Every second arch is broken in the middle.
				if (i % 2 == 1 && Math.abs(a - 1.7) < 0.35) {
					continue;
				}
				double side = Math.cos(a) * half;
				double x = s.x() + dx * t - dz * side;
				double z = s.z() + dz * t + dx * side;
				double y = groundOf(s.x() + dx * t, s.z() + dz * t) + Math.sin(a) * height;
				frozenBall(x, y, z, 1.3 + 1.5 * Math.abs(Math.cos(a)));
			}
		}
		// A crown of great blades behind the ring of broken ice.
		for (int i = 0; i < 16; i++) {
			double a = turn + (i + 1.2) / 17.4 * Math.PI * 2;
			double r = 34 + 9 * Noise.rand(cavern.seed, i, 231, 0);
			double height = 18 + 26 * Noise.rand(cavern.seed, i, 232, 0);
			double px = s.x() + Math.cos(a) * r;
			double pz = s.z() + Math.sin(a) * r;
			double base = groundOf(px, pz);
			for (double k = -4; k < height; k += 0.7) {
				double f = Math.max(0, k) / height;
				double lean = 9 * f * f;
				frozenBall(px + Math.cos(a) * lean, base + k, pz + Math.sin(a) * lean, 4.2 * Math.pow(1 - f, 0.8) + 0.5);
			}
		}
		for (int side = -1; side <= 1; side += 2) {
			// The most level place beside the avenue.
			int bestX = 0;
			int bestZ = 0;
			double least = Double.MAX_VALUE;
			for (int i = 0; i < 6; i++) {
				double t = 50 + i % 3 * 9;
				double off = (21 + i / 3 * 6) * side;
				int x = (int) Math.floor(s.x() + dx * t - dz * off);
				int z = (int) Math.floor(s.z() + dz * t + dx * off);
				double low = groundOf(x, z);
				double high = low;
				for (int k = 0; k < 6; k++) {
					double y = groundOf(x + Math.cos(k * 1.047) * 6, z + Math.sin(k * 1.047) * 6);
					low = Math.min(low, y);
					high = Math.max(high, y);
				}
				if (high - low < least) {
					least = high - low;
					bestX = x;
					bestZ = z;
				}
			}
			gateCamps[(side + 1) / 2] = new int[] {bestX, (int) groundOf(bestX, bestZ) + 1, bestZ};
		}
	}

	/** Surface height outside the cavern: the glacier where there is one, else the level of the entrance itself. */
	double groundOf(double px, double pz) {
		int x = (int) Math.floor(px);
		int z = (int) Math.floor(pz);
		Column c = cavern.column(x, z);
		int natural = cavern.naturalHeight(x, z);
		return c.d < 1 ? Math.max(c.roof, natural) : natural;
	}

	void frozenBall(double cx, double cy, double cz, double r) {
		for (int x = (int) Math.floor(cx - r); x <= cx + r; x++) {
			for (int z = (int) Math.floor(cz - r); z <= cz + r; z++) {
				if (!inside(x, z)) {
					continue;
				}
				for (int y = (int) Math.floor(cy - r); y <= cy + r; y++) {
					if (Noise.hypot(Noise.hypot(x + 0.5 - cx, y + 0.5 - cy), z + 0.5 - cz) <= r) {
						set(x, y, z, frozen(x, y, z));
					}
				}
			}
		}
	}

	private void tall(int x, int y, int z, Block block) {
		set(x, y, z, block.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.LOWER));
		set(x, y + 1, z, block.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER));
	}

	private void hanging(int x, int z, Column c) {
		double roll = Noise.rand(cavern.seed, x, 111, z);
		// Curtains hang in groups with bare rock between them.
		double often = 0.045 * Noise.smooth(0.05, 0.45, Noise.at(cavern.seed + 197, x * 0.045, z * 0.045)) * Noise.smooth(0.7, 0.78, c.d) * c.clear;
		if (c.shaftDist > 14 && roll < often && c.ceil - c.floor > 14) {
			int length = 3 + (int) (Noise.rand(cavern.seed, x, 112, z) * Math.min(20, (c.ceil - c.floor) * 0.5));
			for (int i = 1; i <= length; i++) {
				if (!isEmpty(get(x, c.ceil - i, z))) {
					break;
				}
				boolean last = i == length || !isEmpty(get(x, c.ceil - i - 1, z));
				boolean berries = Noise.rand(cavern.seed, x, 113 + i, z) < 0.15;
				set(x, c.ceil - i, z, (last ? Blocks.CAVE_VINES : Blocks.CAVE_VINES_PLANT).defaultBlockState().setValue(CaveVines.BERRIES, berries));
				if (last) {
					break;
				}
			}
		}
	}

	// ---- animals -----------------------------------------------------------------------------------------------

	private void animals() {
		// Groups of one kind, spread evenly over the whole cavern along a sunflower spiral, so that no place is crowded.
		Object[][] herds = {{LostWorld.TRICERATOPS, 5, 2}, {LostWorld.TYRANNOSAUR, 4, 1}, {LostWorld.IGUANODON, 4, 3}, {LostWorld.PTERANODON, 6, 1}, {LostWorld.PACHYCEPHALOSAURUS, 4, 3}, {LostWorld.BRACHIOSAURUS, 5, 1},
			{LostWorld.DILOPHOSAURUS, 4, 2}, {LostWorld.STEGOSAURUS, 5, 2}, {LostWorld.TROODON, 3, 2}, {LostWorld.ANKYLOSAURUS, 4, 1}, {LostWorld.ARCHAEOPTERYX, 5, 3}, {LostWorld.BARYONYX, 4, 1}, {LostWorld.DIPLODOCUS, 4, 1},
			{LostWorld.DAKOTARAPTOR, 3, 2}, {LostWorld.KENTROSAURUS, 4, 2}, {LostWorld.GUANLONG, 3, 2}};
		int groups = java.util.Arrays.stream(herds).mapToInt(herd -> (int) herd[1]).sum();
		int number = 0;
		for (int round = 0; round < 6; round++) {
			for (Object[] herd : herds) {
				if (round >= (int) herd[1]) {
					continue;
				}
				// Rounds of all kinds one after another keep animals of the same kind apart as well.
				int spot = number++;
				int slot = spot * 29 % groups;
				double a = slot * 2.399963 + 6.283 * Noise.rand(cavern.seed, 5, 123, 0);
				double r = 0.12 + 0.72 * Math.sqrt((slot + 0.5) / groups);
				Point p = cavern.toWorld(Math.cos(a) * r, Math.sin(a) * r);
				if (far(p.x(), p.z(), 12)) {
					continue;
				}
				for (int k = 0; k < (int) herd[2]; k++) {
					@SuppressWarnings("unchecked")
					EntityType<? extends Mob> type = (EntityType<? extends Mob>) herd[0];
					spawn(type, p.x() + 20 * (Noise.rand(cavern.seed, spot, 125, k) - 0.5), p.z() + 20 * (Noise.rand(cavern.seed, spot, 126, k) - 0.5), type == LostWorld.PTERANODON ? 44 : 0);
				}
			}
		}
		// The first ones to be seen, grazing in the valley behind the skeleton bridge.
		for (int k = 0; k < 3; k++) {
			Point p = cavern.besideRift(82 + 24 * k, 26 - 24 * k + 14 * Noise.rand(cavern.seed, k, 285, 0));
			spawn(k == 0 ? LostWorld.ANKYLOSAURUS : LostWorld.DIPLODOCUS, p.x(), p.z(), 0);
		}
		clutches();
		Point nest = cavern.toWorld(cavern.plan.nest.u(), cavern.plan.nest.v() + 0.025);
		spawn(LostWorld.MOSS_MATRIARCH, nest.x(), nest.z(), 0);
		Point ring = cavern.toWorld(cavern.plan.arena);
		spawn(LostWorld.ASHFANG, ring.x(), ring.z(), 0);
		Point pit = cavern.inChasm(cavern.plan.rootmaw);
		spawn(LostWorld.ROOTMAW, pit.x(), pit.z(), 0);
	}

	/** Small nests in the jungle, each watched over by a pair of its own. */
	private void clutches() {
		java.util.List<EntityType<? extends Mob>> parents = java.util.List.of(LostWorld.TRICERATOPS, LostWorld.IGUANODON, LostWorld.STEGOSAURUS, LostWorld.PACHYCEPHALOSAURUS, LostWorld.KENTROSAURUS, LostWorld.DAKOTARAPTOR, LostWorld.ANKYLOSAURUS);
		for (int i = 0; i < 26; i++) {
			double a = Noise.rand(cavern.seed, i, 301, 0) * Math.PI * 2;
			double r = 0.84 * Math.sqrt(Noise.rand(cavern.seed, i, 302, 0));
			Point p = cavern.toWorld(Math.cos(a) * r, Math.sin(a) * r);
			if (far(p.x(), p.z(), 12)) {
				continue;
			}
			int x = (int) Math.floor(p.x());
			int z = (int) Math.floor(p.z());
			Column c = cavern.column(x, z);
			if (!c.open() || c.zone != Zone.JUNGLE || c.fluid != Fluid.NONE || !clearing(x, z, 5) || Math.abs(floorAt(x + 3, z) - floorAt(x - 3, z)) > 2 || Math.abs(floorAt(x, z + 3) - floorAt(x, z - 3)) > 2) {
				continue;
			}
			for (int dx = -3; dx <= 3; dx++) {
				for (int dz = -3; dz <= 3; dz++) {
					double d = Noise.hypot(dx, dz);
					if (d > 3.3) {
						continue;
					}
					for (int k = 1; k < 5; k++) {
						set(x + dx, c.floor + k, z + dz, AIR);
					}
					set(x + dx, c.floor, z + dz, (d < 2 ? Blocks.HAY_BLOCK : Blocks.PACKED_MUD).defaultBlockState());
					if (d >= 2.2) {
						set(x + dx, c.floor + 1, z + dz, (Noise.rand(cavern.seed, x + dx, 303, z + dz) < 0.35 ? Blocks.MOSS_CARPET : Blocks.PACKED_MUD).defaultBlockState());
					}
				}
			}
			for (int k = 0; k < 2 + i % 2; k++) {
				set(x + (k == 1 ? 1 : 0), c.floor + 1, z + (k == 2 ? 1 : 0), LostWorld.DINO_EGG.defaultBlockState());
			}
			for (int k = 0; k < 2; k++) {
				int px = x + (k == 0 ? 6 : -6);
				int pz = z + (k == 0 ? 3 : -2);
				if (inside(px, pz) && create(parents.get(i % parents.size())) instanceof com.lostworld.entity.Dinosaur parent) {
					parent.moveTo(px + 0.5, floorAt(px, pz) + 1, pz + 0.5, (float) (a * 57), 0);
					parent.setNest(new BlockPos(x, c.floor + 1, z));
					add(parent);
				}
			}
		}
	}

	private void spawn(EntityType<? extends Mob> type, double px, double pz, int above) {
		int x = (int) Math.floor(px);
		int z = (int) Math.floor(pz);
		if (!inside(x, z)) {
			return;
		}
		Column c = columns[x - minX << 4 | z - minZ];
		boolean ground = c.zone == Zone.JUNGLE || c.zone == Zone.NEST || burnt(c) && type == LostWorld.ASHFANG || type == LostWorld.ROOTMAW;
		if (!c.open() || c.ceil - c.floor < above + 12 || above == 0 && !ground) {
			return;
		}
		Mob mob = create(type);
		mob.moveTo(x + 0.5, c.floor + 1 + above, z + 0.5, RandomSource.create(cavern.seed + x).nextFloat() * 360, 0);
		if (mob instanceof com.lostworld.entity.Dinosaur one) {
			one.rollAlpha();
		}
		add(mob);
	}

	Mob create(EntityType<? extends Mob> type) {
		return java.util.Objects.requireNonNull(type.create(region.getLevel()));
	}

	void add(Mob mob) {
		mob.setPersistenceRequired();
		chunk.addEntity(mob);
	}

}
