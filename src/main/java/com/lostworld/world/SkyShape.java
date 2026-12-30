package com.lostworld.world;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.lostworld.world.Cavern.Column;
import com.lostworld.world.Cavern.Fluid;
import com.lostworld.world.Cavern.Point;

import net.minecraft.world.phys.Vec3;

/** The upper tier of a cavern: islands hanging under the dome, the roots that hold them, and the springs of rising air between them. */
public final class SkyShape {
	public enum Kind {
		/** Where Stormcrest sits. */
		CROWN(25),
		/** Quetzalcoatlus sleeps here. */
		ROOST(21),
		/** The bell that calls to the race. */
		BELL(17),
		GARDEN(13);

		final int radius;

		Kind(int radius) {
			this.radius = radius;
		}
	}

	public static final class Isle {
		public final Kind kind;
		public final int index;
		public final int x;
		/** Level of the turf in the middle. */
		public final int y;
		public final int z;
		public final int radius;
		/** Floor and dome of the cavern in the middle. */
		public final int floor;
		public final int ceil;
		final long seed;

		Isle(Kind kind, int index, int x, int y, int z, int radius, int floor, int ceil, long seed) {
			this.kind = kind;
			this.index = index;
			this.x = x;
			this.y = y;
			this.z = z;
			this.radius = radius;
			this.floor = floor;
			this.ceil = ceil;
			this.seed = seed;
		}

		/** 0 in the middle, 1 on the rim. */
		public double at(int px, int pz) {
			double dx = px - x;
			double dz = pz - z;
			double far = Noise.hypot(dx, dz);
			return far > radius * 1.4 ? 9 : far / radius + 0.2 * Noise.at(seed + 1, px * 0.075, pz * 0.075) + 0.07 * Noise.at(seed + 2, px * 0.21, pz * 0.21);
		}

		/** Highest solid block of the island here. */
		public int top(int px, int pz, double d) {
			double swell = kind == Kind.CROWN ? 1.5 : 2.6;
			return y + (int) Math.round(swell * (0.5 - d * d) + 1.1 * Noise.at(seed + 3, px * 0.09, pz * 0.09));
		}

		public int bottom(int px, int pz, double d) {
			double body = radius * 0.62 * Math.pow(Math.max(0, 1 - d), 0.62) + 2;
			double drip = Math.max(0, Noise.at(seed + 4, px * 0.33, pz * 0.33) - 0.18) * radius * 0.9 * (1 - d * 0.6);
			return y - (int) Math.round(body + drip);
		}

		public Vec3 middle() {
			return new Vec3(x + 0.5, y, z + 0.5);
		}

		public double to(double px, double pz) {
			return Noise.hypot(px - x, pz - z);
		}
	}

	/** A patch of ground that blows upwards. */
	public record Spring(int x, int y, int z) {
	}

	private static final int GARDENS = 9;
	/** Between the treetops and the turf. */
	private static final int LEAST = 34;
	private static final Map<Long, SkyShape> KNOWN = new ConcurrentHashMap<>();

	/** Highest first: the crown, the roosts, the bell, the gardens. Empty if the dome is too low everywhere. */
	public final List<Isle> isles = new ArrayList<>();
	public final List<Spring> springs = new ArrayList<>();
	/** Islands joined by a root to walk on. */
	public final List<Isle[]> bridges = new ArrayList<>();
	/** Islands with a root that reaches down to the ground. */
	public final List<Isle> ladders = new ArrayList<>();

	private SkyShape(Cavern cavern) {
		Kind[] wanted = new Kind[4 + GARDENS];
		for (int i = 0; i < wanted.length; i++) {
			wanted[i] = i == 0 ? Kind.CROWN : i < 3 ? Kind.ROOST : i == 3 ? Kind.BELL : Kind.GARDEN;
		}
		for (int i = 0; i < wanted.length; i++) {
			Isle best = null;
			double bestScore = 0;
			for (int k = 0; k < 130; k++) {
				double a = Noise.rand(cavern.seed, i, 401, k) * Math.PI * 2;
				double r = 560 * Math.sqrt(Noise.rand(cavern.seed, i, 402, k));
				Isle isle = place(cavern, wanted[i], i, (int) (cavern.centerX + Math.cos(a) * r), (int) (cavern.centerZ + Math.sin(a) * r));
				double score = isle == null ? 0 : score(isle);
				if (score > bestScore) {
					bestScore = score;
					best = isle;
				}
			}
			if (best != null) {
				isles.add(best);
			}
		}
		for (Isle isle : isles) {
			springs(cavern, isle);
			// One in three can be climbed from the ground.
			if (isle.kind == Kind.BELL || isle.kind == Kind.GARDEN && isle.index % 3 == 0) {
				ladders.add(isle);
			}
			Isle near = isles.stream().filter(one -> one.index > isle.index && gap(one, isle) < 46 && Math.abs(one.y - isle.y) < 15).min(Comparator.comparingDouble(one -> gap(one, isle))).orElse(null);
			if (near != null) {
				bridges.add(new Isle[] {isle, near});
			}
		}
	}

