package com.lostworld.shots.platform;

import java.util.function.Consumer;

import com.lostworld.shots.ShotBot;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** What the robot needs of the loader, here Fabric. */
public final class Stage implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		new ShotBot().begin();
	}

	public static void beforeServerTick(Consumer<MinecraftServer> then) {
		ServerTickEvents.START_SERVER_TICK.register(then::accept);
	}

	public static ServerPlayer standIn(ServerLevel level) {
		return FakePlayer.get(level);
	}
}
