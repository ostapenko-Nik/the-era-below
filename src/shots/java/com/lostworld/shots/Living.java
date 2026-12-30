package com.lostworld.shots;

import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import com.lostworld.LostWorld;
import com.lostworld.entity.Dinosaur;
import com.lostworld.world.Cavern;
import com.lostworld.world.Landmark;
import com.lostworld.world.Season;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Plays for everything the cavern does by itself. */
final class Living {
	static final Set<String> PLAYS = Set.of("migration", "eruption", "ash_winter", "collapse", "flood", "night", "hunger");
	private static Vec3 middle;
	private static Vec3 eye;

	private Living() {
	}

	private static void say(String text, Object... args) {
		System.out.println("SHOT PLAY " + String.format(java.util.Locale.ROOT, text, args));
	}

	private static int count(ServerLevel level, Block what) {
		int n = 0;
		for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(middle.add(-60, -14, -60)), BlockPos.containing(middle.add(60, 14, 60)))) {
			n += level.getBlockState(pos).is(what) ? 1 : 0;
		}
		return n;
	}

	static void set(ServerLevel level, ServerPlayer player, Cavern cavern, String scene, Vec3 field) {
		middle = field;
		eye = field.add(0, 3, -12);
		player.setGameMode(GameType.CREATIVE);
		player.getAbilities().flying = true;
		player.onUpdateAbilities();
		if (scene.equals("flood")) {
			// A flat bank beside a river.
			search:
			for (int r = 30; r < 500; r += 6) {
				for (int k = 0; k < 40; k++) {
					int x = cavern.centerX + (int) (Math.cos(k * Math.PI / 20) * r);
					int z = cavern.centerZ + (int) (Math.sin(k * Math.PI / 20) * r);
					Cavern.Column c = cavern.column(x, z);
					if (!c.open() || c.zone != Cavern.Zone.RIVER || c.fluid != Cavern.Fluid.WATER) {
						continue;
					}
					int low = 0;
					for (int s = 0; s < 16; s++) {
						Cavern.Column by = cavern.column(x + (int) (Math.cos(s * 0.3927) * 12), z + (int) (Math.sin(s * 0.3927) * 12));
						low += by.fluid == Cavern.Fluid.NONE && by.floor <= c.fluidLevel + 1 && by.floor >= c.fluidLevel - 2 ? 1 : 0;
					}
					if (low > 7) {
						middle = new Vec3(x, c.fluidLevel + 1, z);
						break search;
					}
				}
			}
			eye = middle.add(14, 11, 14);
		}
		if (scene.equals("eruption")) {
			Cavern.Point p = Landmark.LAVA_LAKE.in(cavern);
			for (int k = 0; k < 24; k++) {
				for (int r = 60; r < 200; r += 4) {
					int x = (int) (p.x() + Math.cos(k * 0.262) * r);
					int z = (int) (p.z() + Math.sin(k * 0.262) * r);
					Cavern.Column c = cavern.column(x, z);
					if (c.open() && c.zone == Cavern.Zone.ASH && c.fluid == Cavern.Fluid.NONE && c.ceil - c.floor > 40) {
						middle = new Vec3(x, c.floor + 1, z);
						eye = new Vec3(x + Math.cos(k * 0.262) * 14, c.floor + 13, z + Math.sin(k * 0.262) * 14);
						k = 99;
						break;
					}
				}
			}
		}
		Depths.look(player, level, eye, scene.equals("eruption") || scene.equals("flood") ? middle : middle.add(0, 4, 20));
		level.setDayTime(scene.equals("night") ? 18000 : 6000);
	}

	static boolean tick(Minecraft client, MinecraftServer server, String scene, String name, int t) {
		ServerLevel level = server.overworld();
		client.player.getAbilities().flying = true;
		client.player.setDeltaMovement(Vec3.ZERO);
		if (scene.equals("night")) {
			if (t == 20) {
				server.execute(() -> server.tickRateManager().requestGameToSprint(4000));
			}
			if (t % 100 == 0) {
				server.execute(() -> {
					if (level.getDayTime() % 24000 > 21000) {
						level.setDayTime(18000);
					}
					Map<String, Integer> who = new TreeMap<>();
					level.getEntitiesOfClass(Dinosaur.class, new AABB(middle, middle).inflate(120)).forEach(one -> who.merge(one.getType().toShortString() + (one.action() == Dinosaur.Action.SLEEP ? "_asleep" : ""), 1, Integer::sum));
					say("night t%d %s", t, who);
				});
			}
			if (t == 400) {
				server.execute(() -> Depths.tame(level, server.getPlayerList().getPlayers().getFirst(), "troodon", middle.add(0, 0, -6), 180, 0, true, false));
			}
			if (t == 460) {
				Depths.photo(client, name);
			}
			return t > 470;
		}
		if (scene.equals("hunger")) {
			if (t == 20) {
				server.execute(() -> {
					ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
					Cavern cavern = ((com.lostworld.world.CavernHost) level.getChunkSource().getGenerator().getBiomeSource()).lostworld$getLocator().near((int) middle.x, (int) middle.z, 0);
					Season.State state = Season.of(level, cavern);
					say("before prey %.0f hunters %.0f", state.prey, state.hunters);
					for (int i = 0; i < 9; i++) {
						Dinosaur one = LostWorld.TRICERATOPS.create(level);
						one.setPos(middle);
						level.addFreshEntity(one);
						one.hurt(level.damageSources().playerAttack(player), 9999);
					}
					say("after nine kills prey %.0f hunters %.0f hungry %s", state.prey, state.hunters, Season.hungry(level, BlockPos.containing(middle)));
					server.tickRateManager().requestGameToSprint(24000);
				});
			}
			if (t % 60 == 0) {
				server.execute(() -> {
					Cavern cavern = ((com.lostworld.world.CavernHost) level.getChunkSource().getGenerator().getBiomeSource()).lostworld$getLocator().near((int) middle.x, (int) middle.z, 0);
					Season.State state = Season.of(level, cavern);
					say("time %d prey %.0f hunters %.0f event %s left %d", level.getGameTime(), state.prey, state.hunters, state.event, state.left);
				});
			}
			return t > 500 && !server.tickRateManager().isSprinting() || t > 2400;
		}
		if (t == 60) {
			Depths.photo(client, name + "_before");
			server.execute(() -> say("%s forced %s", scene, Season.force(level, middle.x, middle.z, Season.Event.valueOf(scene.toUpperCase(java.util.Locale.ROOT)))));
		}
		int length = switch (scene) {
			case "migration" -> 700;
			case "eruption" -> 900;
			case "collapse" -> 330;
			case "flood" -> 1900;
			default -> 420;
		};
		if (t > 60 && (t - 60) % (scene.equals("collapse") ? 50 : 200) == 0 && t < length) {
			Depths.photo(client, name + "_" + t);
			server.execute(() -> {
				if (scene.equals("migration")) {
					Map<String, String> who = new TreeMap<>();
					level.getEntitiesOfClass(Dinosaur.class, new AABB(middle, middle).inflate(130), one -> one.getTags().contains("lostworld_trek")).forEach(one -> who.put(one.getType().toShortString() + one.getId(), String.format("%.0f %.0f", one.getX() - middle.x, one.getZ() - middle.z)));
					say("trek t%d %d %s", t, who.size(), who);
				} else {
					say("%s t%d event %s cooling %d water %d ice %d frozen %d tick %.1f ms", scene, t, Season.at(level, BlockPos.containing(middle)), count(level, LostWorld.COOLING_LAVA), count(level, LostWorld.HIGH_WATER), count(level, LostWorld.CLEAR_ICE),
						level.getEntitiesOfClass(Dinosaur.class, new AABB(middle, middle).inflate(80), Dinosaur::frozen).size(), server.getAverageTickTimeNanos() / 1e6);
				}
			});
		}
		if (t == length) {
			server.execute(() -> {
				Season.force(level, middle.x, middle.z, Season.Event.NONE);
				server.tickRateManager().requestGameToSprint(scene.equals("flood") || scene.equals("eruption") ? 5000 : 100);
			});
		}
		if (t == length + 260) {
			Depths.photo(client, name + "_after");
			server.execute(() -> say("%s over: cooling %d water %d ore %d mud %d gravel %d trek %d", scene, count(level, LostWorld.COOLING_LAVA), count(level, LostWorld.HIGH_WATER), count(level, LostWorld.DEEPSLATE_AMBERITE_ORE),
				count(level, net.minecraft.world.level.block.Blocks.MUD), count(level, net.minecraft.world.level.block.Blocks.SUSPICIOUS_GRAVEL), level.getEntitiesOfClass(Dinosaur.class, new AABB(middle, middle).inflate(200), one -> one.getTags().contains("lostworld_trek")).size()));
		}
		return t > length + 270;
	}
}
