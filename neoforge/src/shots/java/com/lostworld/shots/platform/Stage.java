package com.lostworld.shots.platform;

import java.util.function.Consumer;

import com.lostworld.LostWorld;
import com.lostworld.shots.ShotBot;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** What the robot needs of the loader, here NeoForge. */
@Mod(value = LostWorld.ID, dist = Dist.CLIENT)
public final class Stage {
	public Stage(IEventBus bus) {
		bus.addListener((FMLClientSetupEvent event) -> event.enqueueWork(() -> new ShotBot().begin()));
	}

	public static void beforeServerTick(Consumer<MinecraftServer> then) {
		NeoForge.EVENT_BUS.addListener((ServerTickEvent.Pre event) -> then.accept(event.getServer()));
	}

	public static ServerPlayer standIn(ServerLevel level) {
		return FakePlayerFactory.getMinecraft(level);
	}
}
