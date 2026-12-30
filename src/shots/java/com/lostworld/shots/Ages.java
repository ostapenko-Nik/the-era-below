package com.lostworld.shots;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.lostworld.Eras;
import com.lostworld.entity.Dinosaur;
import com.lostworld.item.ArmorSets;
import com.lostworld.world.Cavern;
import com.lostworld.world.CavernLocator;
import com.lostworld.world.EraGate;
import com.lostworld.world.EraGenerator;
import com.lostworld.world.EraShape;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Plays for the land below the eras: camera tours of its halls, the way in and out, its beasts. */
final class Ages {
	static final Set<String> PLAYS = Set.of("eraice", "eracoal", "eraroad", "eramouth", "erabeasts", "eraclimb", "eramap");

	private record Step(String name, Vec3 eye, Vec3 to) {
	}

	private static final List<Step> STEPS = new ArrayList<>();
	private static Vec3 field;
	private static EraGate.Mouth mouth;
	private static int phase;
	private static int since;

	private Ages() {
	}

	private static void say(String text, Object... args) {
		System.out.println("SHOT PLAY " + String.format(java.util.Locale.ROOT, text, args));
	}

	private static double ground(EraShape shape, double x, double z) {
		EraShape.Column c = shape.column((int) Math.floor(x), (int) Math.floor(z));
		return Math.max(c.floor, c.d < 1 ? c.hall.level() : -99) + 1;
	}

	private static void step(EraShape shape, String name, double x, double up, double z, double tx, double tup, double tz) {
		STEPS.add(new Step(name, new Vec3(x, ground(shape, x, z) + up, z), new Vec3(tx, ground(shape, tx, tz) + tup, tz)));
	}

