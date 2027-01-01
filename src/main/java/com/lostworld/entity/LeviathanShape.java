package com.lostworld.entity;

/**
 * The body of the Leviathan as a smooth hull: what one stands on follows it, and tools/leviathan.py builds the drawn mesh from the numbers here.
 * Everything is in blocks from its middle, z towards the head, x to its left, y up. A line along the flank, which on the head is the line of the mouth,
 * parts it into an upper and a lower half.
 */
public final class LeviathanShape {
	public static final double SNOUT = 47;
	public static final double TAIL = -46;
	/** From here on the snout rounds off. */
	private static final double ROUND = 41;
	/** z, height of the line, half width above it, half width below it, height over it, depth under it. */
	private static final double[][] KEYS = {
		{-46, 0.3, 1.0, 1.0, 1.1, 1.2}, {-38, 0.2, 1.9, 1.9, 2.3, 2.5}, {-28, 0, 4.4, 4.4, 4.4, 4.6}, {-16, 0, 8.2, 8.2, 6.8, 7.6}, {-2, 0, 10.8, 10.8, 8.1, 9.8}, {10, -0.6, 11.3, 11.4, 8.8, 10.2},
		{19, -2.6, 10.7, 11.1, 10.6, 8.6}, {26, -1.5, 9.5, 10.5, 9.0, 8.8}, {33, -0.3, 7.9, 9.3, 6.9, 7.8}, {41, 0.4, 5.9, 7.2, 4.9, 5.6}, {47, 0.6, 4.6, 5.8, 3.8, 4.4}};
	/** How boxy the cross section is: 2 would be an ellipse. */
	private static final double BOXY = 2.6;

	private LeviathanShape() {
	}

	private static double key(double z, int what) {
		int i = 0;
		while (i < KEYS.length - 2 && z > KEYS[i + 1][0]) {
			i++;
		}
		double a = KEYS[Math.max(0, i - 1)][what];
		double b = KEYS[i][what];
		double c = KEYS[i + 1][what];
		double d = KEYS[Math.min(KEYS.length - 1, i + 2)][what];
		double t = Math.clamp((z - KEYS[i][0]) / (KEYS[i + 1][0] - KEYS[i][0]), 0.0, 1.0);
		double v = 0.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t * t * t);
		return what == 1 ? v : Math.max(0.2, v) * snout(z);
	}

	private static double snout(double z) {
		return z <= ROUND ? 1 : Math.pow(Math.max(0, 1 - Math.pow((z - ROUND) / (SNOUT - ROUND), 2.3)), 1 / 2.3);
	}

	/** Half the width of the back. */
	public static double width(double z) {
		return key(z, 2);
	}

	/** The ridge of the back over the axis. */
	public static double height(double z) {
		return key(z, 1) + key(z, 4);
	}

	/** The keel under the axis, a positive number. */
	public static double depth(double z) {
		return key(z, 5) - key(z, 1);
	}

	/** Height of the back over the axis at this place, NaN beside the body. */
	public static double deck(double x, double z) {
		return z < TAIL || z > SNOUT ? Double.NaN : key(z, 1) + arc(x, key(z, 2)) * key(z, 4);
	}

	/** Height of the belly, a negative number, NaN beside the body. */
	public static double belly(double x, double z) {
		return z < TAIL || z > SNOUT ? Double.NaN : key(z, 1) - arc(x, key(z, 3)) * key(z, 5);
	}

	private static double arc(double x, double wide) {
		double share = Math.abs(x) / wide;
		return share >= 1 ? Double.NaN : Math.pow(1 - Math.pow(share, BOXY), 1 / BOXY);
	}

	/** How far the stroke of the tail lifts the body here. The back in front of it keeps still. */
	public static double stroke(double z, double time, double strength) {
		double t = Math.max(0, (-16 - z) / 30);
		return strength * 2.6 * t * t * Math.sin(time * 0.07 + z * 0.06);
	}
}