	public static SkyShape of(Cavern cavern) {
		return KNOWN.computeIfAbsent(cavern.seed, seed -> new SkyShape(cavern));
	}

	public static void forget() {
		KNOWN.clear();
	}

	private static double gap(Isle a, Isle b) {
		return a.to(b.x, b.z) - a.radius - b.radius;
	}

	/** Gardens gather around the great islands; those keep apart. */
	private double score(Isle isle) {
		double near = 1e9;
		for (Isle other : isles) {
			near = Math.min(near, gap(isle, other));
		}
		if (isles.isEmpty()) {
			return isle.y - isle.floor;
		}
		if (near < (isle.kind == Kind.GARDEN ? 14 : 90)) {
			return 0;
		}
		return isle.kind == Kind.GARDEN ? 1000 - near : 1000 - Math.abs(near - 130);
	}

	private static Isle place(Cavern cavern, Kind kind, int index, int x, int z) {
		int radius = kind.radius + (kind == Kind.GARDEN ? (int) (Noise.rand(cavern.seed, x, 403, z) * 5) - 2 : 0);
		Column c = cavern.column(x, z);
		int y = c.ceil - radius / 2 - 19 - (int) (Noise.rand(cavern.seed, x, 404, z) * 9);
		if (!c.open() || c.d > 0.66 || y - c.floor < LEAST + radius * 0.4 || c.mouth > -900) {
			return null;
		}
		for (int k = 0; k < 14; k++) {
			double far = k < 6 ? radius * 0.55 : radius + 7;
			Column by = cavern.column((int) (x + Math.cos(k * 0.785) * far), (int) (z + Math.sin(k * 0.785) * far));
			// Clear of the pillars, the open eye of the dome and the hills.
			if (!by.open() || by.ceil < y + 13 || by.floor > y - radius * 0.62 - 12 || by.mouth > -900) {
				return null;
			}
		}
		return new Isle(kind, index, x, y, z, radius, c.floor, c.ceil, cavern.seed + index * 977L);
	}

	/** Two places beside an island where the ground is dry and nothing hangs overhead. */
	private void springs(Cavern cavern, Isle isle) {
		int found = 0;
		for (int k = 0; k < 24 && found < (isle.kind == Kind.GARDEN ? 1 : 2); k++) {
			double a = (Noise.rand(cavern.seed, isle.index, 405, 0) + k * 0.382) * Math.PI * 2;
			int x = (int) Math.floor(isle.x + Math.cos(a) * (isle.radius + 11 + k % 3 * 4));
			int z = (int) Math.floor(isle.z + Math.sin(a) * (isle.radius + 11 + k % 3 * 4));
			Column c = cavern.column(x, z);
			boolean free = c.open() && c.fluid == Fluid.NONE && c.ceil > isle.y + 16 && (c.zone == Cavern.Zone.JUNGLE || c.zone == Cavern.Zone.ASH);
			for (Isle other : isles) {
				free &= other.to(x, z) > other.radius * 1.25 + 5;
			}
			for (int s = 0; s < 4 && free; s++) {
				Column by = cavern.column(x + (s < 2 ? 3 : -3), z + (s % 2 == 0 ? 3 : -3));
				free = by.open() && by.fluid == Fluid.NONE && Math.abs(by.floor - c.floor) < 3;
			}
			if (free) {
				springs.add(new Spring(x, c.floor, z));
				found++;
			}
		}
	}

	public Isle first(Kind kind) {
		return isles.stream().filter(isle -> isle.kind == kind).findFirst().orElse(null);
	}

	static Point point(Isle isle) {
		return isle == null ? null : new Point(isle.x, isle.z);
	}
}
