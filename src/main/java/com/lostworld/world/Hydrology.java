package com.lostworld.world;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

import com.lostworld.world.Cavern.Column;
import com.lostworld.world.Cavern.Zone;

/**
 * Decides where water goes by letting it run over the finished dry terrain instead of drawing lakes and rivers.
 *
 * <ol>
 * <li>The dry land is sampled on a coarse grid.</li>
 * <li>A priority flood grows from the bone chasm, the only drain. It gives every cell the way downhill and the level at
 * which its hollow would spill over.</li>
 * <li>Every waterfall on the wall sends a stream down that way; streams that meet join and get wider.</li>
 * <li>A hollow crossed by a stream fills up and becomes a lake whose shore is simply a contour line of the terrain. Deep hollows
 * are only filled part of the way, and the stream cuts a gorge through their rim, as real rivers do.</li>
 * </ol>
 *
 * The result is computed once per cavern and only read afterwards, so chunks still generate in any order.
 */
final class Hydrology {
	private static final int STEP = 3;
	/** Cells of a stream that belong to the pool under its waterfall. */
	private static final int HEAD = 5;
	private static final int N = Cavern.MAX_REACH * 2 / STEP + 1;
	private static final int BUCKET = 16;
	private static final int MAX_LAKE_DEPTH = 8;
	private static final int DRY = Integer.MIN_VALUE;

	/** A point of a stream. {@code level} is DRY where it has just gone over the edge of the chasm. */
	record Sample(double x, double z, int level, double half, int fallTop) {
	}

	private final Cavern cavern;
	private final int originX;
	private final int originZ;
	private final int[] lake = new int[N * N];
	private final Map<Long, List<Sample>> buckets = new HashMap<>();
	/** Falls whose stream found a way to the chasm. The others stay dry. */
	final boolean[] active;

	Hydrology(Cavern cavern) {
		this.cavern = cavern;
		this.active = new boolean[cavern.plan.falls.length];
		this.originX = cavern.centerX - N / 2 * STEP;
		this.originZ = cavern.centerZ - N / 2 * STEP;
		Arrays.fill(lake, DRY);
		run();
	}

	private void run() {
		double[] land = new double[N * N];
		double[] fill = new double[N * N];
		int[] parent = new int[N * N];
		boolean[] blocked = new boolean[N * N];
		Arrays.fill(fill, Double.POSITIVE_INFINITY);
		Arrays.fill(parent, -1);
		PriorityQueue<double[]> queue = new PriorityQueue<>((a, b) -> Double.compare(a[0], b[0]));
		for (int i = 0; i < N * N; i++) {
			int x = originX + i % N * STEP;
			int z = originZ + i / N * STEP;
			Column c = new Column();
			land[i] = cavern.land(c, x, z);
			if (c.zone == Zone.CHASM && land[i] < -45) {
				fill[i] = land[i];
				queue.add(new double[] {land[i], i});
			} else {
				blocked[i] = c.d >= 0.885 || c.zone != Zone.JUNGLE && c.zone != Zone.CHASM || c.shaftDist < 24
					|| cavern.pillarDistance(x, z) < 7 || cavern.nearBridge(x, z);
			}
		}
		while (!queue.isEmpty()) {
			double[] entry = queue.poll();
			int i = (int) entry[1];
			for (int n : around(i)) {
				if (n >= 0 && !blocked[n] && fill[n] == Double.POSITIVE_INFINITY) {
					fill[n] = Math.max(land[n], fill[i]);
					parent[n] = i;
					queue.add(new double[] {fill[n], n});
				}
			}
		}

		// Hollows: connected cells below a common spill level.
		int[] hollow = new int[N * N];
		List<int[]> hollows = new ArrayList<>();
		Arrays.fill(hollow, -1);
		for (int i = 0; i < N * N; i++) {
			if (hollow[i] < 0 && isHollow(land, fill, i)) {
				int id = hollows.size();
				ArrayDeque<Integer> open = new ArrayDeque<>(List.of(i));
				List<Integer> cells = new ArrayList<>();
				hollow[i] = id;
				while (!open.isEmpty()) {
					int k = open.poll();
					cells.add(k);
					for (int n : around(k)) {
						if (n >= 0 && hollow[n] < 0 && isHollow(land, fill, n) && fill[n] == fill[i]) {
							hollow[n] = id;
							open.add(n);
						}
					}
				}
				hollows.add(cells.stream().mapToInt(Integer::intValue).toArray());
			}
		}
		double[] cap = new double[hollows.size()];
		for (int id = 0; id < cap.length; id++) {
			double lowest = Arrays.stream(hollows.get(id)).mapToDouble(k -> land[k]).min().orElse(0);
			cap[id] = Math.min(fill[hollows.get(id)[0]], lowest + MAX_LAKE_DEPTH);
		}

		// Streams.
		double[] surface = new double[N * N];
		int[] flow = new int[N * N];
		Arrays.fill(surface, Double.POSITIVE_INFINITY);
		int[] springs = new int[cavern.plan.falls.length];
		for (int f = 0; f < springs.length; f++) {
			springs[f] = spring(f, fill);
			active[f] = springs[f] >= 0;
			double level = Double.POSITIVE_INFINITY;
			for (int i = springs[f]; i >= 0; i = parent[i]) {
				level = Math.min(level, Math.min(fill[i], surface[i]));
				if (hollow[i] >= 0) {
					level = Math.min(level, cap[hollow[i]]);
				}
				surface[i] = level;
				flow[i]++;
			}
		}
		for (int[] cells : hollows) {
			double level = Double.POSITIVE_INFINITY;
			for (int k : cells) {
				level = Math.min(level, surface[k]);
			}
			if (level == Double.POSITIVE_INFINITY) {
				continue;
			}
			for (int k : cells) {
				if (flow[k] > 0) {
					surface[k] = level;
				}
				if (cells.length > 5 && land[k] < level - 1) {
					lake[k] = (int) Math.floor(level) - 1;
				}
			}
		}

		boolean[] drawn = new boolean[N * N];
		for (int spring : springs) {
			List<Integer> path = new ArrayList<>();
			for (int i = spring; i >= 0; i = parent[i]) {
				path.add(i);
				if (drawn[i]) {
					break;
				}
				drawn[i] = true;
			}
			trace(path, parent, surface, flow);
		}
	}

