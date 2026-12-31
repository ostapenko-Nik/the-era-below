package com.lostworld.world;

/**
 * Form of the hushed sea, the tier below the cavern: black water under a roof of rock, islands, a mushroom thicket and a field of
 * giant bones. Everything follows from the seed and the place, so chunks can come in any order.
 */
public final class SeaShape {
	public static final int LEVEL = 40;
	public static final int BOTTOM = -64;
	/** Highest rock above the roof. */
	public static final int TOP = 172;
	/** One rising current in each cell of this size, always on an islet of its own. */
	public static final int SPRING_CELL = 384;
	public static final int NEST_CELL = 704;
	public static final int WRECK_CELL = 208;
	public static final int CAMP_CELL = 224;
	public static final int CITY_CELL = 960;
	public static final int COVE_CELL = 768;
	public static final double NEST_RADIUS = 58;
	/** The drowned city stands on a level plain of this radius and height. */
	public static final double CITY_RADIUS = 54;
	public static final int CITY_FLOOR = 4;

	public enum Land { SEA, SHORE, THICKET, GRAVEYARD, REEF, ABYSS }

	public record Place(int x, int z) {
		public double to(double px, double pz) {
			return Noise.hypot(px - x, pz - z);
		}
	}

	public static final class Column {
		/** Top solid block. */
		public int floor;
		/** Lowest block of the roof. */
		public int ceil;
		public Land land = Land.SEA;
		/** Blocks to the current on this islet, or to the middle of the nest. */
		public double spring;
		public double nest;
		/** Blocks to the middle of the drowned city, and to the middle of a hidden cove. */
		public double city;
		public double cove;

		public boolean wet() {
			return floor < LEVEL;
		}
	}

	/** Room between a lair and a current, so that neither eats into the other. */
	private static final double APART = 165;

	public final long seed;
	private final java.util.Map<Long, Place> lairs = new java.util.concurrent.ConcurrentHashMap<>();
	private final java.util.Map<Long, Place> cities = new java.util.concurrent.ConcurrentHashMap<>();
	private final java.util.Map<Long, Place> coves = new java.util.concurrent.ConcurrentHashMap<>();

	public SeaShape(long seed) {
		this.seed = seed ^ 0x5EA5EA5EAL;
	}

	private DeepShape deep;

	/** The waters below this sea. */
	public synchronized DeepShape deep() {
		if (deep == null) {
			deep = new DeepShape(seed ^ 0x5EA5EA5EAL);
		}
		return deep;
	}

	private Place inCell(int cell, int cx, int cz, int salt, double spread) {
		return new Place((int) Math.floor((cx + 0.5 + spread * (Noise.rand(seed, cx, salt, cz) - 0.5)) * cell), (int) Math.floor((cz + 0.5 + spread * (Noise.rand(seed, cx, salt + 1, cz) - 0.5)) * cell));
	}

	/** Every rising current of the cells around this place. */
	public java.util.List<Place> springs(double x, double z, int reach) {
		return all(SPRING_CELL, x, z, reach, (cx, cz) -> inCell(SPRING_CELL, cx, cz, 1, 0.5));
	}

	public java.util.List<Place> nests(double x, double z, int reach) {
		return all(NEST_CELL, x, z, reach, this::lair);
	}

	private java.util.List<Place> all(int cell, double x, double z, int reach, Spot spot) {
		java.util.List<Place> out = new java.util.ArrayList<>();
		for (int cx = (int) Math.floor((x - reach) / cell); cx <= Math.floor((x + reach) / cell); cx++) {
			for (int cz = (int) Math.floor((z - reach) / cell); cz <= Math.floor((z + reach) / cell); cz++) {
				out.add(spot.in(cx, cz));
			}
		}
		return out;
	}

	/** The closest rising current. */
	public Place spring(double x, double z) {
		return nearest(SPRING_CELL, x, z, (cx, cz) -> inCell(SPRING_CELL, cx, cz, 1, 0.5));
	}

	/** The closest lair of a mosasaur. It keeps away from the currents. */
	public Place nest(double x, double z) {
		return nearest(NEST_CELL, x, z, this::lair);
	}

	private Place lair(int cx, int cz) {
		return lairs.computeIfAbsent((long) cx << 32 | cz & 0xFFFFFFFFL, key -> {
			Place best = null;
			double most = -1;
			for (int i = 0; i < 40 && most < APART; i++) {
				Place place = i == 0 ? inCell(NEST_CELL, cx, cz, 5, 0.4) : inCell(NEST_CELL, cx, cz, 300 + 2 * i, 0.7);
				double room = spring(place.x, place.z).to(place.x, place.z);
				if (room > most) {
					most = room;
					best = place;
				}
			}
			return best;
		});
	}

