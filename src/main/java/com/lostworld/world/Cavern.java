package com.lostworld.world;

import java.util.ArrayList;
import java.util.List;

/**
 * Shape of one lost world. Everything is a pure function of (seed, x, z): no chunk is ever read,
 * which is what keeps chunk borders invisible.
 *
 * <p>Local coordinates (u, v) are the offset from the centre, rotated by {@link #angle} and divided by {@link #RADIUS}.
 */
public final class Cavern {
	public static final double RADIUS = 660;
	/** No part of a cavern reaches further than this from its centre. */
	public static final int MAX_REACH = 880;
	public static final int LAVA_LEVEL = -46;
	private static final int LAVA_TOP = 24;
	public static final int GAS_LEVEL = -49;
	public static final int MID = -4;
	public static final int BOTTOM = -57;
	public static final double SHAFT_RADIUS = 10;
	public static final double SHAFT_CORE = 4;
	public static final int SHAFT_PITCH = 14;
	private static final int PLATE_LEVEL = -29;
	private static final double CLIFF_START = 0.9;
	/** Half the span of the bridges over the rift and the chasm, and the level of the ground at both of their ends. */
	public static final int BRIDGE_HALF = 38;
	public static final int BRIDGE_GROUND = -25;

	/** The scorched ring where Ashfang waits: radius and level. */
	public static final int ARENA_RADIUS = 36;
	public static final int ARENA_FLOOR = -30;

	private static final double VOLCANO_RADIUS = 38;
	private static final double CRATER_RADIUS = 9;

	/** The rift: a deep crack bent around the entrance like a sickle, with a ramp at both ends. Distance, and half its angle. */
	private static final double RIFT_RADIUS = 116;
	private static final double RIFT_ARC = 1.4;

	public enum Zone { JUNGLE, LAKE, RIVER, CHASM, PLATES, LAVA, ASH, NEST, SHAFT, ARENA }

	public enum Fluid { NONE, WATER, LAVA }

	/** One vertical slice of the cavern. Air occupies (floor, ceil), both ends exclusive. */
	public static final class Column {
		/** 0 at the centre, 1 at the wall. */
		public double d;
		public int floor;
		public int ceil;
		/** Top of the glacier that covers the dome wherever the natural surface is lower. */
		public int roof;
		public Zone zone = Zone.JUNGLE;
		public Fluid fluid = Fluid.NONE;
		public int fluidLevel;
		/** Top of a falling column of {@link #fluid}, or Integer.MIN_VALUE. */
		public int fallTop = Integer.MIN_VALUE;
		public double shaftDist;
		/** Top of a propped-up rock plate over this spot, or Integer.MIN_VALUE, and whether a dead tree holds it up here. */
		public int plate = Integer.MIN_VALUE;
		public boolean trunk;
		/** In the rift before the entrance and not in the great chasm. */
		public boolean rift;
		/** See {@link Cavern#heat}. */
		public double heat;
		/** Thin crust over the lava: breaks underfoot. */
		public boolean crust;
		/** Inside one of the two lake basins, wet or not. */
		public boolean lowland;
		/** 0 where rock shelves and hanging vines have to stay away, 1 where they are welcome. */
		public double clear = 1;
		/** Blocks from the edge of the nearest lava fall, negative within it. */
		public double notch = 999;
		/** Height at which that fall begins. */
		public int notchTop;
		/** The roof is at least this high here. */
		double mouth = -999;

		public boolean open() {
			return d < 1 && ceil - floor > 2;
		}
	}

	public record Point(double x, double z) {
	}

	public enum SiteKind { SHIP, STATION, TOWER, SHRINE, BEAST, BONES, ARCH }

	/** Something worth finding on top of the ice sheet. */
	public record Site(SiteKind kind, double x, double z, double turn) {
	}

	public final long seed;
	public final int centerX;
	public final int centerZ;
	public final int top;
	public final double angle;
	/** Where the great places lie. */
	final Layout plan;
	private final double cos;
	private final double sin;
	public final Point shaft;
	/** {x, z, radius}. */
	private final List<double[]> pillars = new ArrayList<>();
	/** Side halls fused with the main one: {x, z, radius}. */
	private final List<double[]> halls = new ArrayList<>();
	/** Rivers, sites and springs: seconds of work for many caverns at once, so only done for those somebody really comes to. */
	private Hydrology water;
	private volatile boolean furnished;
	private boolean furnishing;
	private final List<Site> sites = new ArrayList<>();
	private final List<double[]> springs = new ArrayList<>();
	/** Height of the untouched overworld surface; set by {@link CavernLocator}. */
	private java.util.function.IntBinaryOperator surface = (x, z) -> 64;
	private final java.util.Map<Long, Integer> heights = new java.util.concurrent.ConcurrentHashMap<>();

	Cavern withSurface(java.util.function.IntBinaryOperator surface) {
		this.surface = surface;
		return this;
	}

	int naturalHeight(int x, int z) {
		return heights.computeIfAbsent((long) x << 32 | z & 0xFFFFFFFFL, key -> surface.applyAsInt(x, z));
	}

	public Cavern(long seed, int centerX, int centerZ, int top) {
		this.seed = seed;
		this.centerX = centerX;
		this.centerZ = centerZ;
		this.top = top;
		this.angle = angleFor(seed);
		this.cos = Math.cos(angle);
		this.sin = Math.sin(angle);
		this.plan = new Layout(seed);
		this.shaft = toWorld(plan.entrance);
		// Halls house the great places, the others wander from cavern to cavern.
		hall(plan.entrance.u(), plan.entrance.v(), 0.3);
		hall(plan.lava.u() * 1.04, plan.lava.v() * 1.04, 0.36);
		hall(plan.plates.u() * 1.04, plan.plates.v() * 1.04, 0.4);
		hall(plan.arena.u(), plan.arena.v(), 0.23);
		hall(plan.nest.u(), plan.nest.v(), 0.23);
		hall(plan.marsh.u(), plan.marsh.v(), 0.24);
		List<Double> taken = new ArrayList<>(List.of(plan.entrance.angle(), plan.lava.angle(), plan.plates.angle()));
		for (int i = 0; i < 60 && taken.size() < 9; i++) {
			double a = Noise.rand(seed, i, 3, 0) * Math.PI * 2;
			boolean free = true;
			for (int k = 0; k < taken.size(); k++) {
				free &= Layout.apart(a, taken.get(k)) > (k == 1 ? 0.62 : k < 3 ? 0.5 : 0.36);
			}
			if (free) {
				taken.add(a);
				double r = 0.72 + 0.16 * Noise.rand(seed, i, 4, 0);
				hall(Math.cos(a) * r, Math.sin(a) * r, 0.2 + 0.18 * Noise.rand(seed, i, 5, 0));
			}
		}
		for (int i = 0; i < 200 && pillars.size() < 44; i++) {
			double a = Noise.rand(seed, i, 1, 0) * Math.PI * 2;
			double r = 0.8 * Math.sqrt(Noise.rand(seed, i, 2, 0));
			double u = Math.cos(a) * r;
			double v = Math.sin(a) * r;
			Point p = toWorld(u, v);
			Layout.Spot spot = new Layout.Spot(u, v);
			boolean free = spot.to(plan.entrance) > 0.27 && spot.to(plan.nest) > 0.14 && spot.to(plan.lava) > 0.26 && spot.to(plan.plates) > 0.3
				&& spot.to(plan.arena) > 0.13 && Math.abs(u - chasmCenter(v)) > (v > plan.start - 0.04 ? 0.12 : 0) && pillarDistance(p.x(), p.z()) > 62;
			// The view from the skeleton bridge into the valley stays open.
			double[] rift = atRift(p.x(), p.z());
			free &= rift[0] < 0 || rift[0] > 280 || Math.abs(rift[1]) > 45;
			if (free) {
				pillars.add(new double[] {p.x(), p.z(), 6 + 11 * Noise.rand(seed, i, 6, 0), heat(p.x(), p.z()) > 0 ? 1000 : -1000});
			}
		}
	}

