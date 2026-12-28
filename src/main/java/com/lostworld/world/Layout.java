package com.lostworld.world;

import java.util.ArrayList;
import java.util.List;

/**
 * Where the great places of one cavern lie, drawn anew for every seed. Local coordinates, as in {@link Cavern}:
 * the chasm always runs towards positive v, everything else falls wherever there is room for it. One thing holds in
 * every cavern: the way from the entrance leads over a rift into the valley, on to the chasm, the leaning stones and the
 * lava, and to the arena last, far from where it began.
 */
final class Layout {
	/** Keeps the draws in here apart from all other uses of the seed. */
	private static final int SALT = 281;
	private static final int DRAFTS = 2500;
	private static final int TRIES = 24;

	/** A place in local coordinates. */
	record Spot(double u, double v) {
		double to(Spot other) {
			return Noise.hypot(u - other.u, v - other.v);
		}

		double angle() {
			return Math.atan2(v, u);
		}
	}

	Spot entrance;
	Spot lava;
	Spot plates;
	Spot arena;
	Spot nest;
	/** Middles of the wide and the small lowland. */
	Spot lakes;
	Spot marsh;

	/** The chasm: where its ramp begins, and the line it follows from there to the wall. */
	double start;
	private double chasmU;
	private double lean;
	private double bend;
	private double wave;
	private double phase;

	/** Along the chasm: the arch of rock that spans it, the bone maze, the line of bones, the Rootmaw. */
	double bridge;
	double mazeFrom;
	double mazeTo;
	double boneLine;
	double rootmaw;

	/** Waterfalls on the wall: direction (u, v), half width, height. */
	final double[][] falls;

	private final long seed;
	private int draw;

	Layout(long seed) {
		this.seed = seed;
		boolean found = false;
		for (int i = 0; i < DRAFTS && !found; i++) {
			found = draft();
		}
		if (!found) {
			plain();
		}
		this.falls = falls();
	}

	private double rand(double from, double to) {
		return from + (to - from) * Noise.rand(seed, draw++, SALT, 0);
	}

	private Spot polar(double from, double to) {
		double a = rand(0, Math.PI * 2);
		double r = Math.sqrt(rand(from * from, to * to));
		return new Spot(Math.cos(a) * r, Math.sin(a) * r);
	}

	double chasm(double v) {
		return chasmU + lean * (v - 0.3) + bend * Math.sin(v * wave + phase) + 0.02 * Math.sin(v * 23 + phase * 3);
	}

	/** Way from a place to the middle line of the chasm. */
	private double toChasm(Spot p) {
		double best = 9;
		for (double v = start; v < 0.95; v += 0.03) {
			best = Math.min(best, Noise.hypot(p.u - chasm(v), p.v - v));
		}
		return best;
	}

	/** Way from a place to the burnt trail between the arena and the lava lake. */
	private double toTrail(Spot p) {
		double du = lava.u - arena.u;
		double dv = lava.v - arena.v;
		double t = Math.clamp(((p.u - arena.u) * du + (p.v - arena.v) * dv) / (du * du + dv * dv), 0, 1);
		return Noise.hypot(p.u - arena.u - du * t, p.v - arena.v - dv * t);
	}

	private void chasmPlaces(boolean bridgeFirst, double shift) {
		double from = start + shift;
		bridge = from + (bridgeFirst ? 0.38 : 0.52);
		mazeFrom = from + (bridgeFirst ? 0.45 : 0.28);
		mazeTo = mazeFrom + 0.16;
		boneLine = from + (bridgeFirst ? 0.66 : 0.6);
		rootmaw = from + (bridgeFirst ? 0.74 : 0.7);
	}