	public java.util.List<Place> cities(double x, double z, int reach) {
		return all(CITY_CELL, x, z, reach, this::town);
	}

	/** Which way the gate in the ring of a cove looks, in radians. */
	public double gate(Place cove) {
		return 6.28 * Noise.rand(seed, cove.x, 520, cove.z);
	}

	public java.util.List<Place> coves(double x, double z, int reach) {
		return all(COVE_CELL, x, z, reach, this::lagoon);
	}

	public Place city(double x, double z) {
		return nearest(CITY_CELL, x, z, this::town);
	}

	public Place cove(double x, double z) {
		return nearest(COVE_CELL, x, z, this::lagoon);
	}

	/** Out at sea, clear of lairs and currents. */
	private Place town(int cx, int cz) {
		return cities.computeIfAbsent((long) cx << 32 | cz & 0xFFFFFFFFL, key -> best(CITY_CELL, cx, cz, 400,
			place -> Math.min(Math.min(spring(place.x, place.z).to(place.x, place.z) - 150, nest(place.x, place.z).to(place.x, place.z) - 170), -shore(place.x, place.z) * 200 - 40)));
	}

	private Place lagoon(int cx, int cz) {
		return coves.computeIfAbsent((long) cx << 32 | cz & 0xFFFFFFFFL, key -> best(COVE_CELL, cx, cz, 500,
			place -> Math.min(Math.min(spring(place.x, place.z).to(place.x, place.z) - 130, nest(place.x, place.z).to(place.x, place.z) - 140),
				Math.min(city(place.x, place.z).to(place.x, place.z) - 150, -shore(place.x, place.z) * 200 - 30))));
	}

	private interface Room {
		double at(Place place);
	}

	/** The first place with room to spare, or the roomiest of those tried. */
	private Place best(int cell, int cx, int cz, int salt, Room room) {
		Place best = null;
		double most = -1e9;
		for (int i = 0; i < 40 && most < 0; i++) {
			Place place = inCell(cell, cx, cz, salt + 2 * i, 0.72);
			double here = room.at(place);
			if (here > most) {
				most = here;
				best = place;
			}
		}
		return best;
	}

	/** The sunken ship of this cell, or null where the ground is too shallow or too steep for one. */
	public Place wreck(int cx, int cz) {
		Place place = inCell(WRECK_CELL, cx, cz, 9, 0.6);
		Column c = column(place.x, place.z);
		return c.floor < LEVEL - 13 && c.nest > NEST_RADIUS + 24 && c.city > CITY_RADIUS + 24 && c.cove > 60 && c.land != Land.ABYSS && Math.abs(column(place.x + 9, place.z).floor - column(place.x - 9, place.z).floor) < 8 ? place : null;
	}

	/** A camp of castaways in this cell, on level dry ground away from the currents. Null if there is none. */
	public Place camp(int cx, int cz) {
		for (int i = 0; i < 7; i++) {
			Place place = new Place((int) ((cx + 0.1 + 0.8 * Noise.rand(seed, cx, 200 + i, cz)) * CAMP_CELL), (int) ((cz + 0.1 + 0.8 * Noise.rand(seed, cx, 210 + i, cz)) * CAMP_CELL));
			Column c = column(place.x, place.z);
			if (c.land != Land.SHORE && c.land != Land.GRAVEYARD || c.floor < LEVEL + 1 || c.spring < 60 || c.cove < 60 || c.ceil - c.floor < 30) {
				continue;
			}
			boolean level = true;
			for (int side = 0; side < 8 && level; side++) {
				Column by = column(place.x + (int) Math.round(Math.cos(side * 0.785) * 7), place.z + (int) Math.round(Math.sin(side * 0.785) * 7));
				level = Math.abs(by.floor - c.floor) < 3 && by.floor >= LEVEL && by.land != Land.THICKET;
			}
			if (level) {
				return place;
			}
		}
		return null;
	}

	private interface Spot {
		Place in(int cx, int cz);
	}

	private Place nearest(int cell, double x, double z, Spot spot) {
		int cx = (int) Math.floor(x / cell);
		int cz = (int) Math.floor(z / cell);
		Place best = null;
		for (int i = -1; i <= 1; i++) {
			for (int j = -1; j <= 1; j++) {
				Place place = spot.in(cx + i, cz + j);
				if (best == null || place.to(x, z) < best.to(x, z)) {
					best = place;
				}
			}
		}
		return best;
	}