	/** The part of the plan that {@link #wallDistance} does without. It looks at columns itself, hence the second flag. */
	private void furnish() {
		if (!furnished) {
			synchronized (this) {
				if (!furnished && !furnishing) {
					furnishing = true;
					water = new Hydrology(this);
					chooseSites();
					chooseSprings();
					furnished = true;
				}
			}
		}
	}

	/** Hot springs as x, z and the direction their terraces climb: on level jungle ground, away from water, pillars and burnt land. */
	public List<double[]> pillars() {
		return pillars;
	}

	public double heatAt(double x, double z) {
		return heat(x, z);
	}

	public List<double[]> springs() {
		furnish();
		return springs;
	}

	private void chooseSprings() {
		for (int i = 0; i < 400 && springs.size() < 12; i++) {
			double a = Noise.rand(seed, i, 271, 0) * Math.PI * 2;
			double r = 0.78 * Math.sqrt(Noise.rand(seed, i, 272, 0));
			Point p = toWorld(Math.cos(a) * r, Math.sin(a) * r);
			int x = (int) Math.floor(p.x());
			int z = (int) Math.floor(p.z());
			boolean free = heat(x, z) < -45 && pillarDistance(x, z) > 34 && Noise.hypot(x - shaft.x(), z - shaft.z()) > 60;
			for (double[] other : springs) {
				free &= Noise.hypot(x - other[0], z - other[1]) > 130;
			}
			if (!free) {
				continue;
			}
			int middle = column(x, z).floor;
			for (int k = 0; k < 16 && free; k++) {
				double reach = k % 2 == 0 ? 7 : 14;
				Column c = column((int) (x + Math.cos(k * Math.PI / 8) * reach), (int) (z + Math.sin(k * Math.PI / 8) * reach));
				free = c.zone == Zone.JUNGLE && c.fluid == Fluid.NONE && c.open() && c.d < 0.84 && Math.abs(c.floor - middle) <= 2;
			}
			if (free && column(x, z).zone == Zone.JUNGLE) {
				springs.add(new double[] {x, z, Noise.rand(seed, i, 273, 0) * Math.PI * 2});
			}
		}
	}

	public List<Site> sites() {
		furnish();
		return sites;
	}

	/** Spreads the finds over the glacier, each on the most level of a few random spots. */
	private void chooseSites() {
		SiteKind[] kinds = SiteKind.values();
		int[] counts = {2, 4, 4, 2, 18, 5, 9};
		int salt = 0;
		for (int k = 0; k < kinds.length; k++) {
			double room = k < 4 ? 64 : 40;
			for (int n = 0; n < counts[k]; n++) {
				Point best = null;
				double least = 1e9;
				for (int i = 0; i < 14; i++) {
					salt++;
					double a = Noise.rand(seed, salt, 261, 0) * Math.PI * 2;
					double r = 0.7 * Math.sqrt(Noise.rand(seed, salt, 262, 0));
					// The first ship lies in sight of the entrance.
					Point p = salt <= 14 ? toWorld(plan.entrance.u() + Math.cos(a) * 0.17, plan.entrance.v() + Math.sin(a) * 0.17) : toWorld(Math.cos(a) * r, Math.sin(a) * r);
					boolean free = Noise.hypot(p.x() - shaft.x(), p.z() - shaft.z()) > 88 && wallDistance(p.x(), p.z()) < 0.8;
					for (Site other : sites) {
						free &= Noise.hypot(p.x() - other.x(), p.z() - other.z()) > room;
					}
					if (!free) {
						continue;
					}
					double low = 1e9;
					double high = -1e9;
					for (int q = 0; q < 9; q++) {
						int x = (int) (p.x() + Math.cos(q * 0.785) * (q == 8 ? 0 : 11));
						int z = (int) (p.z() + Math.sin(q * 0.785) * (q == 8 ? 0 : 11));
						double h = glacier(x, z, 0.5);
						low = Math.min(low, h);
						high = Math.max(high, h);
					}
					if (high - low + high * 0.2 < least) {
						least = high - low + high * 0.2;
						best = p;
					}
				}
				if (best != null) {
					sites.add(new Site(kinds[k], Math.floor(best.x()), Math.floor(best.z()), Noise.rand(seed, salt, 263, 0) * Math.PI * 2));
				}
			}
		}
	}

	private void hall(double u, double v, double radius) {
		Point p = toWorld(u, v);
		halls.add(new double[] {p.x(), p.z(), radius * RADIUS});
	}

	private static double angleFor(long seed) {
		return Noise.rand(seed, 7, 7, 7) * Math.PI * 2;
	}

	/** Where the entrance would be for a cavern centred here; used while choosing a site. */
	public static Point shaftFor(long seed, int cx, int cz) {
		double a = angleFor(seed);
		Layout.Spot spot = new Layout(seed).entrance;
		double u = spot.u() * RADIUS;
		double v = spot.v() * RADIUS;
		return new Point(cx + u * Math.cos(a) - v * Math.sin(a), cz + u * Math.sin(a) + v * Math.cos(a));
	}

	public Point toWorld(double u, double v) {
		return new Point(centerX + (u * cos - v * sin) * RADIUS, centerZ + (u * sin + v * cos) * RADIUS);
	}

	Point toWorld(Layout.Spot spot) {
		return toWorld(spot.u(), spot.v());
	}

	/** Way in blocks from local coordinates to one of the great places. */
	private static double way(double u, double v, Layout.Spot spot) {
		return Noise.hypot(u - spot.u(), v - spot.v()) * RADIUS;
	}

	public double u(double x, double z) {
		return ((x - centerX) * cos + (z - centerZ) * sin) / RADIUS;
	}

	public double v(double x, double z) {
		return (-(x - centerX) * sin + (z - centerZ) * cos) / RADIUS;
	}

	public double chasmCenter(double v) {
		return plan.chasm(v);
	}

	/** The middle of the chasm this far along it. */
	Point inChasm(double v) {
		return toWorld(chasmCenter(v), v);
	}

	/** The middle of the rock bridge over the chasm. */
	public Point rockBridge() {
		return inChasm(plan.bridge);
	}

	/** Distance to the surface of the nearest rock pillar. */
	public double pillarDistance(double x, double z) {
		double best = 1e9;
		for (double[] p : pillars) {
			best = Math.min(best, Noise.hypot(x - p[0], z - p[1]) - p[2]);
		}
		return best;
	}

	private double riftAngle() {
		return Math.atan2(centerZ - shaft.z(), centerX - shaft.x());
	}

	private double riftRadius(double turn) {
		return RIFT_RADIUS + 9 * Math.sin(turn * 2.7 + 6.3 * Noise.rand(seed, 0, 282, 0)) - 9 * Math.sin(6.3 * Noise.rand(seed, 0, 282, 0));
	}

