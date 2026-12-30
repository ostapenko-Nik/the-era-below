package com.lostworld.world;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The land below the eras: one hall under every cavern, six times closer together than the caverns are, the age of ice and the age of coal
 * by turns like the squares of a chessboard, and an ancient tunnel from each hall to its four neighbours. Pure arithmetic, no blocks.
 */
public final class EraShape {
	public static final int BOTTOM = -64;
	public static final int TOP = 127;
	/** One hall per cell. The cavern above it lies in the cell of the same number, six times as wide. */
	public static final int CELL = 512;
	static final int HUT_FLAT = 17;
	static final int GATE_FLAT = 9;

	public enum Land { STEPPE, COAL_FOREST, TUNNEL }

	public record Place(double x, double z) {
		public double to(double ox, double oz) {
			return Noise.hypot(x - ox, z - oz);
		}

		public int bx() {
			return (int) Math.floor(x);
		}

		public int bz() {
			return (int) Math.floor(z);
		}
	}

	/** One cavern of another time. The special place is the den of the lions or the hollow of the millipedes. */
	public static final class Hall {
		public final int i;
		public final int j;
		public final long seed;
		public final boolean ice;
		public final Place middle;
		public final double radius;
		public final int base;
		/** Where the glacier or, in the forest, nothing much lies. */
		public final double turn;
		public final Place gate;
		public final Place lake;
		public final double lakeWide;
		/** Huts of the mammoth hunters; in the forest an old camp. */
		public final Place huts;
		public final Place den;

		Hall(long world, int i, int j) {
			this.i = i;
			this.j = j;
			seed = Noise.hash(world, i, 5, j);
			ice = (i + j & 1) == 0;
			middle = new Place(i * CELL + CELL / 2.0 + (rand(1) - 0.5) * 80, j * CELL + CELL / 2.0 + (rand(2) - 0.5) * 80);
			radius = 158 + 16 * rand(3);
			base = ice ? 26 : 2;
			// Between two tunnels, never across one.
			turn = Math.PI / 4 + Math.PI / 2 * Math.floor(rand(4) * 4) + (rand(5) - 0.5) * 0.4;
			double side = rand(6) < 0.5 ? 1 : -1;
			gate = at(turn + Math.PI + side * 0.5, 0.17);
			lake = at(turn + side * Math.PI / 2, 0.44);
			lakeWide = 25 + 9 * rand(7);
			huts = at(turn + Math.PI + side * 0.1, 0.5);
			den = ice ? at(turn - side * 0.2, 0.66) : at(turn, 0.46);
		}

		private double rand(int k) {
			return Noise.rand(seed, k, 11, 0);
		}

		private Place at(double angle, double share) {
			return new Place(Math.floor(middle.x + Math.cos(angle) * share * radius), Math.floor(middle.z + Math.sin(angle) * share * radius));
		}

		/** Surface of open water. */
		public int level() {
			return base - 1;
		}
	}

	/** One vertical slice. Air occupies (floor, ceil), both ends exclusive; without any, floor is above everything. */
	public static final class Column {
		public Hall hall;
		public Land land;
		/** 0 in the middle of the hall, 1 at its wall. */
		public double d;
		public int floor;
		public int ceil;
		/** Blocks from the middle line of the nearest tunnel, how far along it, and 0 to 1 from the one hall to the other. */
		public double way;
		public int along;
		public double t;
		/** Runs from west to east, not from north to south. */
		public boolean east;
		/** The tunnel begins, in the west or the north, in a hall of the age of ice. */
		public boolean fromIce;
		public double wide;
		/** 0 on open ground, 1 on top of the glacier. */
		public double glacier;
		public boolean ice;

		public boolean open() {
			return ceil - floor > 2;
		}
	}

	public final long seed;
	private final Map<Long, Hall> halls = new ConcurrentHashMap<>();

	public EraShape(long seed) {
		this.seed = seed ^ 0x57A6E0FA6E5L;
	}