	/** Above 0 on land. */
	private double shore(double x, double z) {
		return Noise.at(seed + 1, x / 250, z / 250) + 0.42 * Noise.at(seed + 2, x / 96, z / 96) + 0.12 * Noise.at(seed + 3, x / 31, z / 31) - 0.17;
	}

	/** Whether a trench may run here at all: a few noises instead of a whole column, to look for one over a wide area. */
	boolean trenchy(int x, int z) {
		double crack = Math.abs(Noise.at(seed + 17, x / 230.0, z / 230.0) + 0.05 * Noise.at(seed + 18, x / 26.0, z / 26.0));
		return crack < 0.05 && Noise.at(seed + 19, x / 420.0, z / 420.0) > 0 && shore(x, z) < -0.18;
	}

	public Column column(int x, int z) {
		Column c = new Column();
		c.spring = spring(x, z).to(x, z);
		c.nest = nest(x, z).to(x, z);
		Place town = city(x, z);
		c.city = town.to(x, z);
		Place lagoon = cove(x, z);
		c.cove = lagoon.to(x, z);
		double land = shore(x, z);
		// Every current rises on dry ground, and nothing grows into the lair.
		double wobble = 7 * Noise.at(seed + 4, x / 24.0, z / 24.0);
		double islet = 1 - Noise.smooth(26, 58, c.spring + wobble);
		land += (Math.max(land, 0.34) - land) * islet;
		double lair = Noise.smooth(66, 96, c.spring) * (1 - Noise.smooth(NEST_RADIUS - 12, NEST_RADIUS + 22, c.nest + wobble));
		land = land * (1 - lair) - 0.6 * lair;
		// Open water around the city and the cove.
		double town1 = 1 - Noise.smooth(CITY_RADIUS + 14, CITY_RADIUS + 46, c.city + wobble);
		double cove = 1 - Noise.smooth(46, 78, c.cove + wobble);
		double open = Math.max(town1, cove) * Noise.smooth(58, 84, c.spring);
		land -= (land - Math.min(land, -0.42)) * open;
		double rough = Noise.at(seed + 5, x / 19.0, z / 19.0);
		double height;
		if (land > 0) {
			double hills = Math.max(0, Noise.at(seed + 6, x / 70.0, z / 70.0));
			height = LEVEL + 0.8 + 11 * Noise.smooth(0, 0.35, land) + 17 * hills * Noise.smooth(0.08, 0.4, land) * (1 - islet) + 1.4 * rough;
		} else {
			double deep = Noise.smooth(0, 0.5, -land);
			height = LEVEL + 0.8 - 4 * Noise.smooth(0, 0.05, -land) - 46 * deep + 5 * rough * deep + 9 * Noise.at(seed + 7, x / 60.0, z / 60.0) * deep;
			height -= 10 * lair;
			// Lone rocks that break the surface.
			double rock = Noise.at(seed + 8, x / 17.0, z / 17.0);
			if (rock > 0.5) {
				height += (rock - 0.5) * 230 * Noise.smooth(0.05, 0.2, -land) * (1 - Noise.smooth(0, 0.3, lair)) * (1 - Noise.smooth(0, 0.3, open));
			}
		}
		// Banks where corals reach for what light there is, and the crack that runs through the bed of the sea.
		double quiet = Noise.smooth(62, 90, c.spring) * Noise.smooth(NEST_RADIUS + 26, NEST_RADIUS + 60, c.nest) * (1 - Noise.smooth(0, 0.6, town1));
		double crack = Math.abs(Noise.at(seed + 17, x / 230.0, z / 230.0) + 0.05 * Noise.at(seed + 18, x / 26.0, z / 26.0));
		double abyss = (1 - Noise.smooth(0.045, 0.105, crack)) * Noise.smooth(0.12, 0.24, -land) * Noise.smooth(-0.12, 0.06, Noise.at(seed + 19, x / 420.0, z / 420.0)) * quiet * (1 - cove);
		double reef = Noise.smooth(0.16, 0.3, Noise.at(seed + 20, x / 170.0, z / 170.0) + 0.05 * Noise.at(seed + 21, x / 22.0, z / 22.0)) * Noise.smooth(0.0, 0.05, -land) * quiet * (1 - abyss);
		if (reef > 0 && land < 0) {
			double knolls = Noise.at(seed + 22, x / 13.0, z / 13.0);
			double bank = LEVEL - 11 + 5 * Noise.at(seed + 23, x / 34.0, z / 34.0) + (knolls > 0.25 ? (knolls - 0.25) * 16 : 2 * knolls);
			height += (Math.max(height, Math.min(bank, LEVEL - 2.5)) - height) * reef;
		}
		if (abyss > 0) {
			height -= abyss * Math.max(0, height + 46);
		}
		if (cove > 0) {
			// A ring of rock with one gate, a still lagoon inside and a knoll in the middle of it.
			double a = Math.atan2(z - lagoon.z, x - lagoon.x);
			double gate = Math.abs(Math.IEEEremainder(a - gate(lagoon), Math.PI * 2)) * c.cove;
			double r = c.cove + 0.4 * wobble;
			double ring = 1 - Math.min(1, Math.abs(r - 31) / 9);
			double inside = LEVEL - 12 + 4 * Noise.smooth(12, 22, r);
			double form = r < 31 ? inside : height;
			form += (LEVEL + 9 + 4 * rough + 5 * Noise.at(seed + 24, x / 11.0, z / 11.0) - form) * Noise.smooth(0.05, 0.75, ring) * Noise.smooth(7, 11, gate);
			if (gate < 11 && r < 60) {
				form = Math.min(form, form + (LEVEL - 13 - form) * (1 - Noise.smooth(7, 11, gate)));
			}
			if (r < 9) {
				form = Math.max(form, LEVEL + 1.6 - Math.max(0, r - 4.5) * 2.6);
			}
			height += (form - height) * (1 - Noise.smooth(46, 62, c.cove));
		}
		if (town1 > 0) {
			height += (CITY_FLOOR + (c.city > CITY_RADIUS - 6 ? 1.5 * rough : 0) - height) * (1 - Noise.smooth(CITY_RADIUS - 2, CITY_RADIUS + 26, c.city));
		}
		double region = Noise.at(seed + 9, x / 330.0, z / 330.0);
		double kind = region + 0.08 * Noise.at(seed + 10, x / 20.0, z / 20.0);
		if (land > 0) {
			c.land = c.spring < 46 || height < LEVEL + 3 ? Land.SHORE : kind > 0 ? Land.THICKET : Land.GRAVEYARD;
			if (height > LEVEL + 3) {
				// The graveyard is an open plain, so that the bones stand against the sky of stone. The hills around run out into it.
				double flat = Noise.smooth(-0.06, 0.16, -region) * Noise.smooth(40, 72, c.spring);
				height = LEVEL + 3 + (height - LEVEL - 3) * (1 - 0.65 * flat);
			}
		}
		if (land <= 0 && height < LEVEL - 1) {
			c.land = abyss > 0.5 ? Land.ABYSS : reef > 0.5 || c.cove < 24 ? Land.REEF : Land.SEA;
		} else if (land <= 0) {
			c.land = Land.SHORE;
		}
		if (c.spring < 30) {
			// A round basin around the current, in a shallow bowl.
			height = Math.min(height, LEVEL + 3 - 6 * (1 - Noise.smooth(3, 6.5, c.spring)) + 0.6 * Math.max(0, c.spring - 8));
		}
		c.floor = (int) Math.floor(Math.clamp(height, BOTTOM + 12, 90.0));
		double vault = 132 + 15 * Noise.at(seed + 11, x / 120.0, z / 120.0) + 5 * Noise.at(seed + 12, x / 28.0, z / 28.0);
		double teeth = Noise.at(seed + 13, x / 9.0, z / 9.0);
		if (teeth > 0.36) {
			vault -= (teeth - 0.36) * 95 * Noise.smooth(-0.2, 0.3, Noise.at(seed + 14, x / 80.0, z / 80.0));
		}
		c.ceil = (int) Math.floor(vault);
		// Here and there pillars hold up the roof.
		double pillar = Noise.at(seed + 15, x / 44.0, z / 44.0);
		if (pillar > 0.56) {
			double t = (pillar - 0.56) * 30 * Noise.smooth(60, 84, c.spring) * (1 - Noise.smooth(0, 0.3, lair)) * (1 - Noise.smooth(0, 0.3, Math.max(open, abyss)));
			c.ceil = (int) Math.max(c.floor + 1, c.ceil - t * t * 45);
			c.floor = (int) Math.min(c.ceil - 1, c.floor + Math.max(0, t * t * 30 - 6));
		}
		return c;
	}
}