	/** Place of a column at the rift, in blocks: {outwards from its middle line, along it from the skeleton bridge, along it from its nearer end}. */
	double[] atRift(double x, double z) {
		double turn = Math.IEEEremainder(Math.atan2(z - shaft.z(), x - shaft.x()) - riftAngle(), Math.PI * 2);
		return new double[] {Noise.hypot(x - shaft.x(), z - shaft.z()) - riftRadius(turn), turn * RIFT_RADIUS, (RIFT_ARC - Math.abs(turn)) * RIFT_RADIUS};
	}

	/** The reverse of {@link #atRift}. */
	public Point besideRift(double out, double along) {
		double turn = along / RIFT_RADIUS;
		double r = riftRadius(turn) + out;
		return new Point(shaft.x() + Math.cos(riftAngle() + turn) * r, shaft.z() + Math.sin(riftAngle() + turn) * r);
	}

	boolean nearBridge(double x, double z) {
		double[] rift = atRift(x, z);
		if (Math.abs(rift[0]) < 62 && Math.abs(rift[1]) < 20) {
			return true;
		}
		double v = v(x, z);
		return Math.abs(v - plan.bridge) * RADIUS < 20 && Math.abs(u(x, z) - chasmCenter(v)) * RADIUS < 62;
	}

	public double wallDistance(double x, double z) {
		double dx = x - centerX;
		double dz = z - centerZ;
		double dist = Math.sqrt(dx * dx + dz * dz);
		if (dist > MAX_REACH * 1.2) {
			return 9;
		}
		double inv = dist < 1e-6 ? 0 : 1 / dist;
		double edge = 1 + 0.17 * Noise.at(seed + 1, dx * inv * 1.9, dz * inv * 1.9) + 0.08 * Noise.at(seed + 18, dx * inv * 5, dz * inv * 5) + 0.03 * Noise.at(seed + 2, x * 0.05, z * 0.05);
		double d = dist / (RADIUS * 0.86 * edge);
		double rough = 1 + 0.16 * Noise.at(seed + 63, x * 0.016, z * 0.016) + 0.06 * Noise.at(seed + 64, x * 0.06, z * 0.06);
		for (double[] hall : halls) {
			// Smooth union: halls melt into each other instead of meeting in a sharp edge.
			double other = Noise.hypot(x - hall[0], z - hall[1]) / (hall[2] * rough);
			double blend = Math.max(0, 0.22 - Math.abs(d - other)) / 0.22;
			d = Math.min(d, other) - blend * blend * 0.055;
		}
		return Math.max(0, d);
	}

	private static double lerp(double t, double a, double b) {
		return a + (b - a) * t;
	}

	private static double level(double h, double across, double side) {
		return across < 76 && side < 32 ? lerp((1 - Noise.smooth(9, 32, side)) * (1 - Noise.smooth(54, 76, across)), h, BRIDGE_GROUND) : h;
	}

	/**
	 * Cuts a deep crack into the ground.
	 *
	 * @param across blocks from its middle line
	 * @param along blocks from its end, which is a long ramp and the way down on foot
	 */
	private double crack(Column c, int x, int z, double h, double across, double along, double width, boolean rift) {
		c.clear = Math.min(c.clear, along > 0 ? Noise.smooth(26, 50, across) : 1);
		if (across > 48 || c.d > 0.97 || along <= 0) {
			return h;
		}
		double open = Noise.smooth(0, 119, along);
		double half = (width + 7 * Noise.at(seed + 13, x * 0.022, z * 0.022) + 2.5 * Noise.at(seed + 65, x * 0.12, z * 0.12)) * (0.3 + 0.7 * open);
		if (across >= half + 8) {
			return h;
		}
		c.zone = Zone.CHASM;
		c.rift = rift;
		double deep = lerp(Noise.smooth(0, 132, along), Math.min(h, -30), -55 + 2.5 * Noise.at(seed + 14, x * 0.09, z * 0.09));
		// Walls fall in uneven steps, so there are shelves to creep along and to fall off.
		double wall = Noise.smooth(half - 3, half + 8, across);
		double steps = 3.5 + 1.5 * Noise.at(seed + 82, x * 0.03, z * 0.03);
		double stepped = Math.floor(wall * steps) / steps;
		double cut = lerp(wall * 0.25 + stepped * 0.75, deep, h);
		// Stone fangs standing on the floor.
		double fangs = spire(x, z, rift) * (1 - Noise.smooth(half - 6, half - 1, across)) * open;
		return Math.min(h, Math.min(h - 6 * (1 - wall), Math.max(cut, deep + fangs)));
	}

