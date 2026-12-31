package com.lostworld.world;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import com.lostworld.world.SeaShape.Place;

/**
 * Form of the waters below the Abyss: a flooded cavern without a sky. Water stands at one level everywhere, and as the roof hangs lower
 * than that there is air only where it rises into a dome. Everything follows from the seed and the place, so chunks can come in any order.
 */
public final class DeepShape {
	public static final int LEVEL = 100;
	public static final int BOTTOM = -64;
	/** Highest rock above the roof. */
	public static final int TOP = 188;
	/** One rift in each cell of this size, if a trench of the sea above runs through it. */
	public static final int RIFT_CELL = 896;
	public static final int HOLLOW_CELL = 200;
	public static final int FIELD_CELL = 520;
	public static final int GRAVE_CELL = 640;
	public static final int VAULT_CELL = 1400;
	public static final double FIELD_RADIUS = 96;
	public static final double GRAVE_RADIUS = 104;
	public static final double VAULT_RADIUS = 118;
	public static final int VAULT_FLOOR = -38;
	private static final int RIFT_HOLLOW = 46;

	public enum Land { PLAIN, SMOKERS, GRAVES, HOLLOW, VAULT }

	/** A dome with air under it and an island in the middle. */
	public record Hollow(int x, int z, int radius, int kind) {
		public double to(double px, double pz) {
			return Noise.hypot(px - x, pz - z);
		}

		/** Where the island meets the water. */
		public double shore() {
			return radius * 0.45;
		}
	}

	public static final class Column {
		/** Top solid block. */
		public int floor;
		/** Lowest block of the roof. */
		public int ceil;
		public Land land = Land.PLAIN;
		/** Blocks to the middle of each. */
		public double field;
		public double grave;
		public double vault;
		/** The closest dome and how far away its middle is, or null. */
		public Hollow hollow;
		public double dome = 1e9;

		public boolean airy() {
			return ceil > LEVEL + 2;
		}
	}

	public final long seed;
	private final SeaShape sea;
	private final Map<Long, Optional<Place>> rifts = new ConcurrentHashMap<>();
	private final Map<Long, Optional<Hollow>> hollows = new ConcurrentHashMap<>();
	private final Map<Long, Place> fields = new ConcurrentHashMap<>();
	private final Map<Long, Place> graves = new ConcurrentHashMap<>();
	private final Map<Long, Place> vaults = new ConcurrentHashMap<>();

	public DeepShape(long seed) {
		this.seed = seed ^ 0x7D33B0770AL;
		sea = new SeaShape(seed);
	}

	private static long key(int cx, int cz) {
		return (long) cx << 32 | cz & 0xFFFFFFFFL;
	}

	private Place inCell(int cell, int cx, int cz, int salt, double spread) {
		return new Place((int) Math.floor((cx + 0.5 + spread * (Noise.rand(seed, cx, salt, cz) - 0.5)) * cell), (int) Math.floor((cz + 0.5 + spread * (Noise.rand(seed, cx, salt + 1, cz) - 0.5)) * cell));
	}

	/** The rift of this cell: a spot in the deepest part of a trench of the hushed sea. Null where no trench is wide enough. */
	public Place riftIn(int cx, int cz) {
		return rifts.computeIfAbsent(key(cx, cz), k -> {
			Place best = null;
			double low = SeaShape.LEVEL - 78;
			for (int i = 0; i < 40; i++) {
				for (int j = 0; j < 40; j++) {
					int x = cx * RIFT_CELL + 48 + i * 20 + (int) (Noise.rand(seed, cx * 40 + i, 11, cz * 40 + j) * 14);
					int z = cz * RIFT_CELL + 48 + j * 20 + (int) (Noise.rand(seed, cx * 40 + i, 12, cz * 40 + j) * 14);
					if (!sea.trenchy(x, z)) {
						continue;
					}
					SeaShape.Column c = sea.column(x, z);
					if (c.land != SeaShape.Land.ABYSS || c.floor >= low) {
						continue;
					}
					double worst = c.floor;
					for (int s = 0; s < 8 && worst < low; s++) {
						SeaShape.Column by = sea.column(x + (int) Math.round(Math.cos(s * 0.785) * 9), z + (int) Math.round(Math.sin(s * 0.785) * 9));
						worst = Math.max(worst, by.floor);
					}
					if (worst < low) {
						low = worst;
						best = new Place(x, z);
					}
				}
			}
			return Optional.ofNullable(best);
		}).orElse(null);
	}

