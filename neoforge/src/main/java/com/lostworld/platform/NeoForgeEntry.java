package com.lostworld.platform;

import com.lostworld.LostWorld;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.RegisterEvent;

@Mod(LostWorld.ID)
public final class NeoForgeEntry {
	private boolean registered;

	public NeoForgeEntry(IEventBus bus, Dist dist) {
		Platform.attach(bus);
		bus.addListener((RegisterEvent event) -> {
			// The registries of the game are open from the first of these events to the last.
			if (!registered) {
				registered = true;
				LostWorld.register();
				if (dist.isClient()) {
					com.lostworld.client.LostWorldClient.register();
				}
			}
		});
		if (dist.isClient()) {
			com.lostworld.client.platform.ClientPlatform.attach(bus);
		}
	}
}
