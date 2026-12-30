package com.lostworld.world;

import java.util.List;

import com.lostworld.LostWorld;
import com.lostworld.entity.Dinosaur;
import com.lostworld.world.Cavern.Point;

import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;

/** What the ice sheet has swallowed: a ship, research huts, watchtowers, shrines, and beasts frozen whole. */
public final class GlacierBuilder {
	private static final BlockState AIR = Blocks.AIR.defaultBlockState();
	private static final BlockState SNOW = Blocks.SNOW_BLOCK.defaultBlockState();
	private static final BlockState PLANKS = Blocks.SPRUCE_PLANKS.defaultBlockState();
	private static final BlockState DARK = Blocks.DARK_OAK_PLANKS.defaultBlockState();
	private static final BlockState LOG = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();

	/** A frozen animal: half the length and half the width of the block of ice around it. */
	private record Prey(EntityType<? extends Mob> type, double length, double width) {
	}

	private static final List<Prey> PREY = List.of(new Prey(LostWorld.MAMMOTH, 9, 3.6), new Prey(LostWorld.TYRANNOSAUR, 13.5, 3.8), new Prey(LostWorld.TRICERATOPS, 9, 3.8),
		new Prey(LostWorld.MAMMOTH, 9, 3.6), new Prey(LostWorld.DILOPHOSAURUS, 7.5, 2.6), new Prey(LostWorld.ANKYLOSAURUS, 10, 4.2), new Prey(LostWorld.BARYONYX, 11.6, 3.4),
		new Prey(LostWorld.PACHYCEPHALOSAURUS, 7, 2.6));

	@FunctionalInterface
	private interface Shape {
		/** The block at a place given in the site's own axes, or null to leave the world as it is. */
		BlockState at(double along, double up, double across, int x, int y, int z);
	}

	private final CavernBuilder builder;
	private final Cavern cavern;
	private final long seed;

	GlacierBuilder(CavernBuilder builder, Cavern cavern) {
		this.builder = builder;
		this.cavern = cavern;
		this.seed = cavern.seed;
	}

	void run() {
		caves();
		int number = 0;
		for (Cavern.Site site : cavern.sites()) {
			number++;
			if (builder.far(site.x(), site.z(), 32)) {
				continue;
			}
			int base = (int) Math.floor(builder.groundOf(site.x(), site.z()));
			switch (site.kind()) {
				case SHIP -> ship(site, base);
				case STATION -> station(site, base);
				case TOWER -> tower(site, base);
				case SHRINE -> shrine(site, base);
				case BEAST -> beast(site, base, number);
				case BONES -> {
					double x2 = site.x() + Math.cos(site.turn()) * 21;
					double z2 = site.z() + Math.sin(site.turn()) * 21;
					builder.skeleton(site.x(), base + 5, site.z(), x2, builder.groundOf(x2, z2) + 5, z2, 7, false);
				}
				case ARCH -> arch(site);
			}
		}
	}

	// ---- caves in the ice --------------------------------------------------------------------------------------

	private static final int HALL_CELL = 44;
	private static final List<Prey> SMALL_PREY = List.of(new Prey(LostWorld.MAMMOTH, 9, 3.6), new Prey(LostWorld.DAKOTARAPTOR, 6, 2.2), new Prey(LostWorld.GUANLONG, 4.6, 1.8), new Prey(LostWorld.PACHYCEPHALOSAURUS, 7, 2.6),
		new Prey(LostWorld.KENTROSAURUS, 6.4, 2.4), new Prey(LostWorld.DILOPHOSAURUS, 7.5, 2.6), new Prey(LostWorld.TROODON, 3.4, 1.4));

	/** A chamber in the ice: middle, level of its floor, thickness of the ice around it. */
	private record Hall(double x, double z, double y, int cx, int cz) {
	}

	/** Null where the ice is too thin to hide anything. */
	private static Hall hall(Cavern cavern, long seed, int cx, int cz) {
		double x = (cx + 0.25 + 0.5 * Noise.rand(seed, cx, 311, cz)) * HALL_CELL;
		double z = (cz + 0.25 + 0.5 * Noise.rand(seed, cx, 312, cz)) * HALL_CELL;
		int ix = (int) Math.floor(x);
		int iz = (int) Math.floor(z);
		Cavern.Column c = cavern.column(ix, iz);
		if (c.d > 0.9 || cavern.peak(ix, iz) > 0 || Noise.hypot(x - cavern.shaft.x(), z - cavern.shaft.z()) < 60) {
			return null;
		}
		int ground = cavern.naturalHeight(ix, iz);
		int roof = c.roof;
		// The highest point of the vault below decides, or half of the chamber would end up under its floor.
		for (int i = 0; i < 13; i++) {
			double r = i == 0 ? 0 : i < 7 ? 5 : 10;
			Cavern.Column by = cavern.column((int) Math.floor(x + Math.cos(i * 1.047) * r), (int) Math.floor(z + Math.sin(i * 1.047) * r));
			if (by.open()) {
				ground = Math.max(ground, by.ceil + 5);
			}
			roof = Math.min(roof, by.roof);
		}
		return roof - ground < 14 ? null : new Hall(x, z, ground + 1 + Math.max(0, (roof - ground - 17) * 0.4), cx, cz);
	}

