package com.lostworld.shots.platform;

import java.util.function.Consumer;

import com.lostworld.platform.Platform;
import com.lostworld.shots.ShotBot;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

/** What the robot needs of the loader, here Forge. */
@Mod("lostworld_shots")
public final class Stage {
	public Stage(FMLJavaModLoadingContext context) {
		Platform.listen(context.getModEventBus(), FMLClientSetupEvent.class, event -> event.enqueueWork(() -> new ShotBot().begin()));
	}

	public static void beforeServerTick(Consumer<MinecraftServer> then) {
		Platform.listen(MinecraftForge.EVENT_BUS, TickEvent.ServerTickEvent.Pre.class, event -> then.accept(event.getServer()));
	}

	public static ServerPlayer standIn(ServerLevel level) {
		return new ServerPlayer(level.getServer(), level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "[Stand-in]"), net.minecraft.server.level.ClientInformation.createDefault());
	}
}