	/** Height of the ground before any water touches it. */
	double land(Column c, int x, int z) {
		double d = wallDistance(x, z);
		c.d = d;
		c.shaftDist = Noise.hypot(x - shaft.x(), z - shaft.z());
		c.heat = heat(x, z);
		if (d >= 1) {
			return MID;
		}

		double u = u(x, z);
		double v = v(x, z);

		// Everything below is read through a twisted copy of the coordinates, which breaks up round and straight shapes.
		double wx = x + 16 * Noise.at(seed + 50, x * 0.013, z * 0.013) + 6 * Noise.at(seed + 51, x * 0.04, z * 0.04);
		double wz = z + 16 * Noise.at(seed + 52, x * 0.013, z * 0.013) + 6 * Noise.at(seed + 53, x * 0.04, z * 0.04);
		double h = -32 + 7 * Noise.at(seed + 3, wx * 0.014, wz * 0.014) + 3.5 * Noise.at(seed + 4, wx * 0.036, wz * 0.036)
			+ 1.4 * Noise.at(seed + 54, x * 0.09, z * 0.09);
		double terrace = Noise.at(seed + 5, wx * 0.011, wz * 0.011);
		h += 8 * Noise.smooth(0.12, 0.19, terrace) + 7 * Noise.smooth(0.33, 0.38, terrace);
		// Broken rock ribs.
		double rib = 1 - 2.4 * Math.abs(Noise.at(seed + 55, wx * 0.019, wz * 0.019));
		h += 10 * Noise.smooth(0.75, 1, rib) * Noise.smooth(0.02, 0.3, Noise.at(seed + 56, wx * 0.01, wz * 0.01));
		// Towers keep clear of the entrance and the nest.
		h += tower(x, z) * Noise.smooth(40, 120, c.shaftDist) * Noise.smooth(48, 70, way(u, v, plan.nest))
			* Noise.smooth(ARENA_RADIUS + 8, ARENA_RADIUS + 28, way(u, v, plan.arena));
		// Two broad lowlands. What becomes a lake in them is up to Hydrology.
		double first = way(u(wx, wz), v(wx, wz), plan.lakes) / RADIUS / 0.3;
		double second = way(u(wx, wz), v(wx, wz), plan.marsh) / RADIUS / 0.19;
		h -= 9 * (1 - Noise.smooth(0.3, 1.2, first));
		h -= 6 * (1 - Noise.smooth(0.3, 1.2, second));
		c.lowland = Math.min(first, second) < 0.95;

		// Ground swells towards the chasm so the crack is properly deep.
		double cd = v > plan.start ? Math.abs(u - chasmCenter(v)) * RADIUS : 999;
		h += 13 * (1 - Noise.smooth(24, 130, cd)) * Noise.smooth(0.06, 0.26, v - plan.start);

		double[] rift = atRift(x, z);
		h += 7 * (1 - Noise.smooth(22, 80, Math.abs(rift[0]))) * Noise.smooth(30, 90, rift[2]);

		// Level ground on both sides of the bridges.
		h = level(h, cd, Math.abs(v - plan.bridge) * RADIUS);
		h = level(h, Math.abs(rift[0]), Math.abs(rift[1]));

		// Walls curl up out of the floor.
		double rise = Noise.smooth(0.86, 1.0, d);
		h = lerp(Math.pow(rise, 1.6), h, MID);

		// Nest mound.
		double nest = way(u, v, plan.nest);
		if (nest < 46) {
			h = lerp(1 - Noise.smooth(26, 46, nest), h, nest < 10 ? -22 - (nest < 7 ? 2 : 0) : -21);
			if (nest < 28) {
				c.zone = Zone.NEST;
			}
		}

		// Ashfang's ring: a flat scorched bowl with a raised, broken rim.
		double arena = way(u, v, plan.arena);
		if (arena < ARENA_RADIUS + 26) {
			double rim = 9 * Math.max(0, 1 - Math.abs(arena - ARENA_RADIUS - 3) / 6) * Noise.smooth(-0.15, 0.2, Noise.at(seed + 81, x * 0.06, z * 0.06));
			h = lerp(1 - Noise.smooth(ARENA_RADIUS, ARENA_RADIUS + 26, arena), h, ARENA_FLOOR + (arena > ARENA_RADIUS - 8 ? rim : 0));
			if (arena < ARENA_RADIUS + 9) {
				c.zone = Zone.ARENA;
			}
		}

		// The lava lake: a basin that stretches to the wall.
		double across = Math.abs(sideways(u, v));
		double basin = basin(x, z, u, v);
		if (basin < 1.7 && u * plan.lava.u() + v * plan.lava.v() > 0) {
			c.zone = Zone.LAVA;
			c.clear = Noise.smooth(1.1, 1.65, basin);
			if (d < CLIFF_START) {
				h = basin < 1 ? lakeBed(c, x, z, basin)
					: Math.min(Math.max(h, LAVA_LEVEL + 2), lerp(Noise.smooth(1, 1.7, basin), LAVA_LEVEL + 2 + Math.max(-2, columns(x, z, 0.1)) * 0.4, Math.max(h, LAVA_LEVEL + 2)));
			} else {
				// Top of the cliff. Its face is shaped in three dimensions by LavaBuilder.
				double shoulder = across - 24 - 9 * Noise.at(seed + 131, x * 0.03, z * 0.03);
				h = Math.max(h, LAVA_TOP + 5 + 6 * Noise.at(seed + 10, x * 0.05, z * 0.05) + 3 * Noise.at(seed + 132, x * 0.15, z * 0.15) - Math.max(0, shoulder) * 1.5);
			}
		} else if (c.zone == Zone.JUNGLE && d < 0.95 && c.heat > 0) {
			// Burnt land around the lake, around the ring, and a trail between them.
			c.zone = Zone.ASH;
		}

		// Leaning Stones: flat rocks over a pit.
		double pit = way(u, v, plan.plates) / RADIUS / (0.22 + 0.13 * Noise.at(seed + 11, x * 0.02, z * 0.02) + 0.03 * Noise.at(seed + 62, x * 0.07, z * 0.07));
		if (pit < 1.12 && d < 0.93) {
			c.zone = Zone.PLATES;
			h = lerp(Noise.smooth(0.9, 1.08, pit), -48 + 3 * Noise.at(seed + 12, x * 0.07, z * 0.07), h);
			plate(c, x, z);
			if (c.plate < h + 3) {
				c.plate = Integer.MIN_VALUE;
			}
		}

		// The great chasm, and the rift that parts the entrance from the valley.
		h = crack(c, x, z, h, cd, (v - plan.start) * RADIUS, 22, false);
		h = crack(c, x, z, h, Math.abs(rift[0]), rift[2], 20, true);

		// Flat landing under the entrance.
		if (c.shaftDist < 64) {
			// Gentle slopes all around it, however high the land behind.
			double most = Math.max(0, c.shaftDist - 13) * 0.7;
			h = Math.clamp(h, -34 - most, -34 + most);
		}
		if (c.shaftDist < 26) {
			h = lerp(1 - Noise.smooth(13, 26, c.shaftDist), h, -34);
			if (c.shaftDist < 14) {
				c.zone = Zone.SHAFT;
			}
		}

		return h;
	}

	public Column column(int x, int z) {
		Column c = new Column();
		double h = land(c, x, z);
		double d = c.d;
		if (d >= 1) {
			// Solid rock. No need to lay out the rivers for this: the game asks for biomes around strongholds all over the map.
			c.floor = MID;
			c.ceil = MID;
			return c;
		}
		furnish();
		h = water.apply(c, x, z, h);
		if (d > 0.7) {
			h = waterfalls(c, x, z, h);
		}

		// Dome with ripples and hanging ice.
		double dome = arch(x, z, d);
		double inner = 1 - Noise.smooth(0.75, 0.98, d);
		dome += (6 * Noise.at(seed + 15, x * 0.025, z * 0.025) + 3 * Noise.at(seed + 59, x * 0.07, z * 0.07) - 2) * inner;
		double crack = Math.abs(Noise.at(seed + 66, x * 0.021, z * 0.021));
		c.roof = (int) Math.floor(dome + 15 + glacier(x, z, d) - (crack < 0.055 ? 11 * (1 - crack / 0.055) : 0));
		dome -= icicle(x, z) * inner;
		dome = Math.max(dome, c.mouth);

		// Living rock columns joining floor and ceiling.
		for (double[] p : pillars) {
			double pd = Noise.hypot(x - p[0], z - p[1]) - p[2];
			if (pd < 22) {
				double r = pd + 2.5 * Noise.at(seed + 16, x * 0.09, z * 0.09);
				if (r < 0) {
					h = dome;
					// One pillar, one kind of rock, whatever ground it stands on.
					c.heat = p[3];
				} else if (c.zone == Zone.JUNGLE || c.zone == Zone.ASH) {
					double flare = Math.pow(Math.max(0, (18 - r) / 18), 4);
					h += 46 * flare;
					dome -= 55 * flare;
				}
			}
		}

		c.floor = Math.max(BOTTOM, (int) Math.floor(h));
		c.ceil = Math.min(top + 4, (int) Math.floor(dome));
		if (c.fluid == Fluid.NONE) {
			if (c.zone == Zone.LAVA && c.floor < LAVA_LEVEL) {
				c.fluid = Fluid.LAVA;
				c.fluidLevel = LAVA_LEVEL;
			}
		}
		return c;
	}

