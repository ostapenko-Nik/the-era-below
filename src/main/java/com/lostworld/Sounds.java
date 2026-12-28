package com.lostworld;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;

/** Voices, noises and music of the mod's own. The files are synthesised by tools/sounds.py. */
public final class Sounds {
	public static final SoundEvent HARKER_CLICK = of("entity.harker.click");
	public static final SoundEvent HARKER_SCREAM = of("entity.harker.scream");
	public static final SoundEvent HARKER_HURT = of("entity.harker.hurt");
	public static final SoundEvent PLESIOSAUR_SONG = of("entity.plesiosaur.song");
	public static final SoundEvent PLESIOSAUR_HURT = of("entity.plesiosaur.hurt");
	public static final SoundEvent MOSASAUR_CALL = of("entity.mosasaur.call");
	public static final SoundEvent MOSASAUR_ROAR = of("entity.mosasaur.roar");
	public static final SoundEvent SQUID_CALL = of("entity.giant_squid.call");
	public static final SoundEvent SQUID_GRAB = of("entity.giant_squid.grab");
	public static final SoundEvent CHOIR = of("entity.plesiosaur.choir");
	public static final SoundEvent SEAL = of("block.seal.open");
	public static final SoundEvent PRESSURE = of("ambient.pressure");
	public static final SoundEvent GIANT_STEP = of("entity.giant.step");
	public static final SoundEvent ALPHA_ROAR = of("entity.alpha.roar");
	public static final SoundEvent LURE = of("item.lure.horn");
	public static final SoundEvent TRAP = of("block.trap.snap");
	public static final SoundEvent STORM = of("entity.ashfang.storm");
	public static final SoundEvent HORN_CRACK = of("entity.ashfang.horn_crack");
	/** Named in the biomes. */
	public static final SoundEvent DISTANT_ROAR = of("ambient.distant_roar");
	public static final SoundEvent CHASM_ECHO = of("ambient.chasm_echo");
	public static final SoundEvent SEA_DRONE = of("ambient.sea_drone");
	public static final SoundEvent SPORE_RUSTLE = of("ambient.spore_rustle");
	public static final SoundEvent BONE_WIND = of("ambient.bone_wind");
	public static final Holder<SoundEvent> MUSIC_BOSS = music("boss");

	static {
		for (String name : new String[] {"jungle", "chasm", "fire", "glacier", "sea", "thicket"}) {
			music(name);
		}
	}

	private Sounds() {
	}

	private static SoundEvent of(String name) {
		return Registry.register(BuiltInRegistries.SOUND_EVENT, LostWorld.id(name), SoundEvent.createVariableRangeEvent(LostWorld.id(name)));
	}

	private static Holder<SoundEvent> music(String name) {
		return Registry.registerForHolder(BuiltInRegistries.SOUND_EVENT, LostWorld.id("music." + name), SoundEvent.createVariableRangeEvent(LostWorld.id("music." + name)));
	}
}