	private static boolean isHollow(double[] land, double[] fill, int i) {
		return fill[i] != Double.POSITIVE_INFINITY && fill[i] - land[i] > 0.05;
	}

	private static int[] around(int i) {
		int x = i % N;
		int z = i / N;
		int[] out = new int[8];
		int k = 0;
		for (int dz = -1; dz <= 1; dz++) {
			for (int dx = -1; dx <= 1; dx++) {
				if (dx != 0 || dz != 0) {
					out[k++] = x + dx < 0 || z + dz < 0 || x + dx >= N || z + dz >= N ? -1 : i + dz * N + dx;
				}
			}
		}
		return out;
	}

	/** The grid cell at the foot of a waterfall, or -1 if water cannot get away from there. */
	private int spring(int fall, double[] fill) {
		double[] dir = cavern.plan.falls[fall];
		for (double r = 1.35; r > 0.5; r -= 0.003) {
			Cavern.Point p = cavern.toWorld(dir[0] * r, dir[1] * r);
			if (cavern.wallDistance(p.x(), p.z()) < 0.872) {
				int x = (int) Math.round((p.x() - originX) / STEP);
				int z = (int) Math.round((p.z() - originZ) / STEP);
				int i = z * N + x;
				return x > 0 && z > 0 && x < N && z < N && fill[i] != Double.POSITIVE_INFINITY ? i : -1;
			}
		}
		return -1;
	}

	/** Rounds the grid path off and stores it as points about one block apart. */
	private void trace(List<Integer> path, int[] parent, double[] surface, int[] flow) {
		int n = path.size();
		if (n < 2) {
			return;
		}
		double[] xs = new double[n];
		double[] zs = new double[n];
		for (int k = 0; k < n; k++) {
			double x = 0;
			double z = 0;
			double weight = 0;
			for (int o = -2; o <= 2; o++) {
				int m = Math.clamp(k + o, 0, n - 1);
				double w = 3 - Math.abs(o);
				x += w * (originX + path.get(m) % N * STEP);
				z += w * (originZ + path.get(m) / N * STEP);
				weight += w;
			}
			xs[k] = x / weight;
			zs[k] = z / weight;
		}
		int previous = DRY;
		int sinceDrop = 99;
		int dropFrom = DRY;
		for (int k = 0; k + 1 < n; k++) {
			for (int s = 0; s < 4; s++) {
				double t = s / 4.0;
				int at = t < 0.5 ? k : k + 1;
				int cell = path.get(at);
				if (at < HEAD && n > HEAD + 1 && lake[cell] == DRY) {
					// The wide pool at the head is dug in, so that it never stands above the stream it feeds.
					cell = path.get(HEAD);
				}
				int level = parent[cell] < 0 ? DRY : (int) Math.floor(surface[cell]) - 1;
				if (previous != DRY && (level == DRY || previous - level >= 2)) {
					dropFrom = previous;
					sinceDrop = 0;
				}
				double x = xs[k] + (xs[k + 1] - xs[k]) * t;
				double z = zs[k] + (zs[k + 1] - zs[k]) * t;
				double half = 2 + 1.5 * Math.sqrt(flow[cell]) + 1.3 * Noise.at(cavern.seed + 60, x * 0.07, z * 0.07);
				if (k < 2) {
					half = Math.max(half, 9 - k * 2);
				}
				Sample sample = new Sample(x, z, level, half, sinceDrop < 2 ? dropFrom : DRY);
				buckets.computeIfAbsent(key(Math.floorDiv((int) Math.floor(x), BUCKET), Math.floorDiv((int) Math.floor(z), BUCKET)), q -> new ArrayList<>()).add(sample);
				sinceDrop++;
				if (level == DRY && sinceDrop > 2) {
					return;
				}
				previous = level == DRY ? previous : level;
			}
		}
	}