	/** Bare rock peaks that pierce the ice sheet: height of the rock above the sheet here, 0 elsewhere. */
	public double peak(int x, int z) {
		int size = 170;
		int gx = Math.floorDiv(x, size);
		int gz = Math.floorDiv(z, size);
		double best = 0;
		for (int i = -1; i <= 1; i++) {
			for (int j = -1; j <= 1; j++) {
				int cx = gx + i;
				int cz = gz + j;
				if (Noise.rand(seed, cx, 161, cz) > 0.62) {
					continue;
				}
				double px = (cx + 0.2 + 0.6 * Noise.rand(seed, cx, 162, cz)) * size;
				double pz = (cz + 0.2 + 0.6 * Noise.rand(seed, cx, 163, cz)) * size;
				double radius = 26 + 22 * Noise.rand(seed, cx, 164, cz);
				if (Noise.hypot(px - shaft.x(), pz - shaft.z()) < radius + 90) {
					continue;
				}
				double dx = x - px;
				double dz = z - pz;
				double turn = Noise.rand(seed, cx, 165, cz) * Math.PI;
				double a = dx * Math.cos(turn) + dz * Math.sin(turn);
				double b = -dx * Math.sin(turn) + dz * Math.cos(turn);
				double dist = Noise.hypot(a * 0.72, b * 1.2) / radius;
				if (dist > 1.25) {
					continue;
				}
				// Sharp ribs that run down from the summit.
				double ribs = 1 - 2 * Math.abs(Noise.at(seed + 166, x * 0.045, z * 0.045)) + 0.5 * Noise.at(seed + 167, x * 0.13, z * 0.13);
				double height = (38 + 34 * Noise.rand(seed, cx, 168, cz)) * Math.pow(Math.max(0, 1 - dist * (1.16 - 0.42 * ribs)), 1.25);
				best = Math.max(best, height);
			}
		}
		return best;
	}

	/** Relief on top of the ice: pressure ridges, leaning seracs and horns, calmer around the entrance. */
	double glacier(int x, int z, double d) {
		double calm = Noise.smooth(20, 60, Noise.hypot(x - shaft.x(), z - shaft.z())) * (1 - Noise.smooth(0.85, 1.0, d));
		double wx = x + 14 * Noise.at(seed + 90, x * 0.015, z * 0.015);
		double wz = z + 14 * Noise.at(seed + 91, x * 0.015, z * 0.015);
		double ridge = Math.max(0, 1 - 2.6 * Math.abs(Noise.at(seed + 92, wx * 0.014, wz * 0.014)));
		double rough = Noise.smooth(-0.1, 0.35, Noise.at(seed + 93, x * 0.006, z * 0.006));
		double h = 3 * Noise.at(seed + 94, wx * 0.03, wz * 0.03) + ridge * ridge * (5 + 14 * rough);
		int size = 26;
		int gx = Math.floorDiv(x, size);
		int gz = Math.floorDiv(z, size);
		double best = 0;
		for (int i = -1; i <= 1; i++) {
			for (int j = -1; j <= 1; j++) {
				int cx = gx + i;
				int cz = gz + j;
				if (Noise.rand(seed, cx, 181, cz) > 0.2 + 0.4 * rough) {
					continue;
				}
				double dx = x - (cx + 0.15 + 0.7 * Noise.rand(seed, cx, 182, cz)) * size;
				double dz = z - (cz + 0.15 + 0.7 * Noise.rand(seed, cx, 183, cz)) * size;
				double turn = Noise.rand(seed, cx, 184, cz) * Math.PI;
				double a = Math.abs(dx * Math.cos(turn) + dz * Math.sin(turn));
				double b = Math.abs(-dx * Math.sin(turn) + dz * Math.cos(turn));
				double height = 9 + 24 * Math.pow(Noise.rand(seed, cx, 185, cz), 1.7);
				double radius = 3 + height * 0.24;
				double dist = (Math.max(a, b * 1.5) * 0.6 + Noise.hypot(a, b * 1.5) * 0.4 + 0.9 * Noise.at(seed + 95, x * 0.25, z * 0.25)) / radius;
				if (dist < 1) {
					best = Math.max(best, height * Math.pow(1 - Math.max(0, dist), 0.85));
				}
			}
		}
		return Math.max(h + best, peak(x, z)) * calm;
	}

	/** Everything about a waterfall that takes a walk along its ray to find out; made on first use. */
	private volatile Fall[] falls;

	/** {@code steep} is the growth of the wall distance per block, {@code reach} the way from the cliff to the stream. */
	private record Fall(double u, double v, double half, int top, int pool, double steep, double reach, int tiers, Fluid fluid) {
	}

	/** Direction (u, v), half width and height of a fall. The last three pour lava: a great one and its two lesser neighbours. */
	private double[] pour(int i) {
		int k = i - plan.falls.length;
		if (k < 0) {
			return plan.falls[i];
		}
		double side = Noise.rand(seed, 0, 135, 0) < 0.5 ? 1 : -1;
		double off = k == 0 ? 12 * (Noise.rand(seed, k, 136, 0) - 0.5) : (k == 1 ? side : -side) * (22 + 5 * k + 6 * Noise.rand(seed, k, 136, 0));
		double a = plan.lava.angle() + off / RADIUS;
		return new double[] {Math.cos(a), Math.sin(a), k == 0 ? 8 : k == 1 ? 4.4 : 3.4, k == 0 ? LAVA_TOP + 3 : k == 1 ? 5 : -12};
	}

	/** Number of the first lava fall. */
	public int lavaFalls() {
		return plan.falls.length;
	}

	private Fall[] falls() {
		furnish();
		if (falls == null) {
			Fall[] all = new Fall[plan.falls.length + 3];
			for (int i = 0; i < all.length; i++) {
				boolean lava = i >= plan.falls.length;
				if (!lava && !water.active[i]) {
					continue;
				}
				double[] f = pour(i);
				double len = Noise.hypot(f[0], f[1]);
				double r = foot(i);
				double[] near = new double[2];
				for (int k = 0; k < 2; k++) {
					double q = r + (k == 0 ? -6 : 6) / RADIUS / len;
					Point p = toWorld(f[0] * q, f[1] * q);
					near[k] = wallDistance(p.x(), p.z());
				}
				double steep = Math.clamp((near[1] - near[0]) / 12, 1 / RADIUS, 1.0 / 60);
				Point lip = toWorld(f[0] * (r + 7 / RADIUS / len), f[1] * (r + 7 / RADIUS / len));
				int top = (int) Math.min(Math.min(f[3], this.top * 0.36), arch(lip.x(), lip.z(), Math.min(0.97, wallDistance(lip.x(), lip.z()))) - 8);
				int pool = Integer.MIN_VALUE;
				double reach = 0;
				while (pool == Integer.MIN_VALUE && reach < (lava ? 60 : 40)) {
					double q = r - reach / RADIUS / len;
					Point p = toWorld(f[0] * q, f[1] * q);
					int x = (int) Math.floor(p.x());
					int z = (int) Math.floor(p.z());
					Column c = new Column();
					double ground = land(c, x, z);
					if (lava) {
						if (c.zone == Zone.LAVA && basin(x, z, u(x, z), v(x, z)) < 0.95) {
							pool = LAVA_LEVEL;
						} else {
							reach++;
						}
						continue;
					}
					water.apply(c, x, z, ground);
					if (c.fluid == Fluid.WATER) {
						pool = c.fluidLevel;
					} else {
						reach++;
					}
				}
				if (pool != Integer.MIN_VALUE && top > pool + 6) {
					int tiers = lava ? i == plan.falls.length ? 3 : 2 : top - pool < 22 ? 1 : 1 + (int) (3 * Noise.rand(seed, i, 191, 0));
					all[i] = new Fall(f[0] / len, f[1] / len, f[2], top, pool, steep, reach + (lava ? 14 : 3), tiers, lava ? Fluid.LAVA : Fluid.WATER);
				}
			}
			falls = all;
		}
		return falls;
	}