	public Hall hall(int i, int j) {
		return halls.computeIfAbsent((long) i << 32 | j & 0xFFFFFFFFL, key -> new Hall(seed, i, j));
	}

	public Hall hallAt(double x, double z) {
		return hall(Math.floorDiv((int) Math.floor(x), CELL), Math.floorDiv((int) Math.floor(z), CELL));
	}

	/** The room halfway through the tunnel to the east or to the south of a hall. */
	public Place cross(int i, int j, boolean east) {
		Hall a = hall(i, j);
		Hall b = east ? hall(i + 1, j) : hall(i, j + 1);
		double s = Math.floor(east ? (a.middle.x + b.middle.x) / 2 : (a.middle.z + b.middle.z) / 2);
		double c = Math.floor(line(a, b, east, s));
		return east ? new Place(s, c) : new Place(c, s);
	}

	private static double bend(Hall a, double t, double s, boolean east) {
		double e = Math.sin(Math.PI * t);
		return e * e * 34 * Noise.at(a.seed + (east ? 21 : 22), s / 74, 0.5) + e * 7 * Noise.at(a.seed + (east ? 23 : 24), s / 23, 0.5);
	}

	/** Where across the tunnel runs when it has come this far. */
	private static double line(Hall a, Hall b, boolean east, double s) {
		double from = east ? a.middle.x : a.middle.z;
		double to = east ? b.middle.x : b.middle.z;
		double t = Math.clamp((s - from) / (to - from), 0.0, 1.0);
		double k = Noise.smooth(0, 1, t);
		return (east ? a.middle.z : a.middle.x) * (1 - k) + (east ? b.middle.z : b.middle.x) * k + bend(a, t, s, east);
	}

	public Column column(int x, int z) {
		Column c = new Column();
		Hall h = hallAt(x, z);
		c.hall = h;
		c.ice = h.ice;
		double dx = x + 0.5 - h.middle.x;
		double dz = z + 0.5 - h.middle.z;
		double dist = Noise.hypot(dx, dz);
		double inv = dist < 1e-6 ? 0 : 1 / dist;
		double edge = 1 + 0.15 * Noise.at(h.seed + 1, dx * inv * 1.7, dz * inv * 1.7) + 0.05 * Noise.at(h.seed + 2, dx * inv * 5, dz * inv * 5) + 0.03 * Noise.at(h.seed + 3, x * 0.06, z * 0.06);
		c.d = dist / (h.radius * edge);

		// The nearer of the two tunnels that can pass here.
		c.way = 1e9;
		double wayFloor = 0;
		double wayHigh = 0;
		for (int k = 0; k < 2; k++) {
			boolean east = k == 0;
			double s = (east ? x : z) + 0.5;
			boolean before = s < (east ? h.middle.x : h.middle.z);
			Hall a = before ? east ? hall(h.i - 1, h.j) : hall(h.i, h.j - 1) : h;
			Hall b = before ? h : east ? hall(h.i + 1, h.j) : hall(h.i, h.j + 1);
			double here = line(a, b, east, s);
			double steep = (line(a, b, east, s + 2) - line(a, b, east, s - 2)) / 4;
			double off = Math.abs((east ? z : x) + 0.5 - here) / Math.sqrt(1 + steep * steep);
			if (off < c.way) {
				double from = east ? a.middle.x : a.middle.z;
				double to = east ? b.middle.x : b.middle.z;
				c.way = off;
				c.east = east;
				c.fromIce = a.ice;
				c.t = (s - from) / (to - from);
				c.along = (int) Math.floor(s - Math.floor((from + to) / 2));
				double room = 1 - Noise.smooth(7, 13, Math.abs(c.along));
				c.wide = 5.4 + 0.9 * Noise.at(a.seed + 25, s / 9, 0.5) + 5.4 * room;
				wayFloor = a.base + 1 + (b.base - a.base) * Noise.smooth(0.35, 0.65, c.t);
				wayHigh = 7.2 + 1.2 * Noise.at(a.seed + 26, s / 11, 0.5) + 3.4 * room;
			}
		}
		if (c.d < 1.04) {
			ground(c, h, x, z, wayFloor);
		} else {
			c.floor = TOP;
			c.ceil = TOP;
		}
		c.land = c.d < 1 && c.open() ? h.ice ? Land.STEPPE : Land.COAL_FOREST : Land.TUNNEL;
		if (c.way < c.wide) {
			double q = c.way / c.wide;
			double rough = Noise.at(seed + 40, x * 0.22, z * 0.22);
			int low = (int) Math.floor(wayFloor + 1.7 * q * q * q * q + 0.4 * rough);
			int high = (int) Math.floor(wayFloor + 1 + wayHigh * Math.sqrt(1 - q * q) + 0.9 * rough);
			if (high - low > 2) {
				if (c.open()) {
					c.floor = Math.min(c.floor, low);
					c.ceil = Math.max(c.ceil, high);
				} else {
					c.floor = low;
					c.ceil = high;
				}
			}
		}
		return c;
	}

