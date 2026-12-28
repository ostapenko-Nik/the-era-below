package com.lostworld.world;

/** Small hash based gradient noise. Stateless, so chunks can be generated in any order. */
public final class Noise {
	private Noise() {
	}

	public static long hash(long seed, int x, int y, int z) {
		long h = seed ^ x * 0x9E3779B97F4A7C15L ^ y * 0xC2B2AE3D27D4EB4FL ^ z * 0x165667B19E3779F9L;
		h = (h ^ h >>> 30) * 0xBF58476D1CE4E5B9L;
		h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
		return h ^ h >>> 31;
	}

	/** Math.hypot guards against overflow at the cost of ten times the work, and nothing here is anywhere near that large. */
	public static double hypot(double a, double b) {
		return Math.sqrt(a * a + b * b);
	}

	/** Uniform value in [0, 1). */
	public static double rand(long seed, int x, int y, int z) {
		return (hash(seed, x, y, z) >>> 11) * 0x1.0p-53;
	}

	private static double fade(double t) {
		return t * t * t * (t * (t * 6 - 15) + 10);
	}

	private static double grad(long seed, int ix, int iy, int iz, double x, double y, double z) {
		int h = (int) (hash(seed, ix, iy, iz) & 15);
		double u = h < 8 ? x : y;
		double v = h < 4 ? y : h == 12 || h == 14 ? x : z;
		return ((h & 1) == 0 ? u : -u) + ((h & 2) == 0 ? v : -v);
	}

	private static double lerp(double t, double a, double b) {
		return a + t * (b - a);
	}

	/** Gradient noise, roughly in [-1, 1]. */
	public static double at(long seed, double x, double y, double z) {
		int ix = (int) Math.floor(x);
		int iy = (int) Math.floor(y);
		int iz = (int) Math.floor(z);
		double fx = x - ix;
		double fy = y - iy;
		double fz = z - iz;
		double u = fade(fx);
		double v = fade(fy);
		double w = fade(fz);
		return lerp(w,
			lerp(v,
				lerp(u, grad(seed, ix, iy, iz, fx, fy, fz), grad(seed, ix + 1, iy, iz, fx - 1, fy, fz)),
				lerp(u, grad(seed, ix, iy + 1, iz, fx, fy - 1, fz), grad(seed, ix + 1, iy + 1, iz, fx - 1, fy - 1, fz))),
			lerp(v,
				lerp(u, grad(seed, ix, iy, iz + 1, fx, fy, fz - 1), grad(seed, ix + 1, iy, iz + 1, fx - 1, fy, fz - 1)),
				lerp(u, grad(seed, ix, iy + 1, iz + 1, fx, fy - 1, fz - 1), grad(seed, ix + 1, iy + 1, iz + 1, fx - 1, fy - 1, fz - 1))));
	}

	public static double at(long seed, double x, double z) {
		return at(seed, x, 0.5, z);
	}

	public static double smooth(double a, double b, double x) {
		double t = Math.clamp((x - a) / (b - a), 0.0, 1.0);
		return t * t * (3 - 2 * t);
	}
}