	/** How far out along its ray the cliff of a waterfall stands, as a factor for its direction. */
	private double foot(int i) {
		double[] f = pour(i);
		double r = 1.4;
		Point p = toWorld(f[0] * r, f[1] * r);
		while (r > 0.4 && wallDistance(p.x(), p.z()) > CLIFF_START) {
			r -= 0.002;
			p = toWorld(f[0] * r, f[1] * r);
		}
		return r;
	}

	/** Foot of a waterfall and a place some blocks in front of it: {x, z, x, z, top, 1 if there is water}. */
	public double[] fall(int i, double back) {
		double[] f = pour(i);
		double r = foot(i);
		double len = Noise.hypot(f[0], f[1]);
		Point p = toWorld(f[0] * r, f[1] * r);
		Point q = toWorld(f[0] * (r - back / RADIUS / len), f[1] * (r - back / RADIUS / len));
		Fall fall = falls()[i];
		return new double[] {p.x(), p.z(), q.x(), q.z(), fall == null ? 0 : fall.top, fall == null ? 0 : 1};
	}

	/** Level of the water on the given step of a waterfall: 0 is the pool, the last one the stream above the lip. */
	private int step(Fall fall, int i, int k) {
		if (k <= 0) {
			return fall.pool;
		}
		if (k >= fall.tiers) {
			return fall.top;
		}
		double share = (k + 0.35 * (Noise.rand(seed, i, 192, k) - 0.5)) / fall.tiers;
		return (int) Math.floor(fall.pool + (fall.top - fall.pool) * share);
	}

	/**
	 * Streams that leave a cave mouth high in the wall and come down over one to three steps of a cliff into a pool.
	 * The water lies in a notch of the cliff, so rock stands on both sides of it. Lava comes down the same way.
	 */
	private double waterfalls(Column c, int x, int z, double h) {
		double u = u(x, z);
		double v = v(x, z);
		Fall[] all = falls();
		// Once a stream has cut its bed here, the cliff of its neighbour must not fill it again.
		boolean cut = false;
		for (int i = 0; i < all.length; i++) {
			Fall fall = all[i];
			if (fall == null || u * fall.u + v * fall.v < 0) {
				continue;
			}
			double side = (u * fall.v - v * fall.u) * RADIUS;
			if (Math.abs(side) > fall.half + 50) {
				continue;
			}
			// Blocks behind the edge of the cliff; negative in front of it.
			double s = (c.d - CLIFF_START) / fall.steep;
			double a = side + 2.5 * Noise.at(seed + 57, s * 0.09, i * 7.3) * Noise.smooth(1, 8, Math.abs(s));
			double off = Math.abs(a);
			c.clear = Math.min(c.clear, Math.max(Noise.smooth(fall.half + 3, fall.half + 12, off), Noise.smooth(20, 40, -s)));
			if (s < -fall.reach - 2 && s < -10) {
				continue;
			}
			double edge = 1.3 * Noise.at(seed + 190, a * 0.22, i * 5.1) + 0.6 * Noise.at(seed + 191, x * 0.4, z * 0.4);
			double behind = s - edge;
			boolean lava = fall.fluid == Fluid.LAVA;
			double depth = lava ? 5 : 4.2;
			int k = behind < 0 ? 0 : Math.min(fall.tiers, 1 + (int) (behind / depth));
			double next = k * depth - behind;
			if (lava) {
				a -= bend(i, k);
				off = Math.abs(a);
			}
			double half = fall.half * (k == 0 ? 1 : lava ? 0.95 - 0.5 * k / fall.tiers : 0.95 - 0.3 * k / fall.tiers) + 0.9 * Noise.at(seed + 192, x * 0.24, z * 0.24);

			if (lava && s > -fall.reach) {
				if (off - half < c.notch) {
					c.notch = off - half;
					c.notchTop = fall.top;
				}
			}
			// Already under the surface of the pool.
			boolean wet = lava ? h < fall.pool : c.fluid == Fluid.WATER;
			if (k == 0) {
				// The way from the pool to the head of the stream.
				half += lava ? 5 * Noise.smooth(0, 13, -s) : 1.5 * Noise.smooth(0, 4, -s);
				if (off < half && s > -fall.reach) {
					cut = true;
					if (!wet) {
						h = Math.min(h, fall.pool - 1.2 - Math.min(2.5, (half - off) * 0.8));
						c.fluid = fall.fluid;
						c.fluidLevel = fall.pool;
						c.zone = lava ? Zone.LAVA : Zone.RIVER;
						c.crust = false;
					}
				} else if (!cut && !wet && off < half + 5 && s > -fall.reach) {
					h = Math.clamp(h, fall.pool + 0.3, fall.pool + 0.6 + (off - half) * 2);
				}
			}
			// The cliff: a skirt of rubble, a steep face, a ragged brow that sinks away to both sides.
			double front = behind + 2.5 * Noise.smooth(half, half + 3, off) + 1.8 * Noise.at(seed + 193, x * 0.13, z * 0.13);
			double brow = fall.top + 4 + 3 * Noise.at(seed + 58, x * 0.1, z * 0.1) - Math.pow(Math.max(0, off - half - 3), 1.15) * (0.9 + 0.35 * Noise.at(seed + 194, x * 0.06, z * 0.06));
			double face = 0.72 * Noise.smooth(-1.5, 3, front) + 0.28 * Noise.smooth(-7, 1.5, front);
			if (off >= half) {
				if (cut) {
					continue;
				}
				if (brow > h && !(k == 0 && wet)) {
					h += (brow - h) * face;
				}
				if (off < half + 2.5 && k > 0) {
					h = Math.max(h, step(fall, i, next < 2 ? k + 1 : k) + 1.2);
				}
				continue;
			}
			// Rocks on the lip part the water into strands.
			boolean parted = lava ? tongue(a, i, k) > 0 : fall.half > 2.8 && Noise.at(seed + 195, a * 0.27, i * 3.7) > 0.27;
			if (k > 0) {
				cut = true;
				int level = step(fall, i, k);
				c.zone = lava ? Zone.LAVA : Zone.RIVER;
				c.fluid = fall.fluid;
				c.fluidLevel = level;
				h = level - 1 - (behind - (k - 1) * depth > 1.5 ? 1 : 0);
				if (parted && behind - (k - 1) * depth < 1.8) {
					h = level + 1 + (Noise.rand(seed, x, 196, z) < 0.4 ? 1 : 0);
					c.fluid = Fluid.NONE;
				}
				if (k == fall.tiers) {
					// The cave mouth, closing down to the water further in.
					c.mouth = fall.top + 1.5 + (4.5 - 2.5 * (off / half) * (off / half)) * (1 - Noise.smooth(0.94, 0.985, c.d));
				}
			}
			if (k < fall.tiers && next < 1.5 && (c.fluid == fall.fluid || k == 0 && wet)) {
				// Below a rock the strands find together again.
				int from = step(fall, i, k + 1);
				if (!lava) {
					c.fallTop = from - (parted ? 6 + (int) (7 * Noise.rand(seed, (int) Math.floor(a * 0.6), 197, i)) : 0);
					continue;
				}
				// Lava pours only from where the step above holds some, in tongues that flow together on the way down.
				double b = a + bend(i, k) - bend(i, k + 1);
				double wide = fall.half * (0.95 - 0.5 * (k + 1) / fall.tiers) + 0.9 * Noise.at(seed + 192, x * 0.24, z * 0.24) - 0.4;
				if (Math.abs(b) < wide) {
					double gap = tongue(b, i, k + 1);
					int drop = from - step(fall, i, k);
					int top = from - (gap > 0 ? (int) Math.min(drop, 3 + gap * 2.6 * drop) : 0);
					c.fallTop = top;
				}
			}
		}
		return h;
	}