	private static long key(int x, int z) {
		return (long) x << 32 | z & 0xFFFFFFFFL;
	}

	private int lakeAround(int x, int z, int reach) {
		int gx = Math.floorDiv(x - originX + STEP / 2, STEP);
		int gz = Math.floorDiv(z - originZ + STEP / 2, STEP);
		int best = DRY;
		for (int i = -reach; i <= reach; i++) {
			for (int j = -reach; j <= reach; j++) {
				if (gx + i >= 0 && gz + j >= 0 && gx + i < N && gz + j < N) {
					best = Math.max(best, lake[(gz + j) * N + gx + i]);
				}
			}
		}
		return best;
	}

	/** Cuts beds and shores into the dry height and marks the water. */
	double apply(Column c, int x, int z, double h) {
		if (c.d >= 0.9) {
			return h;
		}
		boolean dry = c.zone != Zone.JUNGLE && c.zone != Zone.CHASM || c.shaftDist < 24 || cavern.nearBridge(x, z);
		if (dry) {
			// Lava, plates and the like start here: a natural dam holds the water back, like the tufa barriers of Plitvice.
			int edge = lakeAround(x, z, 2);
			h = edge != DRY && h < edge ? edge + 0.2 : h;
		}
		int level = dry ? DRY : lakeAround(x, z, 1);
		if (level != DRY && c.zone == Zone.JUNGLE) {
			if (h < level) {
				c.zone = Zone.LAKE;
				c.fluid = Cavern.Fluid.WATER;
				c.fluidLevel = level;
				return h;
			}
			if (h < level + 1.3) {
				c.zone = Zone.LAKE;
			}
		}

		Sample near = null;
		double best = 1e9;
		int bx = Math.floorDiv(x, BUCKET);
		int bz = Math.floorDiv(z, BUCKET);
		for (int i = -1; i <= 1; i++) {
			for (int j = -1; j <= 1; j++) {
				for (Sample s : buckets.getOrDefault(key(bx + i, bz + j), List.of())) {
					double dist = Noise.hypot(x + 0.5 - s.x, z + 0.5 - s.z);
					if (dist - s.half < best) {
						best = dist - s.half;
						near = s;
					}
				}
			}
		}
		if (dry) {
			return near != null && near.level != DRY && best < 2 ? Math.max(h, near.level + 0.2) : h;
		}
		if (near != null && best < 6) {
			if (near.level == DRY) {
				// Over the edge of the chasm.
				if (best < 0) {
					c.zone = Zone.CHASM;
					c.fluid = Cavern.Fluid.WATER;
					c.fluidLevel = Cavern.BOTTOM;
					c.fallTop = near.fallTop;
					return Math.min(h, -54);
				}
				return h;
			}
			if (best < 0) {
				c.zone = Zone.RIVER;
				c.fluid = Cavern.Fluid.WATER;
				c.fluidLevel = near.level;
				c.fallTop = near.fallTop;
				double bed = near.level - 0.5 - Math.min(2.6, -best * 1.1);
				return Math.clamp(h, near.level - 4.0, bed);
			}
			if (best < 1.6) {
				c.zone = c.zone == Zone.JUNGLE ? Zone.RIVER : c.zone;
				return Math.clamp(h, near.level + 0.2, near.level + 0.4 + best * 2);
			}
			return Math.min(h, near.level + 0.4 + best * 2);
		}
		if (level == DRY) {
			// Keep the shore closed where the coarse grid and the real terrain disagree by a block.
			int edge = lakeAround(x, z, 2);
			if (edge != DRY && h < edge) {
				return edge + 0.2;
			}
		}
		return h;
	}
}