	/** Middles of all chambers in the ice of a cavern. */
	public static List<net.minecraft.world.phys.Vec3> halls(Cavern cavern, long seed, int radius) {
		List<net.minecraft.world.phys.Vec3> all = new java.util.ArrayList<>();
		for (int cx = Math.floorDiv(cavern.centerX - radius, HALL_CELL); cx <= Math.floorDiv(cavern.centerX + radius, HALL_CELL); cx++) {
			for (int cz = Math.floorDiv(cavern.centerZ - radius, HALL_CELL); cz <= Math.floorDiv(cavern.centerZ + radius, HALL_CELL); cz++) {
				Hall hall = hall(cavern, seed, cx, cz);
				if (hall != null) {
					all.add(new net.minecraft.world.phys.Vec3(hall.x, hall.y, hall.z));
				}
			}
		}
		return all;
	}

	private Hall hall(int cx, int cz) {
		return hall(cavern, seed, cx, cz);
	}

	private void caves() {
		int from = Math.floorDiv(builder.minX() - HALL_CELL, HALL_CELL);
		int fromZ = Math.floorDiv(builder.minZ() - HALL_CELL, HALL_CELL);
		for (int cx = from; cx <= from + 3; cx++) {
			for (int cz = fromZ; cz <= fromZ + 3; cz++) {
				Hall hall = hall(cx, cz);
				if (hall == null) {
					continue;
				}
				for (int side = 0; side < 2; side++) {
					Hall next = hall(cx + (side == 0 ? 1 : 0), cz + side);
					if (next != null) {
						tunnel(hall, next);
					}
				}
				if (!builder.far(hall.x, hall.z, 16)) {
					chamber(hall);
				}
			}
		}
	}

	private static boolean ice(BlockState state) {
		return state.is(Blocks.PACKED_ICE) || state.is(Blocks.BLUE_ICE) || state.is(Blocks.SNOW_BLOCK) || state.is(LostWorld.ANCIENT_ICE) || state.is(Blocks.LIGHT_BLUE_CONCRETE_POWDER) || state.is(Blocks.CALCITE);
	}

	/** The lowest level that may be hollowed out here: the vault of the cavern below has to hold. */
	private int bottom(int x, int z, double y) {
		Cavern.Column c = cavern.column(x, z);
		return Math.max((int) Math.floor(y), c.open() ? c.ceil + 5 : Integer.MIN_VALUE);
	}

	/** Hollows out the ice, never the rock below it, and leaves a roof. */
	private void hollow(double x, double y, double z, double r, double high) {
		for (int i = (int) Math.floor(x - r); i <= x + r; i++) {
			for (int k = (int) Math.floor(z - r); k <= z + r; k++) {
				if (!builder.inside(i, k)) {
					continue;
				}
				double d = Noise.hypot(i + 0.5 - x, k + 0.5 - z) / r;
				if (d > 1) {
					continue;
				}
				int roof = cavern.column(i, k).roof - 4;
				double top = y + high * Math.sqrt(1 - d * d);
				for (int j = bottom(i, k, y); j <= Math.min(top, roof); j++) {
					if (ice(builder.get(i, j, k))) {
						builder.set(i, j, k, AIR);
					}
				}
			}
		}
	}

	private void tunnel(Hall a, Hall b) {
		double length = Noise.hypot(b.x - a.x, b.z - a.z);
		if (builder.far((a.x + b.x) / 2, (a.z + b.z) / 2, length / 2 + 14)) {
			return;
		}
		double dx = (b.x - a.x) / length;
		double dz = (b.z - a.z) / length;
		for (double t = 0; t <= length; t += 1) {
			double f = t / length;
			double sway = 9 * Math.sin(f * Math.PI) * Noise.at(seed + 313, t * 0.05 + a.x, a.z);
			double r = 2.6 + 1.2 * Noise.at(seed + 314, t * 0.12 + a.x, a.z);
			hollow(a.x + dx * t - dz * sway, a.y + (b.y - a.y) * f, a.z + dz * t + dx * sway, r, 4.2);
		}
	}