	/** How far to the side the given step of a lava fall has slipped. */
	private double bend(int i, int k) {
		return k == 0 ? 0 : 5 * (Noise.rand(seed, i, 198, k) - 0.5);
	}

	/** Above 0 where a rib of rock on the lip of a step parts the lava. */
	private double tongue(double a, int i, int k) {
		return Noise.at(seed + 195, a * 0.3, i * 3.7 + k * 5.3) - 0.12;
	}

	/** Height of the dome without its ripples. */
	private double arch(double x, double z, double d) {
		double low = 1 - 0.3 * Noise.smooth(0.55, 1.15, Noise.hypot(x - centerX, z - centerZ) / RADIUS);
		return MID + (top - MID) * low * Math.pow(1 - Math.pow(d, 3.2), 0.55);
	}

	/** The nearest point of the wall and the way to it in blocks: {x, z, distance}. */
	double[] nearestWall(int x, int z, double known) {
		double d = known < 0 ? wallDistance(x, z) : known;
		double gx = (wallDistance(x + 4, z) - d) / 4;
		double gz = (wallDistance(x, z + 4) - d) / 4;
		double g = Math.max(1e-5, Noise.hypot(gx, gz));
		double dist = Math.max(0, 1 - d) / g;
		return new double[] {x + gx / g * dist, z + gz / g * dist, dist};
	}

	/** Karst towers: steep sided blocks of rock with jungle on top, in clusters. */
	private double tower(int x, int z) {
		if (Noise.at(seed + 67, x * 0.007, z * 0.007) < 0.02) {
			return 0;
		}
		int size = 36;
		int gx = Math.floorDiv(x, size);
		int gz = Math.floorDiv(z, size);
		double bend = 3.5 * Noise.at(seed + 68, x * 0.07, z * 0.07) + 1.2 * Noise.at(seed + 69, x * 0.2, z * 0.2);
		double best = 0;
		for (int i = -1; i <= 1; i++) {
			for (int j = -1; j <= 1; j++) {
				int cx = gx + i;
				int cz = gz + j;
				if (Noise.rand(seed, cx, 141, cz) > 0.5) {
					continue;
				}
				double dist = bend + Noise.hypot(
					x - (cx + 0.2 + 0.6 * Noise.rand(seed, cx, 142, cz)) * size,
					z - (cz + 0.2 + 0.6 * Noise.rand(seed, cx, 143, cz)) * size);
				double radius = 5 + 8 * Noise.rand(seed, cx, 144, cz);
				double height = 12 + 30 * Noise.rand(seed, cx, 145, cz);
				// A sheer upper part standing on a skirt of rubble.
				best = Math.max(best, height * (0.82 * (1 - Noise.smooth(radius - 1.5, radius + 1.5, dist)) + 0.18 * (1 - Noise.smooth(radius, radius + 7, dist))));
			}
		}
		return best;
	}

	/** Leaning, needle thin rocks on the chasm floor. */
	private double spire(int x, int z, boolean rift) {
		double v = v(x, z);
		if (!rift && (v > plan.mazeFrom - 0.02 && v < plan.mazeTo + 0.02 || Math.abs(v - plan.rootmaw) * RADIUS < 26)) {
			return 0;
		}
		int size = 12;
		int gx = Math.floorDiv(x, size);
		int gz = Math.floorDiv(z, size);
		double best = 0;
		for (int i = -1; i <= 1; i++) {
			for (int j = -1; j <= 1; j++) {
				int cx = gx + i;
				int cz = gz + j;
				if (Noise.rand(seed, cx, 171, cz) > 0.4) {
					continue;
				}
				double dist = Noise.hypot(x - (cx + Noise.rand(seed, cx, 172, cz)) * size, z - (cz + Noise.rand(seed, cx, 173, cz)) * size);
				double height = 5 + 17 * Math.pow(Noise.rand(seed, cx, 174, cz), 1.6);
				double radius = 1.6 + height * 0.13;
				if (dist < radius) {
					best = Math.max(best, height * Math.pow(1 - dist / radius, 0.8));
				}
			}
		}
		return best;
	}

	/** Signed distance in blocks from the line that runs from the centre of the cavern through the lava lake. */
	double sideways(double u, double v) {
		return (v * plan.lava.u() - u * plan.lava.v()) / Noise.hypot(plan.lava.u(), plan.lava.v()) * RADIUS;
	}

	/** How deep inside the scorched lands this place lies, in blocks; negative outside of them. */
	private double heat(double x, double z) {
		double u = u(x, z);
		double v = v(x, z);
		double ragged = 14 * Noise.at(seed + 138, x * 0.02, z * 0.02) + 6 * Noise.at(seed + 139, x * 0.07, z * 0.07);
		double ring = ARENA_RADIUS + 58 + ragged - way(u, v, plan.arena);
		Layout.Spot from = plan.arena;
		double du = plan.lava.u() - from.u();
		double dv = plan.lava.v() - from.v();
		double t = Math.clamp(((u - from.u()) * du + (v - from.v()) * dv) / (du * du + dv * dv), 0, 1);
		double trail = 30 + ragged - Noise.hypot(u - from.u() - du * t, v - from.v() - dv * t) * RADIUS;
		return Math.max(Math.max(ring, trail), (2.6 + ragged * 0.02 - basin(x, z, u, v)) * 80);
	}

	/** 1 on the shore of the lava lake, less inside. The basin stretches to the wall of the cavern. */
	private double basin(double x, double z, double u, double v) {
		double len = Noise.hypot(plan.lava.u(), plan.lava.v());
		double along = (u * plan.lava.u() + v * plan.lava.v()) / len;
		double across = Math.abs(sideways(u, v)) / RADIUS;
		double past = Math.max(0, along - len);
		double before = Math.max(0, len - along);
		return Noise.hypot(before, across) / Math.max(0.075, 0.15 - past * 0.7)
			+ (0.12 * Noise.at(seed + 9, x * 0.06, z * 0.06) + 0.75 * Noise.at(seed + 61, x * 0.024, z * 0.024)) * (past > 0 ? 0.2 : 1);
	}

	/** Prisms of basalt: neighbouring cells of a honeycomb, each with a flat top of its own. Returns the height above the lava. */
	private double columns(int x, int z, double shift) {
		double size = 4.2;
		int gx = (int) Math.floor(x / size);
		int gz = (int) Math.floor(z / size);
		double best = 1e9;
		int bx = 0;
		int bz = 0;
		for (int i = -1; i <= 1; i++) {
			for (int j = -1; j <= 1; j++) {
				double dx = x - (gx + i + 0.2 + 0.6 * Noise.rand(seed, gx + i, 141, gz + j)) * size;
				double dz = z - (gz + j + 0.2 + 0.6 * Noise.rand(seed, gx + i, 142, gz + j)) * size;
				double dist = dx * dx + dz * dz;
				if (dist < best) {
					best = dist;
					bx = gx + i;
					bz = gz + j;
				}
			}
		}
		double n = Noise.at(seed + 80, bx * size * 0.026, bz * size * 0.026) + 0.35 * Noise.at(seed + 143, bx * size * 0.07, bz * size * 0.07);
		return Math.floor((n - shift) * 46 + 3.5 * Noise.rand(seed, bx, 144, bz));
	}