	/** The closest rift of the cells around, or null. */
	public Place rift(double x, double z) {
		return nearest(RIFT_CELL, x, z, this::riftIn);
	}

	/** The height of the sea floor above under a rift. */
	public int trench(Place rift) {
		return sea.column(rift.x(), rift.z()).floor;
	}

	public Place vaultIn(int cx, int cz) {
		return vaults.computeIfAbsent(key(cx, cz), k -> best(VAULT_CELL, cx, cz, 30, place -> {
			Place rift = rift(place.x(), place.z());
			return rift == null ? 1 : rift.to(place.x(), place.z()) - 300;
		}));
	}

	public Place vault(double x, double z) {
		return nearest(VAULT_CELL, x, z, this::vaultIn);
	}

	public Place graveIn(int cx, int cz) {
		return graves.computeIfAbsent(key(cx, cz), k -> best(GRAVE_CELL, cx, cz, 130, place -> Math.min(vault(place.x(), place.z()).to(place.x(), place.z()) - VAULT_RADIUS - GRAVE_RADIUS - 60, away(place) - GRAVE_RADIUS - 80)));
	}

	public Place grave(double x, double z) {
		return nearest(GRAVE_CELL, x, z, this::graveIn);
	}

	public Place fieldIn(int cx, int cz) {
		return fields.computeIfAbsent(key(cx, cz), k -> best(FIELD_CELL, cx, cz, 230, place -> Math.min(Math.min(vault(place.x(), place.z()).to(place.x(), place.z()) - VAULT_RADIUS - FIELD_RADIUS - 50, grave(place.x(), place.z()).to(place.x(), place.z()) - GRAVE_RADIUS - FIELD_RADIUS - 30),
			away(place) - FIELD_RADIUS - 70)));
	}

	public Place field(double x, double z) {
		return nearest(FIELD_CELL, x, z, this::fieldIn);
	}

	private double away(Place place) {
		Place rift = rift(place.x(), place.z());
		return rift == null ? 1e6 : rift.to(place.x(), place.z());
	}

	/** The dome of this cell, clear of everything larger, or null. */
	public Hollow hollowIn(int cx, int cz) {
		return hollows.computeIfAbsent(key(cx, cz), k -> {
			for (int i = 0; i < 8; i++) {
				Place place = inCell(HOLLOW_CELL, cx, cz, 330 + 2 * i, 0.6);
				if (vault(place.x(), place.z()).to(place.x(), place.z()) < VAULT_RADIUS + 90 || grave(place.x(), place.z()).to(place.x(), place.z()) < GRAVE_RADIUS + 50 || field(place.x(), place.z()).to(place.x(), place.z()) < FIELD_RADIUS + 40 || away(place) < 130) {
					continue;
				}
				return Optional.of(new Hollow(place.x(), place.z(), 26 + (int) (18 * Noise.rand(seed, cx, 350, cz)), 1 + (int) (3 * Noise.rand(seed, cx, 351, cz))));
			}
			return Optional.empty();
		}).orElse(null);
	}

	/** The dome around the lower end of a rift. */
	public static Hollow landing(Place rift) {
		return new Hollow(rift.x(), rift.z(), RIFT_HOLLOW, 0);
	}

	/** The middle of the ring in the dome of a rift: in the water before the shore. */
	public static Place ring(Place rift) {
		return new Place(rift.x(), rift.z() + (int) Math.round(landing(rift).shore()) + 16);
	}

	/** The dome closest to a place, or null if there is none around. */
	public Hollow hollow(double x, double z) {
		Hollow best = null;
		int cx = (int) Math.floor(x / HOLLOW_CELL);
		int cz = (int) Math.floor(z / HOLLOW_CELL);
		for (int i = -1; i <= 1; i++) {
			for (int j = -1; j <= 1; j++) {
				Hollow one = hollowIn(cx + i, cz + j);
				if (one != null && (best == null || one.to(x, z) < best.to(x, z))) {
					best = one;
				}
			}
		}
		Place rift = rift(x, z);
		return rift != null && (best == null || rift.to(x, z) < best.to(x, z)) ? landing(rift) : best;
	}

