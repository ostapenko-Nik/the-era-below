package com.lostworld.entity;

/**
 * The body of the Leviathan as a smooth hull: both what is drawn and what one stands on follow it. Everything is in blocks from its middle,
 * z towards the head, x to its left, y up.
 */
public final class LeviathanShape {
	public static final double SNOUT = 45;
	public static final double TAIL = -46;
	/** z, half width, height above the axis, depth below it. */
	private static final double[][] KEYS = {
		{-46, 1.5, 1.2, 1.4}, {-38, 2.7, 2.2, 2.5}, {-28, 5.2, 4.3, 4.6}, {-16, 8.6, 6.8, 7.6}, {-2, 11, 8.1, 10}, {12, 11.4, 8.3, 10.6}, {24, 10.4, 7.6, 9.6}, {33, 8.6, 6.2, 7.4}, {40, 5.8, 4, 4.8}, {45, 2.6, 1.6, 1.8}};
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
		return Math.max(0.2, 0.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t * t * t));
	}

	public static double width(double z) {
		return key(z, 1);
	}

	public static double height(double z) {
		return key(z, 2);
	}

	public static double depth(double z) {
		return key(z, 3);
	}

	/** Height of the back over the axis at this place, NaN beside the body. */
	public static double deck(double x, double z) {
		return side(x, z, height(Math.clamp(z, TAIL, SNOUT)));
	}

	/** Height of the belly, a negative number, NaN beside the body. */
	public static double belly(double x, double z) {
		return -side(x, z, depth(Math.clamp(z, TAIL, SNOUT)));
	}

	private static double side(double x, double z, double tall) {
		if (z < TAIL || z > SNOUT) {
			return Double.NaN;
		}
		double share = Math.abs(x) / width(z);
		return share >= 1 ? Double.NaN : tall * Math.pow(1 - Math.pow(share, BOXY), 1 / BOXY);
	}

	/** The point of the skin at an angle around the axis: 0 to the left, a quarter turn up. */
	public static double[] skin(double z, double angle) {
		double c = Math.cos(angle);
		double s = Math.sin(angle);
		double x = Math.signum(c) * Math.pow(Math.abs(c), 2 / BOXY) * width(z);
		double y = Math.signum(s) * Math.pow(Math.abs(s), 2 / BOXY) * (s > 0 ? height(z) : depth(z));
		return new double[] {x, y};
	}

	/** How far the stroke of the tail lifts the body here. The back in front of it keeps still. */
	public static double stroke(double z, double time, double strength) {
		double t = Math.max(0, (-16 - z) / 30);
		return strength * 2.6 * t * t * Math.sin(time * 0.07 + z * 0.06);
	}
}