	static void set(ServerLevel level, ServerPlayer player, Cavern cavern, String scene, Vec3 middle) {
		field = middle;
		phase = since = 0;
		STEPS.clear();
		player.setGameMode(GameType.CREATIVE);
		player.getAbilities().flying = true;
		player.onUpdateAbilities();
		int i = Math.floorDiv(cavern.centerX, CavernLocator.CELL);
		int j = Math.floorDiv(cavern.centerZ, CavernLocator.CELL);
		ServerLevel eras = level.getServer().getLevel(Eras.LEVEL);
		EraShape shape = ((EraGenerator) eras.getChunkSource().getGenerator()).shape();
		EraShape.Hall hall = shape.hall(i, j);
		if (scene.equals("eracoal") == hall.ice && !scene.equals("eramouth")) {
			hall = shape.hall(i + 1, j);
		}
		double mx = hall.middle.x();
		double mz = hall.middle.z();
		double ax = Math.cos(hall.turn);
		double az = Math.sin(hall.turn);
		double r = hall.radius;
		if (scene.equals("eraice") || scene.equals("eracoal")) {
			step(shape, "wide", mx - ax * r * 0.7, 26, mz - az * r * 0.7, mx + ax * 40, 6, mz + az * 40);
			step(shape, "back", mx + ax * r * 0.4, 24, mz + az * r * 0.4, mx - ax * r * 0.5, 4, mz - az * r * 0.5);
			step(shape, "gate", hall.gate.x() + 3, 3, hall.gate.z() + 14, hall.gate.x(), 3, hall.gate.z());
			step(shape, "huts", hall.huts.x() + 15, 9, hall.huts.z() + 19, hall.huts.x(), 1, hall.huts.z());
			step(shape, "lake", hall.lake.x() + (mx - hall.lake.x()) * 0.7, 8, hall.lake.z() + (mz - hall.lake.z()) * 0.7, hall.lake.x(), 0, hall.lake.z());
			step(shape, "walk", mx + 12, 2, mz + 9, mx - 30, 6, mz - 20);
			double s = hall.ice ? 46 : 22;
			double wx = hall.ice ? -ax : (mx - hall.den.x()) / hall.den.to(mx, mz);
			double wz = hall.ice ? -az : (mz - hall.den.z()) / hall.den.to(mx, mz);
			STEPS.add(new Step("den", new Vec3(hall.den.x() + wx * s, hall.base + 6, hall.den.z() + wz * s), new Vec3(hall.den.x(), hall.base + 5, hall.den.z())));
			STEPS.add(new Step("inden", new Vec3(hall.den.x() + wx * 5, hall.base + 4.5, hall.den.z() + wz * 5), new Vec3(hall.den.x() - wx * 6, hall.base + 2.5, hall.den.z() - wz * 6)));
			EraShape.Place cross = shape.cross(hall.i, hall.j, true);
			for (double x = mx; x < cross.x(); x += 1) {
				EraShape.Column c = shape.column((int) x, (int) mz);
				if (c.d > 0.8) {
					for (int z = (int) mz - 90; z < mz + 90; z++) {
						EraShape.Column w = shape.column((int) x, z);
						if (w.east && w.way < 0.6) {
							step(shape, "tunnelmouth", x - 16, 4, z + 5, x + 20, 3, z);
							z = (int) mz + 90;
						}
					}
					break;
				}
			}
			for (int k = 0; k < 4; k++) {
				say("%s %d,%d gate %.0f,%.0f den %.0f,%.0f huts %.0f,%.0f", hall.ice ? "ice" : "coal", hall.i, hall.j, hall.gate.x(), hall.gate.z(), hall.den.x(), hall.den.z(), hall.huts.x(), hall.huts.z());
			}
		} else if (scene.equals("eraroad")) {
			EraShape.Place cross = shape.cross(hall.i, hall.j, true);
			double y = ground(shape, cross.x(), cross.z());
			STEPS.add(new Step("room", new Vec3(cross.x() - 11, y + 5, cross.z() + 3), new Vec3(cross.x() + 4, y + 2, cross.z() - 1)));
			for (int k = -1; k <= 1; k += 2) {
				double x = cross.x() + k * 44;
				double x2 = cross.x() + k * 64;
				STEPS.add(new Step("arch" + (k < 0 ? "west" : "east"), new Vec3(x, along(shape, x, cross.z())[1] + 3, along(shape, x, cross.z())[0]), new Vec3(x2, along(shape, x2, cross.z())[1] + 2.5, along(shape, x2, cross.z())[0])));
			}
		} else if (scene.equals("eramouth")) {
			mouth = EraGate.of(cavern);
			say("mouth %s of cavern %d,%d cell %d,%d", mouth, cavern.centerX, cavern.centerZ, i, j);
			if (mouth != null) {
				var in = mouth.in();
				Depths.look(player, level, new Vec3(mouth.x() - in.getStepX() * 17 + 4, mouth.y() + 7, mouth.z() - in.getStepZ() * 17 + 4), new Vec3(mouth.x(), mouth.y() + 3, mouth.z()));
			}
		} else if (scene.equals("eramap")) {
			Depths.look(player, eras, new Vec3(hall.gate.x(), hall.base + 4, hall.gate.z() + 5), new Vec3(hall.gate.x(), hall.base + 3.6, hall.gate.z() + 9));
			player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Eras.ERA_MAP));
		} else {
			Depths.look(player, level, middle.add(0, 3, 8), middle);
		}
		if (!STEPS.isEmpty()) {
			Depths.look(player, eras, STEPS.getFirst().eye, STEPS.getFirst().to);
		}
	}

	private static double[] along(EraShape shape, double x, double near) {
		double best = 1e9;
		double[] out = {near, 0};
		for (int z = (int) near - 60; z < near + 60; z++) {
			EraShape.Column c = shape.column((int) x, z);
			if (c.east && c.way < best) {
				best = c.way;
				out = new double[] {z + 0.5, c.floor + 1};
			}
		}
		return out;
	}

	static boolean tick(Minecraft client, MinecraftServer server, String scene, String name, int t) {
		ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
		if (!scene.equals("eraclimb") && !scene.equals("eramouth")) {
			client.player.getAbilities().flying = true;
			client.player.setDeltaMovement(Vec3.ZERO);
		}
		ServerLevel eras = server.getLevel(Eras.LEVEL);
		if (!STEPS.isEmpty()) {
			int first = 260;
			int each = 110;
			int k = t < first ? 0 : 1 + (t - first) / each;
			int in = t < first ? t : (t - first) % each;
			int last = k == 0 ? first - 3 : each - 3;
			if (k >= STEPS.size()) {
				return true;
			}
			if (in == 1) {
				Step step = STEPS.get(k);
				server.execute(() -> Depths.look(player, eras, step.eye, step.to));
			} else if (in == last) {
				Depths.photo(client, name + "_" + STEPS.get(k).name);
				server.execute(() -> say("%s: fps %d, beasts %s", STEPS.get(k).name, client.getFps(), beasts(eras, player)));
			}
			return false;
		}
		return switch (scene) {
			case "eramouth" -> enter(client, server, player, name, t);
			case "eraclimb" -> climb(client, server, player, name, t);
			case "eramap" -> {
				if (t == 150) {
					client.options.hideGui = false;
				} else if (t == 200) {
					Depths.photo(client, name);
					client.options.hideGui = true;
				}
				yield t > 204;
			}
			default -> lineup(client, server, player, name, t);
		};
	}

	private static String beasts(ServerLevel level, ServerPlayer player) {
		java.util.Map<String, Integer> out = new java.util.TreeMap<>();
		for (Dinosaur one : level.getEntitiesOfClass(Dinosaur.class, player.getBoundingBox().inflate(150))) {
			out.merge(EntityType.getKey(one.getType()).getPath() + (one.alpha() ? "*" : ""), 1, Integer::sum);
		}
		return out.toString();
	}

	private static boolean enter(Minecraft client, MinecraftServer server, ServerPlayer player, String name, int t) {
		if (mouth == null) {
			return true;
		}
		var in = mouth.in();
		if (t < 300) {
			client.player.getAbilities().flying = true;
			client.player.setDeltaMovement(Vec3.ZERO);
		}
		if (t == 160) {
			Depths.photo(client, name + "_front");
			server.execute(() -> Depths.look(player, server.overworld(), new Vec3(mouth.x() + 0.5 + in.getStepX() * 11, mouth.y() + 3, mouth.z() + 0.5 + in.getStepZ() * 11), new Vec3(mouth.x() + 0.5 + in.getStepX() * 19, mouth.y() + 2.5, mouth.z() + 0.5 + in.getStepZ() * 19)));
		} else if (t == 220) {
			Depths.photo(client, name + "_gate");
			server.execute(() -> Depths.look(player, server.overworld(), new Vec3(mouth.x() + 0.5 + in.getStepX() * 19, mouth.y() + 2.8, mouth.z() + 0.5 + in.getStepZ() * 19), new Vec3(mouth.x() + 0.5 + in.getStepX() * 24, mouth.y() + 2.5, mouth.z() + 0.5 + in.getStepZ() * 24)));
		} else if (t == 420) {
			Depths.photo(client, name + "_through");
			say("now in %s at %s", player.level().dimension().location(), player.blockPosition());
			server.execute(() -> {
				BlockPos at = player.blockPosition();
				BlockPos gate = BlockPos.betweenClosedStream(at.offset(-6, -3, -6), at.offset(6, 4, 6)).filter(pos -> player.level().getBlockState(pos).is(Eras.GATE)).map(BlockPos::immutable).findFirst().orElse(null);
				say("gate back at %s", gate);
				if (gate != null) {
					player.setPortalCooldown(0);
					player.teleportTo(gate.getX() + 0.5, gate.getY(), gate.getZ() + 0.5);
				}
			});
		} else if (t == 640) {
			Depths.photo(client, name + "_home");
			say("back in %s at %s", player.level().dimension().location(), player.blockPosition());
		}
		return t > 644;
	}

	private static boolean lineup(Minecraft client, MinecraftServer server, ServerPlayer player, String name, int t) {
		ServerLevel level = server.overworld();
		List<EntityType<? extends Dinosaur>> all = List.of(Eras.SMILODON, Eras.CAVE_LION, Eras.WOOLLY_RHINO, Eras.GIANT_SLOTH, Eras.ARTHROPLEURA, Eras.MEGANEURA);
		if (t == 20) {
			server.execute(() -> {
				level.getEntitiesOfClass(Dinosaur.class, new AABB(BlockPos.containing(field)).inflate(70)).forEach(net.minecraft.world.entity.Entity::discard);
				for (int i = 0; i < all.size(); i++) {
					Dinosaur one = java.util.Objects.requireNonNull(all.get(i).create(level));
					one.moveTo(field.x - 12 + i * 5, field.y + (i == 5 ? 2 : 0), field.z - (i % 2) * 6, 40, 0);
					one.setNoAi(i < 4);
					one.setPersistenceRequired();
					level.addFreshEntity(one);
				}
				Depths.look(player, level, field.add(0, 6, 17), field.add(0, 1, -4));
			});
		} else if (t == 64) {
			server.execute(() -> {
				for (Dinosaur one : level.getEntitiesOfClass(Dinosaur.class, new AABB(BlockPos.containing(field)).inflate(40), one -> one.getType() != Eras.MEGANEURA)) {
					var rider = java.util.Objects.requireNonNull(EntityType.HUSK.create(level));
					rider.moveTo(one.position());
					rider.setNoAi(true);
					level.addFreshEntity(rider);
					say("%s carries: %s", one.getType().toShortString(), rider.startRiding(one, true));
				}
				Depths.look(player, level, field.add(-1, 4, 12), field.add(-1, 2, -4));
			});
		} else if (t == 60 || t == 90 || t == 140 || t == 240) {
			Depths.photo(client, name + "_" + t);
		} else if (t == 250) {
			server.execute(() -> {
				for (Dinosaur one : level.getEntitiesOfClass(Dinosaur.class, new AABB(BlockPos.containing(field)).inflate(70), one -> one.getType() == Eras.ARTHROPLEURA || one.getType() == Eras.MEGANEURA)) {
					if (one.getType() == Eras.ARTHROPLEURA) {
						one.getNavigation().moveTo(field.x + 14, field.y, field.z + 6, 1);
						Depths.look(player, level, one.position().add(5, 3.4, 7), one.position().add(1, 0.6, 0));
					}
				}
			});
		} else if (t == 262 || t == 275 || t == 290) {
			Depths.photo(client, name + "_crawl" + t);
		} else if (t == 300) {
			server.execute(() -> level.getEntitiesOfClass(Dinosaur.class, new AABB(BlockPos.containing(field)).inflate(70), one -> one.getType() == Eras.MEGANEURA).stream().findFirst()
				.ifPresent(one -> Depths.look(player, level, one.position().add(3, 1.5, 3.5), one.position().add(0, 0.4, 0))));
		} else if (t == 306) {
			Depths.photo(client, name + "_fly");
		}
		return t > 310;
	}

	private static boolean climb(Minecraft client, MinecraftServer server, ServerPlayer player, String name, int t) {
		ServerLevel level = server.overworld();
		if (t > 38 && t % 6 == 0) {
			say("t%d y %.2f z %.2f ground %s wall %s climb %s up %s screen %s", t, client.player.getY() - field.y, client.player.getZ() - field.z, client.player.onGround(), client.player.horizontalCollision, client.player.onClimbable(), client.player.input.up, client.screen);
		}
		if (t == 20) {
			server.execute(() -> {
				level.getEntitiesOfClass(Dinosaur.class, new AABB(BlockPos.containing(field)).inflate(70)).forEach(net.minecraft.world.entity.Entity::discard);
				for (int x = -3; x <= 3; x++) {
					for (int y = 0; y < 12; y++) {
						level.setBlockAndUpdate(BlockPos.containing(field.add(x, y, -4)), Blocks.STONE.defaultBlockState());
					}
				}
				EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
				for (int i = 0; i < 4; i++) {
					player.setItemSlot(slots[i], new ItemStack(ArmorSets.CHITIN.items[i]));
				}
				player.setGameMode(GameType.SURVIVAL);
				Depths.look(player, level, field.add(0, 1.62, -1.5), field.add(0, 1.62, -8));
			});
		} else if (t == 40) {
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			client.options.keyUp.setDown(true);
			client.options.keyJump.setDown(true);
		} else if (t == 48) {
			client.options.keyJump.setDown(false);
		} else if (t == 75) {
			Depths.photo(client, name + "_wall");
			say("height on the wall %.1f", player.getY() - field.y);
			client.options.keyUp.setDown(false);
			client.options.keyShift.setDown(true);
		} else if (t == 100) {
			say("holding at %.1f, fall %.1f", player.getY() - field.y, player.fallDistance);
			client.options.keyShift.setDown(false);
			client.options.keyUp.setDown(true);
		} else if (t == 170) {
			say("in the end at %.1f, health %.0f", player.getY() - field.y, player.getHealth());
			client.options.keyUp.setDown(false);
			player.getInventory().clearContent();
			player.setGameMode(GameType.CREATIVE);
		}
		return t > 172;
	}
}
