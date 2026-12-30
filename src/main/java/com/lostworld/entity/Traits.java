package com.lostworld.entity;

import java.util.LinkedHashMap;
import java.util.Map;

import com.lostworld.entity.Dinosaur.Action;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;

/** What sets one species apart from another of the same temper. Looked up by type, because goals are registered before a mob's own fields exist. */
public record Traits(SoundEvent ambient, SoundEvent hurt, SoundEvent death, float pitch, Action strike, Action second, double reach, double sight) {
	private static final Map<EntityType<?>, Traits> ALL = new LinkedHashMap<>();

	public static void put(EntityType<?> type, Traits traits) {
		ALL.put(type, traits);
	}

	/** Every animal of the mod, in the order in which they were made. */
	public static java.util.Set<EntityType<?>> all() {
		return ALL.keySet();
	}

	public static Traits of(EntityType<?> type) {
		return ALL.get(type);
	}
}
