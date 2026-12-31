package com.lostworld.world;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.lostworld.LostWorld;
import com.lostworld.world.SeaShape.Land;
import com.lostworld.world.SeaShape.Place;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.saveddata.maps.MapDecorationType;

/** What the chart of the hushed sea shows. The sea goes on for ever, so there are many of each. */
public enum SeaMark {
	SEA_SPRING(12), SEA_CAMP(8), SEA_WRECK(10), SEA_LAIR(4), SEA_GRAVEYARD(1), SEA_THICKET(1), SEA_REEF(3), SEA_ABYSS(2),
	/** These two are not on ordinary charts: one is found through the pages of the castaways, the other by following a song. */
	SEA_CITY(1), SEA_COVE(1),
	/** The ring in a trench that leads further down. */
	SEA_RIFT(1);

	public final String id = name().toLowerCase(java.util.Locale.ROOT);
	public final Holder<MapDecorationType> icon = Registry.registerForHolder(BuiltInRegistries.MAP_DECORATION_TYPE, LostWorld.id(id),
		new MapDecorationType(LostWorld.id(id), true, MapDecorationType.NO_MAP_COLOR, false, false));
	private final int most;

	SeaMark(int most) {
		this.most = most;
	}

	public boolean secret() {
		return this == SEA_CITY || this == SEA_COVE;
	}

	/** Those within a square around a place, closest first. */
	public List<Place> around(SeaShape shape, int x, int z, int reach) {
		List<Place> out = new ArrayList<>(switch (this) {
			case SEA_SPRING -> shape.springs(x, z, reach);
			case SEA_LAIR -> shape.nests(x, z, reach);
			case SEA_WRECK -> cells(SeaShape.WRECK_CELL, x, z, reach, shape::wreck);
			case SEA_CAMP -> cells(SeaShape.CAMP_CELL, x, z, reach, shape::camp);
			case SEA_GRAVEYARD -> land(shape, Land.GRAVEYARD, x, z, reach);
			case SEA_THICKET -> land(shape, Land.THICKET, x, z, reach);
			case SEA_REEF -> apart(land(shape, Land.REEF, x, z, reach), x, z);
			case SEA_ABYSS -> apart(land(shape, Land.ABYSS, x, z, reach), x, z);
			case SEA_CITY -> shape.cities(x, z, reach);
			case SEA_COVE -> shape.coves(x, z, reach);
			case SEA_RIFT -> cells(DeepShape.RIFT_CELL, x, z, reach, shape.deep()::rift);
		});
		out.removeIf(place -> Math.abs(place.x() - x) > reach || Math.abs(place.z() - z) > reach);
		out.sort(Comparator.comparingDouble(place -> place.to(x, z)));
		return out.subList(0, Math.min(most, out.size()));
	}

	private interface Cell {
		Place at(int cx, int cz);
	}

	private static List<Place> cells(int size, int x, int z, int reach, Cell cell) {
		List<Place> out = new ArrayList<>();
		for (int cx = Math.floorDiv(x - reach, size); cx <= Math.floorDiv(x + reach, size); cx++) {
			for (int cz = Math.floorDiv(z - reach, size); cz <= Math.floorDiv(z + reach, size); cz++) {
				Place place = cell.at(cx, cz);
				if (place != null) {
					out.add(place);
				}
			}
		}
		return out;
	}

	/** One mark for each reef or trench instead of a heap on the closest one. */
	private static List<Place> apart(List<Place> all, int x, int z) {
		all.sort(Comparator.comparingDouble(place -> place.to(x, z)));
		List<Place> out = new ArrayList<>();
		for (Place place : all) {
			if (out.stream().allMatch(other -> other.to(place.x(), place.z()) > 220)) {
				out.add(place);
			}
		}
		return out;
	}

	/** Places well inside a land, not at its edge. */
	private static List<Place> land(SeaShape shape, Land land, int x, int z, int reach) {
		List<Place> out = new ArrayList<>();
		for (int dx = -reach; dx <= reach; dx += 32) {
			for (int dz = -reach; dz <= reach; dz += 32) {
				if (shape.column(x + dx, z + dz).land == land && (land == Land.ABYSS || shape.column(x + dx + 24, z + dz).land == land && shape.column(x + dx - 24, z + dz).land == land
					&& shape.column(x + dx, z + dz + 24).land == land && shape.column(x + dx, z + dz - 24).land == land)) {
					out.add(new Place(x + dx, z + dz));
				}
			}
		}
		return out;
	}

	/** Forces registration while the game still accepts new entries. */
	public static void register() {
	}
}
