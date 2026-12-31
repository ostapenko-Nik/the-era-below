package com.lostworld.client.platform;

import com.lostworld.client.LostWorldClient;

import net.fabricmc.api.ClientModInitializer;

public final class FabricClientEntry implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		LostWorldClient.register();
	}
}