	/** Bed of the lava lake with everything that rises out of it. */
	private double lakeBed(Column c, int x, int z, double basin) {
		double h = LAVA_LEVEL - 1 - 4 * (1 - basin);
		// Causeways and stairs of basalt prisms.
		double prisms = columns(x, z, 0.2);
		if (prisms > 0 && basin < 0.93) {
			h = Math.max(h, LAVA_LEVEL + Math.min(prisms, 17));
		}
		// Knife-thin reefs of obsidian.
		double reef = Math.abs(Noise.at(seed + 145, x * 0.022, z * 0.022));
		double where = Noise.at(seed + 146, x * 0.03, z * 0.03);
		if (reef < 0.035 && where > 0.02) {
			h = Math.max(h, LAVA_LEVEL + 26 * Math.min(0.5, where) * (1 - reef / 0.035) + 2.5 * Noise.at(seed + 147, x * 0.4, z * 0.4));
		}
		Point peak = toWorld(plan.lava);
		double dx = x - peak.x();
		double dz = z - peak.z();
		double r = Noise.hypot(dx, dz);
		double angle = Math.atan2(dz, dx);
		// Three trails of cooled crust lead from the shore to the volcano, with gaps to jump.
		if (r > VOLCANO_RADIUS - 6 && h < LAVA_LEVEL) {
			for (int i = 0; i < 3; i++) {
				double a = angle + Math.PI * 2 * (i + 0.4 * Noise.rand(seed, i, 148, 0)) / 3 + 0.35 * Noise.at(seed + 149, r * 0.03, i * 9.5);
				double off = Math.abs(Math.IEEEremainder(a, Math.PI * 2)) * r;
				if (off < 2 + Noise.at(seed + 150, x * 0.15, z * 0.15) && Noise.at(seed + 151, r * 0.16, i * 7.5) > -0.42) {
					h = LAVA_LEVEL;
					c.crust = true;
				}
			}
		}
		// The volcano: a ribbed cone with a burning crater and lava running down its sides.
		double ribs = 4 * Noise.at(seed + 152, Math.cos(angle) * 2.6, Math.sin(angle) * 2.6) + 2.4 * Noise.at(seed + 153, x * 0.09, z * 0.09);
		double base = VOLCANO_RADIUS + ribs * 1.6;
		if (r < base) {
			double cone = 34 * Math.pow(1 - r / base, 1.25) + ribs * 0.7 * Noise.smooth(base, base * 0.5, r);
			double rim = 34 * Math.pow(1 - CRATER_RADIUS / base, 1.25);
			c.crust = false;
			// Lava runs over from the crater through notches in its rim and down the grooves it has worn.
			int crater = (int) Math.floor(LAVA_LEVEL + rim - 3);
			for (int i = 0; i < 4 && r >= CRATER_RADIUS - 1.5; i++) {
				double a = angle - Math.PI * 2 * (i + 0.7 * Noise.rand(seed, i, 154, 0)) / 4 - 0.5 * Noise.at(seed + 155, r * 0.07, i * 5.5);
				double off = Math.abs(Math.IEEEremainder(a, Math.PI * 2)) * r;
				int level = (int) Math.floor(LAVA_LEVEL + Math.min(cone, rim));
				if (off < 1.4 + r * 0.03 && level > LAVA_LEVEL) {
					level = Math.min(level, crater);
					int above = Math.min(crater, (int) Math.floor(LAVA_LEVEL + cone + 1.2 * 34 * 1.25 / base));
					c.fluid = Fluid.LAVA;
					c.fluidLevel = level;
					if (above > level + 1) {
						c.fallTop = above;
					}
					return level - 1;
				}
			}
			if (r < CRATER_RADIUS) {
				h = LAVA_LEVEL + rim - 7 + 5 * Math.pow(r / CRATER_RADIUS, 4);
				if (r < CRATER_RADIUS - 1.5) {
					c.fluid = Fluid.LAVA;
					c.fluidLevel = crater;
				} else {
					h = LAVA_LEVEL + rim - 1;
				}
				return h;
			}
			h = Math.max(h, LAVA_LEVEL + Math.min(cone, rim + ribs * 0.4));
		}
		return h;
	}

	/** Flat rocks lying on dead trees: fills in {@link Column#plate} and {@link Column#trunk}. */
	private void plate(Column c, int x, int z) {
		int size = 11;
		int gx = Math.floorDiv(x, size);
		int gz = Math.floorDiv(z, size);
		for (int i = -1; i <= 1; i++) {
			for (int j = -1; j <= 1; j++) {
				int cx = gx + i;
				int cz = gz + j;
				double px = (cx + 0.35 + 0.3 * Noise.rand(seed, cx, 31, cz)) * size;
				double pz = (cz + 0.35 + 0.3 * Noise.rand(seed, cx, 32, cz)) * size;
				double turn = Noise.rand(seed, cx, 33, cz) * Math.PI;
				double dx = x - px;
				double dz = z - pz;
				double a = dx * Math.cos(turn) + dz * Math.sin(turn);
				double b = -dx * Math.sin(turn) + dz * Math.cos(turn);
				double ragged = 0.25 * Noise.at(seed + 17, x * 0.4, z * 0.4);
				if (a * a / 36 + b * b / 21 + ragged < 1) {
					int level = (int) Math.floor(PLATE_LEVEL + 2 * Noise.rand(seed, cx, 34, cz) + a * 0.12);
					if (level > c.plate) {
						c.plate = level;
						c.trunk = a * a + b * b < 2.6 || Noise.hypot(Math.abs(a) - 3.2, b) < 0.8;
					}
				}
			}
		}
	}

	private double icicle(int x, int z) {
		int size = 13;
		int gx = Math.floorDiv(x, size);
		int gz = Math.floorDiv(z, size);
		double best = 0;
		for (int i = -1; i <= 1; i++) {
			for (int j = -1; j <= 1; j++) {
				int cx = gx + i;
				int cz = gz + j;
				if (Noise.rand(seed, cx, 41, cz) > 0.5) {
					continue;
				}
				double dist = Noise.hypot(
					x - (cx + Noise.rand(seed, cx, 42, cz)) * size,
					z - (cz + Noise.rand(seed, cx, 43, cz)) * size);
				double length = 6 + 20 * Math.pow(Noise.rand(seed, cx, 44, cz), 2);
				double radius = 2 + length * 0.13;
				if (dist < radius) {
					best = Math.max(best, length * Math.pow(1 - dist / radius, 1.4));
				}
			}
		}
		return best;
	}

	/** Height of the spiral ramp surface above the start of its turn, in half blocks. One turn is 2 * SHAFT_PITCH. */
	public int rampHalfBlocks(int x, int z) {
		double theta = Math.atan2(z + 0.5 - shaft.z(), x + 0.5 - shaft.x()) / (Math.PI * 2) + 0.5;
		return (int) (theta * SHAFT_PITCH * 2);
	}
}