	private void chamber(Hall hall) {
		double r = 9 + 3 * Noise.rand(seed, hall.cx, 315, hall.cz);
		hollow(hall.x, hall.y, hall.z, r, 11);
		int y = (int) Math.floor(hall.y);
		// Icicles, and a gleam in the floor.
		for (int i = 0; i < 26; i++) {
			double a = Noise.rand(seed + i, hall.cx, 316, hall.cz) * Math.PI * 2;
			double d = r * Math.sqrt(Noise.rand(seed + i, hall.cx, 317, hall.cz)) * 0.9;
			int x = (int) Math.floor(hall.x + Math.cos(a) * d);
			int z = (int) Math.floor(hall.z + Math.sin(a) * d);
			if (!builder.inside(x, z) || !builder.get(x, y, z).isAir() || !ice(builder.get(x, y - 1, z))) {
				continue;
			}
			if (i < 6) {
				builder.set(x, y - 1, z, CavernBuilder.glowing(LostWorld.SUNLIT_ICE, Blocks.PACKED_ICE.defaultBlockState()));
				continue;
			}
			int top = y;
			while (top < y + 14 && builder.get(x, top, z).isAir()) {
				top++;
			}
			for (int k = 1; k <= 1 + i % 4 && top - k > y + 2; k++) {
				builder.set(x, top - k, z, (k == 1 ? Blocks.PACKED_ICE : LostWorld.CLEAR_ICE).defaultBlockState());
			}
		}
		int roll = Math.floorMod((int) Noise.hash(seed, hall.cx, 318, hall.cz), 100);
		if (roll < 62) {
			captive(hall, y, SMALL_PREY.get(roll % SMALL_PREY.size()));
		}
		if (roll % 3 == 0) {
			// In a corner, with its open side to whatever the ice holds in the middle.
			int x = (int) Math.floor(hall.x - r * 0.58);
			int z = (int) Math.floor(hall.z - r * 0.3);
			builder.camp(x, y, z, net.minecraft.core.Direction.EAST, "glacier_cache");
		}
		if (roll % 5 < 2) {
			descent(hall, y, r);
		}
	}

	/** A beast in its block of ice in the middle of a chamber. */
	private void captive(Hall hall, int y, Prey prey) {
		double turn = Noise.rand(seed, hall.cx, 319, hall.cz) * Math.PI * 2;
		double tall = prey.type().getHeight() + 1.2;
		Cavern.Site site = new Cavern.Site(Cavern.SiteKind.BEAST, hall.x, hall.z, turn);
		draw(site, turn, y - 1, 0, 0, (int) prey.length() + 2, 0, (int) tall + 2, (a, h, c, x, by, z) -> {
			double side = Math.pow(Math.pow(Math.abs(a) / (prey.length() + 0.4), 3) + Math.pow(Math.abs(c) / (prey.width() + 0.8), 3), 1 / 3.0) + 0.1 * Noise.at(seed + 320, x * 0.3, by * 0.3, z * 0.3);
			return side < 1 && h > 0 && h < tall + 1 - 2 * side * side ? LostWorld.CLEAR_ICE.defaultBlockState() : null;
		});
		int x = (int) Math.floor(hall.x);
		int z = (int) Math.floor(hall.z);
		if (builder.inside(x, z) && builder.create(prey.type()) instanceof Dinosaur beast) {
			float yaw = (float) Math.toDegrees(turn) - 90;
			beast.moveTo(x + 0.5, y, z + 0.5, yaw, 0);
			beast.setYBodyRot(yaw);
			beast.setYHeadRot(yaw);
			beast.setFrozen(true);
			builder.add(beast);
		}
	}

	/** Where the roof has given way: a hole with a ladder down its side and drifted snow below. */
	private void descent(Hall hall, int y, double r) {
		int x = (int) Math.floor(hall.x + r * 0.62);
		int z = (int) Math.floor(hall.z + r * 0.4);
		int top = cavern.column(x, z).roof + 2;
		for (int dx = -3; dx <= 3; dx++) {
			for (int dz = -3; dz <= 3; dz++) {
				y = Math.max(y, bottom(x + dx, z + dz, y));
			}
		}
		for (int dx = -3; dx <= 3; dx++) {
			for (int dz = -3; dz <= 3; dz++) {
				double d = Noise.hypot(dx, dz);
				if (!builder.inside(x + dx, z + dz) || d > 3.4) {
					continue;
				}
				for (int k = y; k <= top; k++) {
					if (d < 2.5) {
						boolean ladder = dx == 0 && dz == -2;
						builder.set(x + dx, k, z + dz, ladder && k < top - 1 ? Blocks.LADDER.defaultBlockState().setValue(net.minecraft.world.level.block.LadderBlock.FACING, Direction.SOUTH) : AIR);
					} else if (dz < 0 && Math.abs(dx) < 2 && k < top - 1) {
						builder.set(x + dx, k, z + dz, Blocks.PACKED_ICE.defaultBlockState());
					}
				}
				if (d < 2.2 && dz > -2) {
					builder.set(x + dx, y, z + dz, Blocks.POWDER_SNOW.defaultBlockState());
				}
			}
		}
		for (int k = 1; k <= 5; k++) {
			// A frayed flag, visible from afar.
			builder.set(x - 4, top - 2 + k, z - 3, k == 5 ? Blocks.ORANGE_WOOL.defaultBlockState() : Blocks.SPRUCE_FENCE.defaultBlockState());
		}
	}

