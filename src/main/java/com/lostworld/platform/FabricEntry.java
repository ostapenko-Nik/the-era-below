package com.lostworld.platform;

import com.lostworld.LostWorld;

import net.fabricmc.api.ModInitializer;

public final class FabricEntry implements ModInitializer {
	@Override
	public void onInitialize() {
		LostWorld.register();
	}
}
