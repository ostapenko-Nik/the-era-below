package com.lostworld.world;

import com.lostworld.LostWorld;
import com.lostworld.world.Cavern.Point;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.saveddata.maps.MapDecorationType;

/** Places worth a journey: shown on the map of the lost world and known to the locate command. */
public enum Landmark {
	ENTRANCE, LAKES, SINKHOLE, LEANING_STONES, NEST, LAVA_LAKE, ARENA, CHASM, BONE_MAZE, ROOTMAW, SHIP, STATION, SHRINE, TUNNEL, STORM_NEST, SKY_BELL;

	public final String id = name().toLowerCase(java.util.Locale.ROOT);
	public final Holder<MapDecorationType> icon = Registry.registerForHolder(BuiltInRegistries.MAP_DECORATION_TYPE, LostWorld.id(id),
		new MapDecorationType(LostWorld.id(id), true, MapDecorationType.NO_MAP_COLOR, false, false));

	/** Its place in the given cavern, or null if this cavern has none. */
	public Point in(Cavern cavern) {
		return switch (this) {
			case ENTRANCE -> cavern.shaft;
			case LAKES -> cavern.toWorld(cavern.plan.lakes);
			case SINKHOLE -> SeaGate.of(cavern);
			case LEANING_STONES -> cavern.toWorld(cavern.plan.plates);
			case NEST -> cavern.toWorld(cavern.plan.nest);
			case LAVA_LAKE -> cavern.toWorld(cavern.plan.lava);
			case ARENA -> cavern.toWorld(cavern.plan.arena);
			case CHASM -> cavern.inChasm(cavern.plan.start + 0.21);
			case BONE_MAZE -> cavern.inChasm((cavern.plan.mazeFrom + cavern.plan.mazeTo) / 2);
			case ROOTMAW -> cavern.inChasm(cavern.plan.rootmaw);
			case SHIP -> site(cavern, Cavern.SiteKind.SHIP);
			case STATION -> site(cavern, Cavern.SiteKind.STATION);
			case SHRINE -> site(cavern, Cavern.SiteKind.SHRINE);
			case STORM_NEST -> SkyShape.point(SkyShape.of(cavern).first(SkyShape.Kind.CROWN));
			case SKY_BELL -> SkyShape.point(SkyShape.of(cavern).first(SkyShape.Kind.BELL));
			case TUNNEL -> {
				EraGate.Mouth mouth = EraGate.of(cavern);
				yield mouth == null ? null : new Point(mouth.x(), mouth.z());
			}
		};
	}

	private static Point site(Cavern cavern, Cavern.SiteKind kind) {
		for (Cavern.Site site : cavern.sites()) {
			if (site.kind() == kind) {
				return new Point(site.x(), site.z());
			}
		}
		return null;
	}

	/** Forces registration while the game still accepts new entries. */
	public static void register() {
	}
}
