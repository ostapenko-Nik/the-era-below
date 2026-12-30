package com.lostworld.world;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import com.lostworld.LostWorld;
import com.lostworld.Sky;
import com.lostworld.world.SkyShape.Isle;
import com.lostworld.world.SkyShape.Kind;
import com.lostworld.world.SkyShape.Spring;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Draws the upper tier, one chunk at a time. New land gets it as it is made; in caverns explored long ago each island grows, chunk by
 * chunk, when somebody comes within sight for the first time. Only air, leaves and vines give way.
 */
public final class SkyBuilder {
	private static final BlockState LEAVES = LostWorld.ANCIENT_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
	private static final BlockState LIGHT = Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 13);
	private static final double SIGHT = 210;

	/** One chunk to draw on. Whatever falls outside is dropped. */
	interface Canvas {
		boolean inside(int x, int z);

		BlockState get(BlockPos pos);

		void set(BlockPos pos, BlockState state);

		void chest(BlockPos pos, String table);

		void add(EntityType<? extends Mob> type, Vec3 at, float yaw);
	}

	private final Canvas canvas;
	private final SkyShape shape;
	private final int minX;
	private final int minZ;

	private SkyBuilder(Canvas canvas, SkyShape shape, ChunkPos chunk) {
		this.canvas = canvas;
		this.shape = shape;
		this.minX = chunk.getMinBlockX();
		this.minZ = chunk.getMinBlockZ();
	}

	/** Everything of the upper tier that belongs into this chunk. */
	static void paint(Canvas canvas, SkyShape shape, ChunkPos chunk) {
		SkyBuilder one = new SkyBuilder(canvas, shape, chunk);
		for (Isle isle : shape.isles) {
			if (one.near(isle.x, isle.z, isle.radius * 1.4 + 8)) {
				one.isle(isle);
			}
		}
		for (Isle[] pair : shape.bridges) {
			one.bridge(pair[0], pair[1]);
		}
		for (Isle isle : shape.ladders) {
			if (one.near(isle.x, isle.z, isle.radius + 24)) {
				one.ladder(isle);
			}
		}
		for (Spring spring : shape.springs) {
			if (one.near(spring.x(), spring.z(), 5)) {
				one.spring(spring);
			}
		}
	}

	private boolean near(double x, double z, double reach) {
		return x + reach >= minX && x - reach <= minX + 16 && z + reach >= minZ && z - reach <= minZ + 16;
	}

	// ---- strokes -----------------------------------------------------------------------------------------------

	private static boolean gives(BlockState there) {
		return there.isAir() || there.is(Blocks.LIGHT) || there.is(LostWorld.FOLIAGE) || there.is(Blocks.VINE) || there.is(Blocks.CAVE_VINES) || there.is(Blocks.CAVE_VINES_PLANT);
	}

	private void put(int x, int y, int z, BlockState state) {
		if (canvas.inside(x, z)) {
			BlockPos pos = new BlockPos(x, y, z);
			if (gives(canvas.get(pos))) {
				canvas.set(pos, state);
			}
		}
	}

	private void free(int x, int y, int z, BlockState state) {
		if (canvas.inside(x, z)) {
			BlockPos pos = new BlockPos(x, y, z);
			if (canvas.get(pos).isAir()) {
				canvas.set(pos, state);
			}
		}
	}

	private void wood(double cx, double cy, double cz, double thick, Direction.Axis axis) {
		// Never so thin that it falls apart into single blocks.
		double r = Math.max(0.9, thick);
		if (!near(cx, cz, r + 1)) {
			return;
		}
		BlockState root = Sky.VAULT_ROOT.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
		for (int x = (int) Math.floor(cx - r); x <= cx + r; x++) {
			for (int z = (int) Math.floor(cz - r); z <= cz + r; z++) {
				for (int y = (int) Math.floor(cy - r); y <= cy + r; y++) {
					if (Noise.hypot(Noise.hypot(x + 0.5 - cx, z + 0.5 - cz), y + 0.5 - cy) <= r) {
						put(x, y, z, root);
					}
				}
			}
		}
	}

	private static Direction.Axis lies(Vec3 way) {
		return Math.abs(way.y) > 0.7 * way.length() ? Direction.Axis.Y : Math.abs(way.x) > Math.abs(way.z) ? Direction.Axis.X : Direction.Axis.Z;
	}

	/** A root through these points, thick at the first and thinner at the last. */
	private void root(Vec3 a, Vec3 bend, Vec3 b, double from, double to) {
		int steps = (int) (a.distanceTo(bend) + bend.distanceTo(b)) + 1;
		Vec3 before = a;
		for (int i = 0; i <= steps; i++) {
			double t = (double) i / steps;
			Vec3 at = a.scale((1 - t) * (1 - t)).add(bend.scale(2 * t * (1 - t))).add(b.scale(t * t));
			wood(at.x, at.y, at.z, from + (to - from) * t, lies(at.subtract(before).add(0, 1e-4, 0)));
			before = at;
		}
	}

	// ---- islands -----------------------------------------------------------------------------------------------

	private void isle(Isle isle) {
		boolean bare = isle.kind == Kind.CROWN;
		Random random = new Random(isle.seed);
		for (int x = minX; x < minX + 16; x++) {
			for (int z = minZ; z < minZ + 16; z++) {
				double d = isle.at(x, z);
				if (d >= 1) {
					continue;
				}
				int top = isle.top(x, z, d);
				int bottom = Math.min(top - 1, isle.bottom(x, z, d));
				for (int y = bottom; y <= top; y++) {
					put(x, y, z, stuff(isle, x, y, z, top, bottom, bare));
				}
				dress(isle, x, z, d, top, bottom, bare);
			}
		}
		hold(isle, random);
		switch (isle.kind) {
			case CROWN -> crown(isle);
			case ROOST -> roost(isle, random);
			case BELL -> bell(isle);
			case GARDEN -> garden(isle, random);
		}
	}

	private static BlockState stuff(Isle isle, int x, int y, int z, int top, int bottom, boolean bare) {
		double rot = Noise.rand(isle.seed, x, y, z);
		double vein = Noise.at(isle.seed + 9, x * 0.11 + y * 0.05, z * 0.11 - y * 0.07);
		// Rock above, ice beneath: the ice froze to the roots, the rock came down on it.
		int ice = bottom + 2 + (int) ((top - bottom) * (0.42 + 0.3 * vein));
		if (y == top) {
			return bare ? (rot < 0.3 ? Blocks.COBBLED_DEEPSLATE : rot < 0.55 ? Blocks.TUFF : rot < 0.7 ? Blocks.MOSS_BLOCK : Blocks.STONE).defaultBlockState() : (vein > 0.2 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK).defaultBlockState();
		}
		if (y > top - 3 && !bare) {
			return Blocks.ROOTED_DIRT.defaultBlockState();
		}
		if (y < ice) {
			return y < bottom + 2 ? Blocks.BLUE_ICE.defaultBlockState() : rot < 0.16 ? LostWorld.CLEAR_ICE.defaultBlockState() : LostWorld.ANCIENT_ICE.defaultBlockState();
		}
		return (rot < 0.018 ? LostWorld.AMBERITE_ORE : vein > 0.34 ? Blocks.TUFF : Blocks.STONE).defaultBlockState();
	}

	private void dress(Isle isle, int x, int z, double d, int top, int bottom, boolean bare) {
		double rot = Noise.rand(isle.seed + 5, x, 0, z);
		if (Math.floorMod(x, 6) == 0 && Math.floorMod(z, 6) == 0) {
			free(x, top + 5, z, LIGHT);
			free(x, bottom - 4, z, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 9));
		}
		if (!bare && d < 0.94 && isle.to(x, z) > 3) {
			BlockState plant = rot < 0.13 ? Blocks.SHORT_GRASS.defaultBlockState() : rot < 0.2 ? Blocks.FERN.defaultBlockState() : rot < 0.225 ? Blocks.AZALEA.defaultBlockState() : rot < 0.24 ? Blocks.FLOWERING_AZALEA.defaultBlockState()
				: rot < 0.26 ? LostWorld.DAWN_BLOOM.defaultBlockState() : rot < 0.33 ? Blocks.MOSS_CARPET.defaultBlockState() : null;
			if (plant != null) {
				free(x, top + 1, z, plant);
			}
		}
		// Hairs and berries under the rim.
		if (d > 0.45 && rot > 0.9) {
			int length = 3 + (int) (Noise.rand(isle.seed + 6, x, 0, z) * 11);
			boolean berries = rot > 0.965;
			for (int k = 1; k <= length; k++) {
				BlockState hair = berries ? (k == length ? Blocks.CAVE_VINES : Blocks.CAVE_VINES_PLANT).defaultBlockState().setValue(CaveVines.BERRIES, Noise.rand(isle.seed + 7, x, k, z) < 0.35) : Sky.ROOT_HAIR.defaultBlockState();
				free(x, bottom - k, z, hair);
			}
		}
	}

	/** Roots as thick as trees come out of the dome, clasp the island and end in the air below it. */
	private void hold(Isle isle, Random random) {
		int roots = isle.radius > 15 ? 5 : 3;
		double turn = random.nextDouble() * Math.PI * 2;
		for (int i = 0; i < roots; i++) {
			double a = turn + (i + random.nextDouble() * 0.4) * Math.PI * 2 / roots;
			double out = isle.radius * (0.86 + random.nextDouble() * 0.12);
			double lean = isle.radius * (0.3 + random.nextDouble() * 0.5);
			Vec3 rim = new Vec3(isle.x + Math.cos(a) * out, isle.y + 1, isle.z + Math.sin(a) * out);
			Vec3 dome = new Vec3(isle.x + Math.cos(a + 0.5) * lean, isle.ceil + 7, isle.z + Math.sin(a + 0.5) * lean);
			double thick = isle.radius > 15 ? 2.3 : 1.7;
			root(dome, new Vec3(rim.x * 1.0 + Math.cos(a) * 5, (isle.y + isle.ceil) / 2.0, rim.z + Math.sin(a) * 5), rim, thick, thick * 0.75);
			// Around the edge and under the ice.
			Vec3 under = new Vec3(isle.x + Math.cos(a + 0.3) * isle.radius * 0.6, isle.y - isle.radius * 0.7, isle.z + Math.sin(a + 0.3) * isle.radius * 0.6);
			root(rim, new Vec3(isle.x + Math.cos(a) * isle.radius * 1.22, isle.y - isle.radius * 0.4, isle.z + Math.sin(a) * isle.radius * 1.22), under, thick * 0.75, 0.8);
			root(under, under.add(Math.cos(a) * 3, -5, Math.sin(a) * 3), under.add(Math.cos(a + 1) * 4, -11 - random.nextInt(7), Math.sin(a + 1) * 4), 0.8, 0.5);
		}
	}

	private int ground(Isle isle, double x, double z) {
		int bx = (int) Math.floor(x);
		int bz = (int) Math.floor(z);
		return isle.top(bx, bz, isle.at(bx, bz));
	}

	/** A ring of standing stones around a nest of broken wood, burnt by lightning. */
	private void crown(Isle isle) {
		for (int i = 0; i < 9; i++) {
			double a = i * Math.PI * 2 / 9 + 0.2;
			double x = isle.x + Math.cos(a) * 16;
			double z = isle.z + Math.sin(a) * 16;
			int y = ground(isle, x, z);
			int high = 5 + (int) (Noise.rand(isle.seed, i, 7, 7) * 6);
			for (int k = 0; k <= high; k++) {
				double r = 1.7 * (1 - 0.55 * k / high);
				for (int dx = -2; dx <= 2; dx++) {
					for (int dz = -2; dz <= 2; dz++) {
						double lean = k * 0.16;
						if (Noise.hypot(dx, dz) <= r) {
							put((int) Math.floor(x - Math.cos(a) * lean) + dx, y + k, (int) Math.floor(z - Math.sin(a) * lean) + dz, (k > high - 2 ? Blocks.WAXED_EXPOSED_CUT_COPPER : k % 4 == 3 ? Blocks.POLISHED_BASALT : Blocks.SMOOTH_BASALT).defaultBlockState());
						}
					}
				}
			}
		}
		nest(isle, 5.4);
		for (int side = -1; side <= 1; side += 2) {
			BlockPos at = new BlockPos(isle.x + side * 8, ground(isle, isle.x + side * 8, isle.z) + 1, isle.z);
			if (side < 0) {
				canvas.chest(at, "storm_nest");
			} else {
				put(at.getX(), at.getY(), at.getZ(), Blocks.LIGHTNING_ROD.defaultBlockState());
			}
		}
		canvas.add(Sky.STORMCREST, new Vec3(isle.x + 0.5, isle.y + 3, isle.z + 0.5), (float) (Noise.rand(isle.seed, 3, 3, 3) * 360));
	}

	private void nest(Isle isle, double r) {
		for (int x = (int) -r - 1; x <= r + 1; x++) {
			for (int z = (int) -r - 1; z <= r + 1; z++) {
				double far = Noise.hypot(x, z);
				double rot = Noise.rand(isle.seed + 8, x, 0, z);
				int y = ground(isle, isle.x + x, isle.z + z);
				if (far < r - 1.6) {
					put(isle.x + x, y + 1, isle.z + z, (rot < 0.5 ? Blocks.MOSS_CARPET : Blocks.BROWN_CARPET).defaultBlockState());
				} else if (far < r + 0.3) {
					for (int k = 1; k <= (rot < 0.6 ? 2 : 1); k++) {
						put(isle.x + x, y + k, isle.z + z, rot < 0.24 ? Blocks.HAY_BLOCK.defaultBlockState() : Sky.VAULT_ROOT.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Math.abs(x) > Math.abs(z) ? Direction.Axis.Z : Direction.Axis.X));
					}
				}
			}
		}
	}

	private void roost(Isle isle, Random random) {
		nest(isle, 4.6);
		for (int i = 0; i < 3; i++) {
			double a = random.nextDouble() * Math.PI * 2;
			tree(isle, isle.x + Math.cos(a) * 13, isle.z + Math.sin(a) * 13, 6 + random.nextInt(4), random);
		}
		double a = random.nextDouble() * Math.PI * 2;
		int x = (int) Math.floor(isle.x + Math.cos(a) * 9);
		int z = (int) Math.floor(isle.z + Math.sin(a) * 9);
		canvas.chest(new BlockPos(x, ground(isle, x, z) + 1, z), "sky_roost");
		for (int side = -1; side <= 1; side += 2) {
			canvas.add(Sky.QUETZALCOATLUS, new Vec3(isle.x + side * 6 + 0.5, isle.y + 3.5, isle.z + side * 5 + 0.5), random.nextFloat() * 360);
		}
	}

	/** A stone frame with the bell, on a round floor. */
	private void bell(Isle isle) {
		for (int x = -4; x <= 4; x++) {
			for (int z = -4; z <= 4; z++) {
				if (Noise.hypot(x, z) < 4.4 && canvas.inside(isle.x + x, isle.z + z)) {
					for (int k = 0; k < 4; k++) {
						canvas.set(new BlockPos(isle.x + x, isle.y + 2 + k, isle.z + z), Blocks.CAVE_AIR.defaultBlockState());
					}
					canvas.set(new BlockPos(isle.x + x, isle.y + 1, isle.z + z), (Noise.hypot(x, z) > 3.4 ? Blocks.POLISHED_TUFF : Noise.rand(isle.seed, x, 4, z) < 0.3 ? Blocks.MOSS_BLOCK : Blocks.TUFF_BRICKS).defaultBlockState());
				}
			}
		}
		for (int side = -1; side <= 1; side += 2) {
			for (int k = 0; k < 4; k++) {
				put(isle.x + side * 2, isle.y + 2 + k, isle.z, Blocks.TUFF_BRICK_WALL.defaultBlockState());
			}
		}
		for (int k = -2; k <= 2; k++) {
			put(isle.x + k, isle.y + 6, isle.z, Sky.VAULT_ROOT.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
		}
		if (canvas.inside(isle.x, isle.z)) {
			canvas.set(new BlockPos(isle.x, isle.y + 5, isle.z), Sky.RACE_BELL.defaultBlockState());
		}
		Random random = new Random(isle.seed + 31);
		for (int i = 0; i < 4; i++) {
			double a = i * 1.57 + 0.8;
			tree(isle, isle.x + Math.cos(a) * 11, isle.z + Math.sin(a) * 11, 5 + random.nextInt(4), random);
		}
	}

	private void garden(Isle isle, Random random) {
		int trees = 1 + random.nextInt(3);
		for (int i = 0; i < trees; i++) {
			double a = random.nextDouble() * Math.PI * 2;
			double r = isle.radius * (0.2 + random.nextDouble() * 0.45);
			tree(isle, isle.x + Math.cos(a) * r, isle.z + Math.sin(a) * r, 4 + random.nextInt(5), random);
		}
		if (isle.index % 2 == 0) {
			canvas.chest(new BlockPos(isle.x, ground(isle, isle.x, isle.z) + 1, isle.z), "sky_garden");
		}
	}

	private void tree(Isle isle, double tx, double tz, int high, Random random) {
		int x = (int) Math.floor(tx);
		int z = (int) Math.floor(tz);
		double leanX = (random.nextDouble() - 0.5) * 3;
		double leanZ = (random.nextDouble() - 0.5) * 3;
		long salt = random.nextLong();
		if (isle.at(x, z) > 0.86) {
			return;
		}
		int y = ground(isle, x, z);
		for (int k = 1; k <= high; k++) {
			double f = (double) k / high;
			put((int) Math.floor(x + 0.5 + leanX * f * f), y + k, (int) Math.floor(z + 0.5 + leanZ * f * f), LostWorld.ANCIENT_WOOD.defaultBlockState());
		}
		double r = 2.4 + high * 0.17;
		for (int dx = (int) -r - 2; dx <= r + 2; dx++) {
			for (int dz = (int) -r - 2; dz <= r + 2; dz++) {
				for (int dy = -1; dy <= 2; dy++) {
					double far = Noise.hypot(Noise.hypot(dx - leanX, dz - leanZ) / r, (dy - 0.3) / 2.2);
					if (far < 1 && Noise.rand(salt, dx, dy, dz) > 0.13) {
						put(x + dx, y + high + dy, z + dz, LEAVES);
					}
				}
			}
		}
	}

	// ---- between them ------------------------------------------------------------------------------------------

	/** A root one can walk along, sagging in the middle. */
	private void bridge(Isle a, Isle b) {
		double far = a.to(b.x, b.z);
		if (!near((a.x + b.x) / 2.0, (a.z + b.z) / 2.0, far / 2 + 4)) {
			return;
		}
		double ux = (b.x - a.x) / far;
		double uz = (b.z - a.z) / far;
		double from = a.radius * 0.8;
		double to = far - b.radius * 0.8;
		double ya = ground(a, a.x + ux * from, a.z + uz * from) - 0.6;
		double yb = ground(b, b.x - ux * b.radius * 0.8, b.z - uz * b.radius * 0.8) - 0.6;
		Direction.Axis axis = Math.abs(ux) > Math.abs(uz) ? Direction.Axis.X : Direction.Axis.Z;
		for (double s = from; s <= to; s += 0.6) {
			double t = (s - from) / (to - from);
			double y = ya + (yb - ya) * t - 4.4 * Math.sin(t * Math.PI);
			double x = a.x + ux * s - uz * 2.5 * Math.sin(t * 7 + a.index);
			double z = a.z + uz * s + ux * 2.5 * Math.sin(t * 7 + a.index);
			wood(x, y, z, 1.75, axis);
			int bx = (int) Math.floor(x);
			int bz = (int) Math.floor(z);
			double rot = Noise.rand(a.seed, bx, 11, bz);
			if (rot < 0.2) {
				for (int k = 2; k < 4 + rot * 40; k++) {
					free(bx, (int) Math.floor(y) - k, bz, Sky.ROOT_HAIR.defaultBlockState());
				}
			}
		}
	}

	/** The long way up: a root from the ground to the rim with hair to hold on to. */
	private void ladder(Isle isle) {
		double a = Noise.rand(isle.seed, 21, 0, 0) * Math.PI * 2;
		double out = isle.radius * 0.93;
		int top = isle.y + 1;
		for (int y = isle.floor - 14; y <= top; y++) {
			double t = (double) (y - isle.floor) / (top - isle.floor);
			double way = out + 9 * (1 - t) * (1 - t);
			double x = isle.x + Math.cos(a) * way + 1.6 * Math.sin(t * 6);
			double z = isle.z + Math.sin(a) * way + 1.6 * Math.cos(t * 5);
			wood(x, y + 0.5, z, 1.5 + 1.1 * (1 - t) * (1 - t), Direction.Axis.Y);
			// A curtain two deep on the outer side, so that hands find it wherever the root bends.
			for (int i = 1; i <= 4; i++) {
				for (int j = -1; j <= 1; j++) {
					double hx = x + Math.cos(a) * i - Math.sin(a) * j;
					double hz = z + Math.sin(a) * i + Math.cos(a) * j;
					if (y > isle.floor - 6 && y < top + 2) {
						free((int) Math.floor(hx), y, (int) Math.floor(hz), Sky.ROOT_HAIR.defaultBlockState());
					}
				}
			}
		}
	}

	private void spring(Spring spring) {
		for (int x = -3; x <= 3; x++) {
			for (int z = -3; z <= 3; z++) {
				if (Noise.hypot(x, z) > 3.3 || !canvas.inside(spring.x() + x, spring.z() + z)) {
					continue;
				}
				for (int y = spring.y() + 3; y >= spring.y() - 4; y--) {
					BlockPos pos = new BlockPos(spring.x() + x, y, spring.z() + z);
					BlockState there = canvas.get(pos);
					if (there.is(net.minecraft.tags.BlockTags.DIRT) || there.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD) || there.is(Blocks.MOSS_BLOCK) || there.is(Blocks.GRAVEL) || there.is(Blocks.BASALT) || there.is(Blocks.BLACKSTONE) || there.is(Blocks.MAGMA_BLOCK)) {
						canvas.set(pos, (Noise.rand(spring.x(), x, 5, z) < 0.62 ? Sky.WIND_VENT : Blocks.SMOOTH_BASALT).defaultBlockState());
						for (int up = 1; up < 4; up++) {
							if (gives(canvas.get(pos.above(up))) || !canvas.get(pos.above(up)).blocksMotion()) {
								canvas.set(pos.above(up), Blocks.CAVE_AIR.defaultBlockState());
							}
						}
						break;
					}
				}
			}
		}
	}

	// ---- in land that was there before -------------------------------------------------------------------------

	/** Chunks whose upper tier has been looked after. */
	private static final class Done extends SavedData {
		final Set<Long> chunks = new HashSet<>();

		static Done of(ServerLevel level) {
			return level.getDataStorage().computeIfAbsent(new Factory<>(Done::new, Done::load, null), "lostworld_sky");
		}

		private static Done load(CompoundTag tag, HolderLookup.Provider registries) {
			Done done = new Done();
			for (long key : tag.getLongArray("Chunks")) {
				done.chunks.add(key);
			}
			return done;
		}

		@Override
		public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
			tag.putLongArray("Chunks", chunks.stream().mapToLong(Long::longValue).toArray());
			return tag;
		}
	}

	private static final Deque<ChunkPos> QUEUE = new ArrayDeque<>();

	public static void forget() {
		QUEUE.clear();
	}

	/** Looks for islands around the players that are not there yet. */
	public static void look(ServerLevel level) {
		CavernLocator locator = level.getChunkSource().getGenerator().getBiomeSource() instanceof CavernHost host ? host.lostworld$getLocator() : null;
		if (locator == null || !QUEUE.isEmpty()) {
			return;
		}
		Done done = Done.of(level);
		for (ServerPlayer player : level.players()) {
			Cavern cavern = player.getY() > 90 ? null : locator.near(player.getBlockX(), player.getBlockZ(), 0);
			if (cavern == null) {
				continue;
			}
			SkyShape shape = SkyShape.of(cavern);
			for (Isle isle : shape.isles) {
				// The roots and springs of an island reach a little further than itself, and so do half the bridges.
				int reach = isle.radius + 32;
				if (isle.to(player.getX(), player.getZ()) > SIGHT) {
					continue;
				}
				for (int cx = isle.x - reach >> 4; cx <= isle.x + reach >> 4; cx++) {
					for (int cz = isle.z - reach >> 4; cz <= isle.z + reach >> 4; cz++) {
						if (!done.chunks.contains(ChunkPos.asLong(cx, cz)) && level.hasChunk(cx, cz)) {
							QUEUE.add(new ChunkPos(cx, cz));
							done.chunks.add(ChunkPos.asLong(cx, cz));
							done.setDirty();
						}
					}
				}
			}
		}
	}

	/** One chunk at a time. */
	public static void work(ServerLevel level) {
		ChunkPos chunk = QUEUE.poll();
		if (chunk == null) {
			return;
		}
		CavernLocator locator = ((CavernHost) level.getChunkSource().getGenerator().getBiomeSource()).lostworld$getLocator();
		Cavern cavern = locator.near(chunk.getMiddleBlockX(), chunk.getMiddleBlockZ(), 0);
		if (cavern == null || !level.hasChunk(chunk.x, chunk.z)) {
			Done.of(level).chunks.remove(chunk.toLong());
			return;
		}
		SkyShape shape = SkyShape.of(cavern);
		if (!built(level, shape, chunk)) {
			paint(new Live(level, chunk, cavern.seed), shape, chunk);
		}
	}

	/** Whether this chunk came with its piece of the upper tier: then there is rock where an island should be. */
	private static boolean built(ServerLevel level, SkyShape shape, ChunkPos chunk) {
		int there = 0;
		int looked = 0;
		for (Isle isle : shape.isles) {
			for (int x = chunk.getMinBlockX() + 1; x <= chunk.getMaxBlockX(); x += 4) {
				for (int z = chunk.getMinBlockZ() + 1; z <= chunk.getMaxBlockZ(); z += 4) {
					double d = isle.at(x, z);
					if (d < 0.8) {
						looked++;
						there += level.getBlockState(new BlockPos(x, isle.top(x, z, d) - 1, z)).blocksMotion() ? 1 : 0;
					}
				}
			}
		}
		return looked > 0 && there * 2 > looked;
	}

	private record Live(ServerLevel level, ChunkPos chunk, long seed) implements Canvas {
		@Override
		public boolean inside(int x, int z) {
			return x >> 4 == chunk.x && z >> 4 == chunk.z;
		}

		@Override
		public BlockState get(BlockPos pos) {
			return level.getBlockState(pos);
		}

		@Override
		public void set(BlockPos pos, BlockState state) {
			level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		}

		@Override
		public void chest(BlockPos pos, String table) {
			if (inside(pos.getX(), pos.getZ()) && gives(level.getBlockState(pos))) {
				set(pos, Blocks.CHEST.defaultBlockState());
				if (level.getBlockEntity(pos) instanceof ChestBlockEntity chest) {
					chest.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, LostWorld.id("chests/" + table)), Noise.hash(seed, pos.getX(), pos.getY(), pos.getZ()));
				}
			}
		}

		@Override
		public void add(EntityType<? extends Mob> type, Vec3 at, float yaw) {
			if (inside((int) Math.floor(at.x), (int) Math.floor(at.z)) && level.getEntitiesOfClass(Mob.class, new AABB(at, at).inflate(3), one -> one.getType() == type).isEmpty()) {
				Mob mob = type.create(level);
				if (mob != null) {
					mob.moveTo(at.x, at.y, at.z, yaw, 0);
					mob.setPersistenceRequired();
					level.addFreshEntity(mob);
				}
			}
		}
	}
}