	/** Straight walls only look right along the block grid. */
	static double square(double turn) {
		return Math.round(turn / (Math.PI / 2)) * (Math.PI / 2);
	}

	/** Fills a box around the site; roll and pitch tip it over. */
	private void draw(Cavern.Site site, double turn, double base, double roll, double pitch, int reach, int down, int up, Shape shape) {
		double cy = Math.cos(turn);
		double sy = Math.sin(turn);
		int ox = (int) Math.floor(site.x());
		int oz = (int) Math.floor(site.z());
		for (int dx = -reach; dx <= reach; dx++) {
			for (int dz = -reach; dz <= reach; dz++) {
				int x = ox + dx;
				int z = oz + dz;
				if (!builder.inside(x, z)) {
					continue;
				}
				for (int dy = -down; dy <= up; dy++) {
					double along = dx * cy + dz * sy;
					double across = -dx * sy + dz * cy;
					double a = along * Math.cos(pitch) + dy * Math.sin(pitch);
					double h = -along * Math.sin(pitch) + dy * Math.cos(pitch);
					double c = across * Math.cos(roll) + h * Math.sin(roll);
					h = -across * Math.sin(roll) + h * Math.cos(roll);
					int y = (int) base + dy;
					BlockState state = shape.at(a, h, c, x, y, z);
					if (state != null) {
						builder.set(x, y, z, state);
					}
				}
			}
		}
	}

	/** World position of a point given in the site's axes (upright sites and tipped ones alike). */
	private int[] world(Cavern.Site site, double turn, double base, double roll, double pitch, double a, double h, double c) {
		double across = c * Math.cos(roll) - h * Math.sin(roll);
		double up = c * Math.sin(roll) + h * Math.cos(roll);
		double along = a * Math.cos(pitch) - up * Math.sin(pitch);
		up = a * Math.sin(pitch) + up * Math.cos(pitch);
		double x = along * Math.cos(turn) - across * Math.sin(turn);
		double z = along * Math.sin(turn) + across * Math.cos(turn);
		return new int[] {(int) Math.floor(site.x()) + (int) Math.round(x), (int) base + (int) Math.round(up), (int) Math.floor(site.z()) + (int) Math.round(z)};
	}

	/** Level ground: cuts what sticks up, fills what is missing. */
	private void pad(Cavern.Site site, int base, double radius, int clear) {
		draw(site, 0, base, 0, 0, (int) radius + 5, 14, clear, (a, h, c, x, y, z) -> {
			double r = Noise.hypot(a, c) + 1.6 * Noise.at(seed + 240, x * 0.2, z * 0.2);
			if (r > radius + 4) {
				return null;
			}
			if (h > 0) {
				return r < radius + (h - 1) * 0.8 ? AIR : null;
			}
			boolean hollow = builder.get(x, y, z).isAir() || builder.get(x, y, z).is(Blocks.SNOW);
			return h == 0 && r < radius ? SNOW : hollow && r < radius + 4 + h * 0.1 ? Blocks.PACKED_ICE.defaultBlockState() : null;
		});
	}

	private BlockState weathered(BlockState state, int x, int y, int z, double frost) {
		double n = Noise.at(seed + 241, x * 0.22, y * 0.22, z * 0.22) + 0.35 * (Noise.rand(seed + 242, x, y, z) - 0.5);
		return n > frost + 0.12 ? Blocks.PACKED_ICE.defaultBlockState() : n > frost ? SNOW : state;
	}