	private interface Room {
		double at(Place place);
	}

	/** The first place with room to spare, or the roomiest of those tried. */
	private Place best(int cell, int cx, int cz, int salt, Room room) {
		Place best = null;
		double most = -1e9;
		for (int i = 0; i < 40 && most < 0; i++) {
			Place place = inCell(cell, cx, cz, salt + 2 * i, 0.74);
			double here = room.at(place);
			if (here > most) {
				most = here;
				best = place;
			}
		}
		return best;
	}

	private interface Spot {
		Place in(int cx, int cz);
	}

	private static Place nearest(int cell, double x, double z, Spot spot) {
		int cx = (int) Math.floor(x / cell);
		int cz = (int) Math.floor(z / cell);
		Place best = null;
		for (int i = -1; i <= 1; i++) {
			for (int j = -1; j <= 1; j++) {
				Place place = spot.in(cx + i, cz + j);
				if (place != null && (best == null || place.to(x, z) < best.to(x, z))) {
					best = place;
				}
			}
		}
		return best;
	}

	public Column column(int x, int z) {
		Column c = new Column();
		c.vault = vault(x, z).to(x, z);
		c.grave = grave(x, z).to(x, z);
		c.field = field(x, z).to(x, z);
		c.hollow = hollow(x, z);
		c.dome = c.hollow == null ? 1e9 : c.hollow.to(x, z);
		double wobble = 9 * Noise.at(seed + 1, x / 34.0, z / 34.0) + 3 * Noise.at(seed + 2, x / 11.0, z / 11.0);
		double rough = Noise.at(seed + 3, x / 15.0, z / 15.0);
		// The plain: long swells of mud, terraces of rock and here and there a gorge.
		double swell = Noise.at(seed + 4, x / 130.0, z / 130.0);
		double height = 14 + 20 * swell + 7 * Noise.at(seed + 5, x / 46.0, z / 46.0) + 1.8 * rough;
		double shelf = Noise.smooth(0.05, 0.4, Noise.at(seed + 6, x / 90.0, z / 90.0));
		double step = 9;
		double terrace = Math.floor(height / step) * step + step * Noise.smooth(0.55, 0.95, height / step - Math.floor(height / step));
		height += (terrace + rough - height) * shelf;
		double gorge = Math.abs(Noise.at(seed + 7, x / 160.0, z / 160.0));
		height -= 26 * (1 - Noise.smooth(0.03, 0.085, gorge));
		double roof = 82 + 9 * Noise.at(seed + 8, x / 80.0, z / 80.0) + 3 * Noise.at(seed + 9, x / 19.0, z / 19.0);
		double teeth = Noise.at(seed + 10, x / 9.0, z / 9.0);
		if (teeth > 0.34) {
			roof -= (teeth - 0.34) * 70 * Noise.smooth(-0.1, 0.3, Noise.at(seed + 11, x / 70.0, z / 70.0));
		}
		// Needles of rock that stand up from the plain.
		double needle = Noise.at(seed + 12, x / 14.0, z / 14.0);
		double needles = needle > 0.5 ? (needle - 0.5) * 150 * Noise.smooth(0.0, 0.3, Noise.at(seed + 13, x / 100.0, z / 100.0)) : 0;
		double fields = 1 - Noise.smooth(FIELD_RADIUS - 24, FIELD_RADIUS + 14, c.field + wobble);
		double graves = 1 - Noise.smooth(GRAVE_RADIUS - 20, GRAVE_RADIUS + 26, c.grave + wobble);
		double vault = 1 - Noise.smooth(VAULT_RADIUS - 26, VAULT_RADIUS + 8, c.vault + 0.6 * wobble);
		height += needles * (1 - fields) * (1 - graves) * (1 - vault);
		// Smokers stand in a cracked basin, ships on a wide level bed of mud.
		height += (-10 + 3 * Noise.at(seed + 14, x / 24.0, z / 24.0) + 1.6 * rough - height) * fields;
		height += (2 + 3.4 * Noise.at(seed + 15, x / 60.0, z / 60.0) + 0.7 * rough - height) * graves;
		roof += (88 - roof) * Math.max(fields, graves) * 0.8;
		double pillar = Noise.at(seed + 16, x / 40.0, z / 40.0);
		if (pillar > 0.55) {
			double t = (pillar - 0.55) * 26 * (1 - Math.max(vault, Math.max(fields, graves)));
			roof -= t * t * 40;
			height += Math.max(0, t * t * 26 - 4);
		}
		if (c.dome < 110) {
			// A mountain under water whose top stands in the air of the dome.
			Hollow h = c.hollow;
			double r = c.dome + 0.35 * wobble * Noise.smooth(4, 16, c.dome);
			double shore = h.shore();
			double top = LEVEL + 1.4 + 2.6 * Noise.smooth(0, shore, shore - r) + 0.8 * rough * Noise.smooth(0, 6, shore - r);
			double mount = r < shore ? top : LEVEL + 1.4 - Math.min(9, (r - shore) * 0.9) - Math.max(0, r - shore - 10) * 2.3;
			height = Math.max(Math.min(height, r < h.radius + 6 ? LEVEL - 14 : height), mount);
			double span = r / h.radius;
			if (span < 1.25) {
				double dome = LEVEL + (h.kind == 0 ? 27 : 13 + 0.34 * h.radius) * Math.sqrt(Math.max(0, 1 - span * span)) - Math.max(0, span - 1) * 90 + 1.5 * Noise.at(seed + 17, x / 9.0, z / 9.0);
				double teeth2 = Noise.at(seed + 18, x / 6.0, z / 6.0);
				dome -= teeth2 > 0.4 ? (teeth2 - 0.4) * 22 * Noise.smooth(3, 9, dome - LEVEL) : 0;
				double mix = 1 - Noise.smooth(1.02, 1.25, span);
				roof += (dome - roof) * mix;
			}
		}
		if (vault > 0) {
			double bowl = VAULT_FLOOR + 14 * Noise.smooth(60, VAULT_RADIUS, c.vault) + 2 * rough;
			// Three rocks at its edge to rest on.
			Place middle = vault(x, z);
			for (int i = 0; i < 3; i++) {
				Place isle = isle(middle, i);
				double r = isle.to(x, z) + 0.3 * wobble;
				if (r < 60) {
					bowl = Math.max(bowl, r < 8 ? LEVEL + 2.4 - 0.12 * r + 0.5 * rough : LEVEL + 1.4 - (r - 8) * 2.9);
				}
			}
			height += (bowl - height) * vault;
			double span = Math.min(1.1, (c.vault + 0.4 * wobble) / (VAULT_RADIUS - 8));
			double dome = LEVEL + 58 * Math.sqrt(Math.max(0, 1 - span * span)) - Math.max(0, span - 1) * 200 + 3 * Noise.at(seed + 19, x / 22.0, z / 22.0);
			dome -= teeth > 0.3 ? (teeth - 0.3) * 60 * Noise.smooth(12, 30, dome - LEVEL) : 0;
			roof += (dome - roof) * Noise.smooth(0, 0.4, vault);
		}
		c.land = vault > 0.5 ? Land.VAULT : graves > 0.5 ? Land.GRAVES : fields > 0.5 ? Land.SMOKERS : c.hollow != null && c.dome < c.hollow.radius + 4 ? Land.HOLLOW : Land.PLAIN;
		c.floor = (int) Math.floor(Math.clamp(height, BOTTOM + 10, LEVEL + 12.0));
		c.ceil = (int) Math.floor(Math.clamp(roof, c.floor + 1, TOP - 8.0));
		// Neither a skin of air over the water nor a slit too low to swim through.
		if (c.ceil == LEVEL + 1 || c.ceil == LEVEL + 2) {
			c.ceil = LEVEL;
		}
		return c;
	}

	/** One of the three rocks in a vault. */
	public Place isle(Place vault, int i) {
		double a = 6.28 * Noise.rand(seed, vault.x(), 400, vault.z()) + i * 2.09;
		return new Place(vault.x() + (int) Math.round(Math.cos(a) * 92), vault.z() + (int) Math.round(Math.sin(a) * 92));
	}
}