	/** One try at a whole cavern, from the bulky places to the small ones; false if something did not fit. */
	private boolean draft() {
		start = rand(-0.36, -0.12);
		chasmU = rand(-0.3, 0.3);
		lean = rand(-0.35, 0.35);
		bend = rand(0.025, 0.065);
		wave = rand(6, 10);
		phase = rand(0, Math.PI * 2);
		chasmPlaces(rand(0, 1) < 0.5, rand(0, 0.07));
		if (Math.abs(chasm(0.85)) > 0.45) {
			return false;
		}
		return (lava = place(0.66, 0.74, p -> toChasm(p) > 0.37)) != null
			&& (plates = place(0.62, 0.72, p -> toChasm(p) > 0.37 && p.to(lava) > 0.68)) != null
			&& (entrance = place(0.6, 0.7, p -> toChasm(p) > 0.42 && p.to(lava) > 0.95 && p.to(plates) > 0.72 && inOrder(p))) != null
			&& (arena = place(0.15, 0.68, p -> p.to(plates) > lava.to(plates) - 0.05 && p.to(lava) > 0.4 && p.to(lava) < 0.54 && toChasm(p) > 0.21 && p.to(plates) > 0.44 && p.to(entrance) > 0.72)) != null
			&& toTrail(entrance) > 0.3
			&& (nest = place(0, 0.62, p -> toChasm(p) > 0.23 && p.to(lava) > 0.38 && p.to(plates) > 0.42 && p.to(entrance) > 0.36
				&& p.to(arena) > 0.27 && toTrail(p) > 0.18)) != null
			&& (lakes = place(0, 0.56, p -> toChasm(p) > 0.27 && p.to(lava) > 0.46 && p.to(plates) > 0.48 && p.to(entrance) > 0.38
				&& p.to(arena) > 0.33 && p.to(nest) > 0.33)) != null
			&& (marsh = place(0, 0.66, p -> toChasm(p) > 0.25 && p.to(lava) > 0.42 && p.to(plates) > 0.43 && p.to(entrance) > 0.36
				&& p.to(arena) > 0.27 && p.to(nest) > 0.25 && p.to(lakes) > 0.4)) != null;
	}

	/** Whether someone who starts here and walks around the cavern comes to the chasm, the leaning stones and the lava in this order. */
	private boolean inOrder(Spot from) {
		double chasm = Math.atan2(0.85, chasm(0.85)) - from.angle();
		double stones = plates.angle() - from.angle();
		double fire = lava.angle() - from.angle();
		return turn(chasm) < turn(stones) && turn(stones) < turn(fire) || turn(-chasm) < turn(-stones) && turn(-stones) < turn(-fire);
	}

	private static double turn(double a) {
		return a - Math.floor(a / (Math.PI * 2)) * Math.PI * 2;
	}

	private Spot place(double from, double to, java.util.function.Predicate<Spot> fits) {
		for (int i = 0; i < TRIES; i++) {
			Spot p = polar(from, to);
			if (fits.test(p)) {
				return p;
			}
		}
		return null;
	}

	/** A layout known to work, in case no draft did. */
	private void plain() {
		start = -0.16;
		chasmU = 0.12;
		lean = 0;
		bend = 0.05;
		wave = 9;
		phase = 0;
		chasmPlaces(true, 0.07);
		entrance = new Spot(-0.66, 0.05);
		lava = new Spot(0.6, -0.36);
		plates = new Spot(0.5, 0.46);
		arena = new Spot(0.2, -0.6);
		nest = new Spot(0.4, -0.03);
		lakes = new Spot(-0.12, -0.42);
		marsh = new Spot(-0.3, 0.56);
	}

	/** Streams come out of the wall all around, but not over the lava, the leaning stones or the end of the chasm. */
	private double[][] falls() {
		double[] halves = {7, 4, 5, 3.5, 6, 3, 2.5, 4, 5, 3};
		double[] heights = {40, 24, 18, 28, 36, 14, 16, 30, 34, 22};
		List<double[]> out = new ArrayList<>();
		int n = 17;
		double turn = rand(0, Math.PI * 2);
		int kind = (int) rand(0, halves.length);
		double end = Math.atan2(0.85, chasm(0.85));
		for (int i = 0; i < n; i++) {
			double a = turn + (i + rand(-0.32, 0.32)) * Math.PI * 2 / n;
			if (apart(a, lava.angle()) < 0.4 || apart(a, plates.angle()) < 0.38 || apart(a, end) < 0.13) {
				continue;
			}
			int k = kind++ % halves.length;
			out.add(new double[] {Math.cos(a), Math.sin(a), halves[k] * rand(0.85, 1.15), heights[k] * rand(0.85, 1.15)});
		}
		return out.toArray(double[][]::new);
	}

	static double apart(double a, double b) {
		return Math.abs(Math.IEEEremainder(a - b, Math.PI * 2));
	}
}