	private void ground(Column c, Hall h, int x, int z, double wayFloor) {
		double hills = Noise.at(h.seed + 30, x / 47.0, z / 47.0);
		double small = Noise.at(h.seed + 31, x / 15.0, z / 15.0);
		double rim = Noise.smooth(0.86, 1.02, c.d);
		double y;
		if (h.ice) {
			y = h.base + 0.6 + 7 * Math.max(0, hills + 0.12) + 1.1 * small + 1.1;
			double lake = h.lake.to(x, z) / (h.lakeWide * (1 + 0.24 * Noise.at(h.seed + 32, x / 21.0, z / 21.0)));
			y = mix(y, h.base - 8 + 6 * lake * lake, 1 - Noise.smooth(0.82, 1.2, lake));
			// Ahead of the glacier the ground is swept level, then the wall of ice goes straight up.
			double ahead = ((x - h.middle.x) * Math.cos(h.turn) + (z - h.middle.z) * Math.sin(h.turn)) / h.radius + 0.05 * Noise.at(h.seed + 33, x / 24.0, z / 24.0) + 0.015 * Noise.at(h.seed + 34, x / 6.0, z / 6.0);
			y = mix(y, h.base + 1, Noise.smooth(0.38, 0.47, ahead));
			c.glacier = Noise.smooth(0.52, 0.565, ahead) * Noise.smooth(9, 14, c.way);
			y += c.glacier * (17 + 5 * hills + 2 * small);
		} else {
			y = h.base - 0.4 + 3.6 * small + 4.2 * hills;
			y = Math.max(y, h.base - 5);
			y = mix(h.base + 1, y, Noise.smooth(9, 17, h.den.to(x, z)));
		}
		y = mix(h.base + 1, y, Noise.smooth(GATE_FLAT, GATE_FLAT + 7, h.gate.to(x, z)));
		y = mix(h.base + 1, y, Noise.smooth(HUT_FLAT - 5, HUT_FLAT + 3, h.huts.to(x, z)));
		y += 15 * rim * rim;
		// A trodden path from the mouth of every tunnel.
		y = mix(y, wayFloor, (1 - Noise.smooth(4, 13, c.way)) * Noise.smooth(0.42, 0.62, c.d));
		double dome = Math.max(0, 1 - Math.pow(c.d, 2.8));
		double roof = h.base + 1 + (h.ice ? 66 : 58) * Math.pow(dome, 0.52) + 5 * Noise.at(h.seed + 35, x / 26.0, z / 26.0) + 1.6 * Noise.at(h.seed + 36, x / 7.0, z / 7.0);
		c.floor = (int) Math.floor(y);
		c.ceil = c.d >= 1 ? c.floor : (int) Math.floor(Math.min(roof, TOP - 6));
		if (c.ceil - c.floor < 4) {
			c.floor = c.ceil = TOP;
		}
	}

	private static double mix(double a, double b, double t) {
		return a + (b - a) * t;
	}
}
