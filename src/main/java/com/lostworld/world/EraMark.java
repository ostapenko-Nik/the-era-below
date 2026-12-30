package com.lostworld.world;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.lostworld.LostWorld;
import com.lostworld.world.EraShape.Hall;
import com.lostworld.world.EraShape.Place;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.saveddata.maps.MapDecorationType;

/** What the map of the eras shows. */
public enum EraMark {
	ERA_GATE, ERA_DEN, ERA_HOLLOW, ERA_HUTS, ERA_CAMP, ERA_CROSS;

	public final String id = name().toLowerCase(java.util.Locale.ROOT);
	public final Holder<MapDecorationType> icon = Registry.registerForHolder(BuiltInRegistries.MAP_DECORATION_TYPE, LostWorld.id(id),
		new MapDecorationType(LostWorld.id(id), true, MapDecorationType.NO_MAP_COLOR, false, false));

	/** Those within a square around a place, closest first. */
	public List<Place> around(EraShape shape, int x, int z, int reach) {
		List<Place> out = new ArrayList<>();
		for (int i = Math.floorDiv(x - reach, EraShape.CELL) - 1; i <= Math.floorDiv(x + reach, EraShape.CELL); i++) {
			for (int j = Math.floorDiv(z - reach, EraShape.CELL) - 1; j <= Math.floorDiv(z + reach, EraShape.CELL); j++) {
				Hall hall = shape.hall(i, j);
				switch (this) {
					case ERA_GATE -> out.add(hall.gate);
					case ERA_DEN, ERA_HOLLOW -> {
						if (hall.ice == (this == ERA_DEN)) {
							out.add(hall.den);
						}
					}
					case ERA_HUTS, ERA_CAMP -> {
						if (hall.ice == (this == ERA_HUTS)) {
							out.add(hall.huts);
						}
					}
					case ERA_CROSS -> {
						out.add(shape.cross(i, j, true));
						out.add(shape.cross(i, j, false));
					}
				}
			}
		}
		out.removeIf(place -> Math.abs(place.x() - x) > reach || Math.abs(place.z() - z) > reach);
		out.sort(Comparator.comparingDouble(place -> place.to(x, z)));
		return out;
	}

	/** Forces registration while the game still accepts new entries. */
	public static void register() {
	}
}