	/** A three-decker of another age, heeled over and gripped by the ice. */
	private void ship(Cavern.Site site, int base) {
		double turn = square(site.turn());
		double roll = 0.2;
		double pitch = 0.09;
		draw(site, turn, base, roll, pitch, 25, 9, 27, (a, h, c, x, y, z) -> {
			double rot = Noise.rand(seed + 243, x, y, z);
			double wide = 5.6 * (1 - Math.pow(Math.min(1, Math.abs(a - (a > 0 ? 0 : 0)) / (a > 0 ? 21.0 : 18.0)), a > 0 ? 2.1 : 6));
			double hull = wide * Math.sqrt(Math.clamp((h + 5) / 6.5, 0.0, 1.0));
			boolean in = Math.abs(c) <= hull && a > -18 && a < 21 && h >= -5;
			// A hole the ice has torn into the side: the way in.
			if (Noise.hypot(Noise.hypot(a - 2, h + 0.6), c - 5) < 3.1 && h > -3.4) {
				return AIR;
			}
			if (in && h < 5.2) {
				boolean shell = Math.abs(c) > hull - 1.15 || h < -3.9 || a < -16.8 || a > 19.2;
				if (shell) {
					return weathered(h > 3.4 && h < 4.3 ? DARK : rot < 0.25 ? DARK : PLANKS, x, y, z, 0.3);
				}
				if (h > 2.4 && h <= 3.4) {
					boolean hatch = Math.abs(a + 1) < 1.6 && Math.abs(c) < 1.6;
					return hatch || rot < 0.06 ? AIR : weathered(PLANKS, x, y, z, 0.42);
				}
				if (h <= 2.4 && Math.abs(a - Math.round(a / 6) * 6) < 0.55 && Math.abs(c) > hull - 2) {
					return LOG;
				}
				return a < -9 && h > 3.4 ? cabin(a, h, c, hull, rot) : AIR;
			}
			if (a < -8.5 && a > -17.5 && h >= 5.2 && h < 8.6 && Math.abs(c) <= wide - 0.4) {
				return cabin(a, h, c, wide - 0.4, rot);
			}
			for (int m = 0; m < 2; m++) {
				double at = m == 0 ? -4 : 9;
				double tall = m == 0 ? 25 : 17;
				if (Noise.hypot(a - at, c) < 0.75 && h > -4 && h < tall) {
					return LOG.setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
				}
				for (double yard : new double[] {tall * 0.52, tall * 0.84}) {
					double span = 8.5 - yard * 0.16;
					if (Math.abs(h - yard) < 0.55 && Math.abs(a - at - 0.8) < 0.6 && Math.abs(c) < span) {
						return Blocks.SPRUCE_FENCE.defaultBlockState();
					}
					// Rags of sail, stiff with frost.
					double below = yard - h;
					double torn = Noise.at(seed + 244, c * 0.5 + m * 9, h * 0.3 + yard);
					if (below > 0.5 && below < 5.5 + 5 * torn && Math.abs(c) < span - 1 && Math.abs(a - at - 0.8 - Math.sin(below * 0.5) * 1.4) < 0.55 && torn > -0.12) {
						return (rot < 0.3 ? Blocks.LIGHT_GRAY_WOOL : Blocks.WHITE_WOOL).defaultBlockState();
					}
				}
			}
			if (a >= 19 && a < 27 && Math.abs(c) < 0.6 && Math.abs(h - 5 - (a - 19) * 0.45) < 0.6) {
				return LOG;
			}
			// Drifts and slabs pressed against the hull.
			double bank = -0.5 + 2.6 * Noise.at(seed + 245, x * 0.16, z * 0.16) - Math.max(0, Math.abs(c) - hull - 1) * 0.7;
			if (h < bank && Math.abs(c) < hull + 5 && a > -21 && a < 23) {
				return builder.get(x, y, z).isAir() ? (rot < 0.4 ? SNOW : Blocks.PACKED_ICE.defaultBlockState()) : null;
			}
			return h > 0 && h < 6 && Math.abs(c) < hull + 3 && !builder.get(x, y, z).isAir() ? AIR : null;
		});
		int[] hold = world(site, turn, base, roll, pitch, -10, -2.6, 0.6);
		support(hold);
		builder.chest(hold[0], hold[1], hold[2], "frozen_ship");
		int[] cabin = world(site, turn, base, roll, pitch, -15, 4.4, 1);
		support(cabin);
		builder.chest(cabin[0], cabin[1], cabin[2], "frozen_ship");
		int[] light = world(site, turn, base, roll, pitch, -5, -2.6, -1);
		support(light);
		builder.set(light[0], light[1], light[2], Blocks.SOUL_LANTERN.defaultBlockState());
	}

	private void support(int[] at) {
		builder.set(at[0], at[1] - 1, at[2], PLANKS);
	}

	private static BlockState cabin(double a, double h, double c, double wide, double rot) {
		boolean wall = Math.abs(c) > wide - 1.1 || a > -9.6 || a < -16.4;
		if (h > 7.5) {
			return rot < 0.1 ? AIR : DARK;
		}
		if (wall) {
			boolean door = a > -9.6 && Math.abs(c) < 1 && h < 6.2;
			boolean window = h > 5 && h < 6.2 && Math.floorMod((int) Math.floor(a), 3) == 0;
			return door ? AIR : window ? Blocks.GLASS.defaultBlockState() : rot < 0.3 ? DARK : PLANKS;
		}
		return AIR;
	}

	/** A log hut of an expedition that studied the ice, with its stores and its weather mast. */
	private void station(Cavern.Site site, int base) {
		pad(site, base, 12, 10);
		double turn = square(site.turn());
		draw(site, turn, base, 0, 0, 13, 0, 12, (fa, fh, fc, x, y, z) -> hut(seed, turn, (int) Math.round(fa), (int) Math.round(fh), (int) Math.round(fc), x, z));
		int[] at = world(site, turn, base, 0, 0, -4, 1, 3);
		builder.chest(at[0], at[1], at[2], "glacier_station");
	}

	/** The hut of a polar station and its yard, block by block; null where nothing belongs to it. */
	static BlockState hut(long seed, double turn, int a, int h, int c, int x, int z) {
		int roof = 8 - Math.abs(c);
		if (Math.abs(a) <= 6 && Math.abs(c) <= 5 && h == roof && h >= 3) {
			return Blocks.DARK_OAK_PLANKS.defaultBlockState();
		}
		if (Math.abs(a) <= 6 && Math.abs(c) <= 5 && h == roof + 1 && h >= 4) {
			return Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 3 + (int) (4 * Noise.rand(seed, x, 246, z)));
		}
		if (Math.abs(a) <= 5 && Math.abs(c) <= 4 && h < roof) {
			if (h == 0) {
				return PLANKS;
			}
			boolean corner = Math.abs(a) == 5 && Math.abs(c) == 4;
			boolean wall = Math.abs(a) == 5 || Math.abs(c) == 4;
			if (corner) {
				return Blocks.SPRUCE_LOG.defaultBlockState();
			}
			if (wall) {
				if (a == 5 && c == 0 && h <= 2) {
					return AIR;
				}
				boolean window = h == 2 && (Math.abs(c) == 4 && Math.abs(a) == 2 || a == -5 && c == 0);
				return window ? Blocks.GLASS.defaultBlockState() : Math.abs(c) == 4 ? Blocks.STRIPPED_SPRUCE_WOOD.defaultBlockState() : PLANKS;
			}
			if (h == 1 && a == -4 && c == -3) {
				return Blocks.BARREL.defaultBlockState();
			}
			if (h == 1 && a == -3 && c == -3) {
				return Blocks.CRAFTING_TABLE.defaultBlockState();
			}
			if (h == 1 && a == -1 && c == -3 || h == 2 && a == -4 && c == -3) {
				return Blocks.BOOKSHELF.defaultBlockState();
			}
			if (h == 1 && a == 3 && c == 3) {
				return Blocks.CAMPFIRE.defaultBlockState();
			}
			if (h == 4 && a == 0 && c == 0) {
				return Blocks.SPRUCE_FENCE.defaultBlockState();
			}
			if (h == 3 && a == 0 && c == 0) {
				return Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
			}
			return h == 5 && c == 0 && a == 0 || h == 6 && a == 0 && c == 0 || h == 7 && a == 0 && c == 0 ? Blocks.SPRUCE_FENCE.defaultBlockState() : AIR;
		}
		// Yard: mast with a lightning rod, crates, a stack of firewood, lamp posts by the path.
		if (a == -9 && c == 6 && h >= 1 && h <= 11) {
			return h == 11 ? Blocks.LIGHTNING_ROD.defaultBlockState() : h == 10 ? Blocks.CHAIN.defaultBlockState() : Blocks.SPRUCE_FENCE.defaultBlockState();
		}
		if ((a == -7 || a == -8) && c >= -3 && c <= -1 && h >= 1 && h <= (c == -2 ? 2 : 1)) {
			return Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Math.abs(Math.cos(turn)) > 0.5 ? Direction.Axis.X : Direction.Axis.Z);
		}
		if (h == 1 && (a == 1 && c == 6 || a == 2 && c == 6 || a == 1 && c == 7) || h == 2 && a == 1 && c == 6) {
			return Blocks.BARREL.defaultBlockState();
		}
		if (a == 8 && Math.abs(c) == 2 && h >= 1 && h <= 2) {
			return h == 2 ? Blocks.LANTERN.defaultBlockState() : Blocks.SPRUCE_FENCE.defaultBlockState();
		}
		return null;
	}

	/** A broken watchtower; a stair winds up inside it. */
	private void tower(Cavern.Site site, int base) {
		pad(site, base, 9, 4);
		draw(site, 0, base, 0, 0, 8, 3, 24, (a, h, c, x, y, z) -> {
			double r = Noise.hypot(a, c);
			double angle = Math.atan2(c, a);
			double torn = 19 + 7 * Noise.at(seed + 247, Math.cos(angle) * 1.4 + site.x(), Math.sin(angle) * 1.4 + site.z());
			double speck = Noise.rand(seed + 248, x, y, z);
			BlockState brick = weathered((speck < 0.25 ? Blocks.CRACKED_STONE_BRICKS : speck < 0.4 ? Blocks.COBBLESTONE : Blocks.STONE_BRICKS).defaultBlockState(), x, y, z, 0.34);
			if (r > 5 + (h < 1 ? 1 : 0) + (h > 14 && h < 16 ? 1 : 0) + 0.4) {
				return null;
			}
			if (h > torn) {
				return null;
			}
			boolean wall = r > 4.4;
			if (h < 1) {
				return brick;
			}
			if (wall) {
				boolean door = Math.abs(angle) < 0.3 && h < 4;
				boolean slit = Math.abs(Math.IEEEremainder(angle - 0.8, Math.PI / 2)) < 0.12 && Math.floorMod((int) h, 7) > 3;
				return door || slit ? AIR : brick;
			}
			if (r > 1.2) {
				double turn = (angle / (Math.PI * 2) + 1) % 1;
				int step = (int) Math.floor(turn * 8);
				return Math.floorMod((int) h - 1 - step, 8) == 0 && h > 1 && h < 17 ? Blocks.STONE_BRICKS.defaultBlockState() : AIR;
			}
			return h < Math.min(17, torn) ? brick : AIR;
		});
		int[] at = world(site, 0, base, 0, 0, -3, 1, 0);
		builder.chest(at[0], at[1], at[2], "glacier_cache");
	}

	/** A round temple cut from old ice around a lump of amberite. */
	private void shrine(Cavern.Site site, int base) {
		pad(site, base, 13, 14);
		draw(site, 0, base, 0, 0, 12, 0, 14, (a, h, c, x, y, z) -> {
			double r = Noise.hypot(a, c);
			double angle = Math.atan2(c, a);
			double broken = Noise.at(seed + 249, Math.cos(angle) * 1.5 + site.z(), Math.sin(angle) * 1.5);
			BlockState dark = Blocks.BLUE_ICE.defaultBlockState();
			BlockState pale = Blocks.PACKED_ICE.defaultBlockState();
			if (h == 0 && r < 11.5) {
				return r > 10.4 || Math.abs(r - 5) < 0.6 ? dark : (Math.floorMod(x + z, 2) == 0 ? Blocks.POLISHED_DIORITE.defaultBlockState() : pale);
			}
			if (h == 1 && r < 4.3) {
				return r < 3.4 ? Blocks.CALCITE.defaultBlockState() : LostWorld.ANCIENT_ICE.defaultBlockState();
			}
			double off = Math.abs(Math.IEEEremainder(angle, Math.PI / 5)) * r;
			double tall = broken < -0.2 ? 5 + 6 * (broken + 0.6) : 10;
			if (Math.abs(r - 9) < 1.25 && off < 1.25 && h > 0 && h <= tall) {
				return h == 1 || h == 9 ? dark : h % 3 == 0 ? LostWorld.ANCIENT_ICE.defaultBlockState() : pale;
			}
			if (Math.abs(r - 9) < 1.6 && h > 9 && h <= 11 && broken > -0.2) {
				return h == 11 ? SNOW : Math.floorMod((int) (angle * 9), 3) == 0 ? CavernBuilder.glowing(LostWorld.SUNLIT_ICE, dark) : dark;
			}
			// Three tusks of ice bend over the altar.
			for (int i = 0; i < 3; i++) {
				double at = i * Math.PI * 2 / 3 + 0.4;
				double t = (h - 1) / 9;
				if (t < 0 || t > 1) {
					break;
				}
				double reach = 4.2 * Math.cos(t * 1.75);
				if (Noise.hypot(a - Math.cos(at) * reach, c - Math.sin(at) * reach) < 1.25 - 0.7 * t) {
					return Blocks.BONE_BLOCK.defaultBlockState();
				}
			}
			if (r < 0.6 && h == 2) {
				return Blocks.POLISHED_BLACKSTONE.defaultBlockState();
			}
			if (r < 0.6 && h == 3) {
				return LostWorld.AMBERITE_BLOCK.defaultBlockState();
			}
			return null;
		});
		int[] at = world(site, 0, base, 0, 0, 0, 2, -2);
		builder.chest(at[0], at[1], at[2], "ice_shrine");
		for (int side = -1; side <= 1; side += 2) {
			int[] lamp = world(site, 0, base, 0, 0, side * 2, 2, 1);
			builder.set(lamp[0], lamp[1], lamp[2], Blocks.SOUL_LANTERN.defaultBlockState());
		}
	}

	/** An animal caught in mid-stride, in a block of clear ice that the wind has laid bare. */
	private void beast(Cavern.Site site, int base, int number) {
		Prey prey = PREY.get(number % PREY.size());
		double tall = prey.type().getHeight() + 1.6;
		draw(site, site.turn(), base, 0, 0, (int) prey.length() + 5, 3, (int) tall + 7, (a, h, c, x, y, z) -> {
			double lump = 0.12 * Noise.at(seed + 250, x * 0.3, y * 0.3, z * 0.3) + 0.05 * Noise.rand(seed + 251, x, y / 2, z);
			double side = Math.pow(Math.pow(Math.abs(a) / (prey.length() + 0.8), 3) + Math.pow(Math.abs(c) / (prey.width() + 1.2), 3), 1 / 3.0) + lump;
			double top = tall + 1.5 - 3 * side * side + 3.5 * Math.max(0, Noise.at(seed + 252, x * 0.45, z * 0.45));
			if (side < 1 && h > 0 && h < top) {
				return LostWorld.CLEAR_ICE.defaultBlockState();
			}
			if (side < 1 && h <= 0) {
				return h > -1 ? Blocks.BLUE_ICE.defaultBlockState() : null;
			}
			// Broken slabs around the foot, and nothing in the way of the view.
			double slab = 2.4 * Noise.at(seed + 253, x * 0.35, z * 0.35) + 1.4 - (side - 1) * 6;
			if (side < 1.6 && h > 0 && h < slab) {
				return Blocks.PACKED_ICE.defaultBlockState();
			}
			return side < 1.8 && h > 0 ? AIR : null;
		});
		int x = (int) Math.floor(site.x());
		int z = (int) Math.floor(site.z());
		if (builder.inside(x, z)) {
			Mob mob = builder.create(prey.type());
			if (mob instanceof Dinosaur dinosaur) {
				float yaw = (float) Math.toDegrees(site.turn()) - 90;
				mob.moveTo(x + 0.5, base + 1, z + 0.5, yaw, 0);
				mob.setYBodyRot(yaw);
				mob.setYHeadRot(yaw);
				dinosaur.setFrozen(true);
				builder.add(mob);
			}
		}
	}

	private void arch(Cavern.Site site) {
		double half = 12 + 10 * Noise.rand(seed, (int) site.x(), 254, 0);
		double height = half * (0.9 + 0.6 * Noise.rand(seed, (int) site.x(), 255, 0));
		double dx = Math.cos(site.turn());
		double dz = Math.sin(site.turn());
		double foot = builder.groundOf(site.x(), site.z());
		// Both legs reach down to their own ground, however far below that is.
		for (int side = -1; side <= 1; side += 2) {
			double x = site.x() + dx * half * side;
			double z = site.z() + dz * half * side;
			for (double y = builder.groundOf(x, z) - 3; y < foot; y += 1.5) {
				builder.frozenBall(x, y, z, 3.7);
			}
		}
		for (double a = -0.12; a <= Math.PI + 0.12; a += 0.3 / half) {
			double x = site.x() + dx * Math.cos(a) * half - dz * 3 * Math.sin(a * 2);
			double z = site.z() + dz * Math.cos(a) * half + dx * 3 * Math.sin(a * 2);
			builder.frozenBall(x, foot + Math.sin(a) * height, z, 1.5 + 2.2 * Math.pow(Math.abs(Math.cos(a)), 2) + 0.7 * Noise.at(seed + 256, a * 4, site.x()));
		}
	}

	/** Woolly mammoths cross the ice in small herds. */
	void herds() {
		for (int i = 0; i < 9; i++) {
			double a = Noise.rand(seed, i, 257, 0) * Math.PI * 2;
			double r = 0.75 * Math.sqrt(Noise.rand(seed, i, 258, 0));
			Point p = cavern.toWorld(Math.cos(a) * r, Math.sin(a) * r);
			if (builder.far(p.x(), p.z(), 14) || Noise.hypot(p.x() - cavern.shaft.x(), p.z() - cavern.shaft.z()) < 80) {
				continue;
			}
			for (int k = 0; k < 3; k++) {
				int x = (int) Math.floor(p.x() + 20 * (Noise.rand(seed, i, 259, k) - 0.5));
				int z = (int) Math.floor(p.z() + 20 * (Noise.rand(seed, i, 260, k) - 0.5));
				if (builder.inside(x, z) && cavern.peak(x, z) < 1) {
					Mob mob = builder.create(LostWorld.MAMMOTH);
					mob.moveTo(x + 0.5, builder.groundOf(x, z) + 2, z + 0.5, (float) (a * 57), 0);
					builder.add(mob);
				}
			}
		}
	}
}
