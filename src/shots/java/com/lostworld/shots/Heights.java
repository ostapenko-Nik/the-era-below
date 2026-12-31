package com.lostworld.shots;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.lostworld.LostWorld;
import com.lostworld.Sky;
import com.lostworld.entity.Dinosaur;
import com.lostworld.entity.Quetzalcoatlus;
import com.lostworld.entity.RingRace;
import com.lostworld.entity.Stormcrest;
import com.lostworld.entity.WindRing;
import com.lostworld.world.Cavern;
import com.lostworld.world.SkyShape;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Plays for the sky under the vault: a tour of the islands, the springs, the race, the flyers, the boss; and a game for two over the net. */
final class Heights {
	static final Set<String> PLAYS = Set.of("skytour", "skyspring", "skyrace", "skybeasts", "skyboss", "nethost");

	private record Step(String name, Vec3 eye, Vec3 to) {
	}

	private static final List<Step> STEPS = new ArrayList<>();
	private static SkyShape shape;
	private static Vec3 field;
	private static Vec3 start;
	private static double highest;
	private static int seen;
	private static Stormcrest boss;
	private static Stormcrest.Mode last;
	private static Quetzalcoatlus bird;

	private Heights() {
	}

	private static void say(String text, Object... args) {
		System.out.println("SHOT PLAY " + String.format(java.util.Locale.ROOT, text, args));
	}

	static void set(ServerLevel level, ServerPlayer player, Cavern cavern, String scene, Vec3 middle) {
		field = middle;
		shape = SkyShape.of(cavern);
		STEPS.clear();
		highest = seen = 0;
		last = null;
		boss = null;
		player.setGameMode(GameType.CREATIVE);
		player.setInvulnerable(false);
		for (SkyShape.Isle isle : shape.isles) {
			say("%s %d at %d %d %d r%d floor %d ceil %d", isle.kind, isle.index, isle.x, isle.y, isle.z, isle.radius, isle.floor, isle.ceil);
		}
		say("%d springs, %d bridges, %d ladders", shape.springs.size(), shape.bridges.size(), shape.ladders.size());
		SkyShape.Isle crown = shape.first(SkyShape.Kind.CROWN);
		SkyShape.Isle bell = shape.first(SkyShape.Kind.BELL);
		switch (scene) {
			case "skytour" -> {
				for (SkyShape.Kind kind : SkyShape.Kind.values()) {
					SkyShape.Isle isle = shape.first(kind);
					if (isle == null) {
						continue;
					}
					double turn = Math.atan2(cavern.centerZ - isle.z, cavern.centerX - isle.x);
					double far = isle.radius + 22;
					String name = kind.name().toLowerCase();
					STEPS.add(new Step(name + "_side", isle.middle().add(Math.cos(turn) * far, 3, Math.sin(turn) * far), isle.middle().add(0, -3, 0)));
					STEPS.add(new Step(name + "_top", isle.middle().add(Math.cos(turn) * isle.radius * 0.8, 9, Math.sin(turn) * isle.radius * 0.8), isle.middle().add(0, 1, 0)));
				}
				STEPS.add(new Step("below", new Vec3(crown.x + 45, crown.floor + 4, crown.z + 20), crown.middle()));
				if (!shape.bridges.isEmpty()) {
					Vec3 a = shape.bridges.getFirst()[0].middle();
					Vec3 b = shape.bridges.getFirst()[1].middle();
					Vec3 side = b.subtract(a).cross(new Vec3(0, 1, 0)).normalize().scale(22);
					STEPS.add(new Step("bridge", a.add(b).scale(0.5).add(side).add(0, 6, 0), a.add(b).scale(0.5)));
				}
				if (!shape.springs.isEmpty()) {
					SkyShape.Spring s = shape.springs.getFirst();
					STEPS.add(new Step("spring", new Vec3(s.x() + 7, s.y() + 4, s.z() + 6), new Vec3(s.x(), s.y() + 2, s.z())));
				}
				SkyShape.Isle ladder = shape.ladders.getFirst();
				STEPS.add(new Step("ladder", new Vec3(ladder.x + ladder.radius + 20, ladder.floor + 9, ladder.z + 14), new Vec3(ladder.x, (ladder.floor + ladder.y) / 2.0, ladder.z)));
			}
			case "skyspring" -> {
				SkyShape.Spring s = shape.springs.getFirst();
				start = new Vec3(s.x() + 0.5, s.y() + 1, s.z() + 0.5);
				player.setGameMode(GameType.SURVIVAL);
				player.getInventory().setItem(0, new ItemStack(LostWorld.BONE_GLIDER));
				Depths.look(player, level, start.add(0, 11, -5), start.add(0, 11, 20));
			}
			case "skyrace" -> Depths.look(player, level, bell.middle().add(6, 7, 6), bell.middle().add(0, 5, 0));
			case "skyboss" -> Depths.look(player, level, crown.middle().add(crown.radius * 0.7, 4, 0), crown.middle());
			case "nethost" -> Depths.look(player, level, middle.add(0, 3, 10), middle);
			default -> Depths.look(player, level, middle.add(0, 5, 19), middle.add(0, 3, 0));
		}
		if (!STEPS.isEmpty()) {
			Depths.look(player, level, STEPS.getFirst().eye, STEPS.getFirst().to);
		}
	}

	static boolean tick(Minecraft client, MinecraftServer server, String scene, String name, int t) {
		ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
		ServerLevel level = server.overworld();
		if (Set.of("skytour", "skybeasts").contains(scene) || scene.equals("nethost") && t < 700) {
			client.player.getAbilities().flying = true;
			client.player.setDeltaMovement(Vec3.ZERO);
		}
		return switch (scene) {
			case "skytour" -> tour(client, server, player, level, name, t);
			case "skyspring" -> spring(client, name, t);
			case "skyrace" -> race(client, server, player, level, name, t);
			case "skyboss" -> fight(client, server, player, level, name, t);
			case "nethost" -> host(client, server, player, level, name, t);
			default -> beasts(client, server, player, level, name, t);
		};
	}

	private static boolean tour(Minecraft client, MinecraftServer server, ServerPlayer player, ServerLevel level, String name, int t) {
		int first = 400;
		int each = 170;
		int k = t < first ? 0 : 1 + (t - first) / each;
		int in = t < first ? t : (t - first) % each;
		if (k >= STEPS.size()) {
			return true;
		}
		if (in == 1) {
			Step step = STEPS.get(k);
			server.execute(() -> {
				// Not from inside a root.
				Vec3 eye = step.eye;
				for (int i = 0; i < 40 && !level.noBlockCollision(null, new AABB(eye, eye.add(step.to.subtract(eye).normalize().scale(7))).inflate(1.2)); i++) {
					eye = step.eye.add(Math.cos(i * 2.4) * i * 0.7, i % 5 - 1, Math.sin(i * 2.4) * i * 0.7);
				}
				Depths.look(player, level, eye, step.to);
			});
		} else if (in == (k == 0 ? first : each) - 3) {
			Depths.photo(client, name + "_" + STEPS.get(k).name);
			server.execute(() -> say("%s: fps %d, about %s", STEPS.get(k).name, client.getFps(), level.getEntitiesOfClass(Dinosaur.class, player.getBoundingBox().inflate(70)).stream().map(one -> one.getType().toShortString()).sorted().toList()));
		}
		return false;
	}

	private static boolean spring(Minecraft client, String name, int t) {
		client.player.getInventory().selected = 0;
		if (t == 1) {
			// As high as a jump goes.
			Minecraft.getInstance().getSingleplayerServer().execute(() -> {
				ServerPlayer player = Minecraft.getInstance().getSingleplayerServer().getPlayerList().getPlayers().getFirst();
				Depths.look(player, player.serverLevel(), start.add(0, 2.8, 0), start.add(0, 2.8, 20));
			});
		}
		if (t == 3) {
			client.options.keyUse.setDown(true);
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		}
		highest = Math.max(highest, client.player.getY() - start.y);
		if (t % 20 == 0) {
			say("spring t%d using %s height %.1f side %.1f vy %.2f", t, client.player.isUsingItem(), client.player.getY() - start.y, client.player.position().subtract(start).horizontalDistance(), client.player.getDeltaMovement().y);
		}
		if (t == 45) {
			Depths.photo(client, name);
		}
		if (t == 200) {
			say("spring lifted to %.1f of %d", highest, shape.first(SkyShape.Kind.CROWN).y - (int) start.y);
		}
		return t > 200;
	}

	private static List<WindRing> rings(ServerLevel level, ServerPlayer player) {
		return level.getEntitiesOfClass(WindRing.class, player.getBoundingBox().inflate(200));
	}

	private static boolean race(Minecraft client, MinecraftServer server, ServerPlayer player, ServerLevel level, String name, int t) {
		SkyShape.Isle bell = shape.first(SkyShape.Kind.BELL);
		if (t == 200) {
			server.execute(() -> {
				BlockPos at = BlockPos.betweenClosedStream(BlockPos.containing(bell.middle()).offset(-9, -6, -9), BlockPos.containing(bell.middle()).offset(9, 14, 9)).filter(pos -> level.getBlockState(pos).is(Sky.RACE_BELL)).map(BlockPos::immutable).findFirst().orElse(null);
				say("bell at %s", at);
				player.setGameMode(GameType.SURVIVAL);
				player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 9999));
				if (at != null) {
					RingRace.ring(player, at);
				}
				say("rings %d", rings(level, player).size());
				rings(level, player).stream().filter(WindRing::next).findFirst().ifPresent(one -> Depths.look(player, level, one.position().add(player.position().subtract(one.position()).normalize().scale(14)), one.position()));
			});
			client.options.hideGui = false;
		} else if (t == 212) {
			Depths.photo(client, name + "_ring");
		} else if (t > 220 && t % 12 == 0) {
			server.execute(() -> {
				WindRing one = rings(level, player).stream().filter(WindRing::next).findFirst().orElse(null);
				if (one != null) {
					player.teleportTo(one.getX(), one.getY() - 1, one.getZ());
					seen++;
				}
			});
		}
		if (t == 300) {
			Depths.photo(client, name + "_way");
		}
		if (t == 430) {
			Depths.photo(client, name + "_end");
			say("went through %d, bag %s", seen, player.getInventory().items.stream().filter(one -> !one.isEmpty()).toList());
			client.options.hideGui = true;
		}
		return t > 432;
	}

	private static Dinosaur beast(ServerLevel level, EntityType<? extends Dinosaur> type, Vec3 at, float yaw, boolean still, int riders) {
		Dinosaur one = java.util.Objects.requireNonNull(type.create(level));
		one.moveTo(at.x, at.y, at.z, yaw, 0);
		one.yBodyRot = one.yHeadRot = yaw;
		one.setNoAi(still);
		one.setPersistenceRequired();
		level.addFreshEntity(one);
		for (int i = 0; i < riders; i++) {
			var rider = java.util.Objects.requireNonNull(EntityType.HUSK.create(level));
			rider.moveTo(one.position());
			rider.setNoAi(true);
			level.addFreshEntity(rider);
			say("%s seat %d: %s", one.getType().toShortString(), i, rider.startRiding(one, true));
		}
		return one;
	}

	private static boolean beasts(Minecraft client, MinecraftServer server, ServerPlayer player, ServerLevel level, String name, int t) {
		if (t == 20) {
			server.execute(() -> {
				level.getEntitiesOfClass(Dinosaur.class, new AABB(BlockPos.containing(field)).inflate(70)).forEach(net.minecraft.world.entity.Entity::discard);
				beast(level, Sky.QUETZALCOATLUS, field.add(-9, 0, 0), 30, false, 2);
				beast(level, Sky.DIMORPHODON, field.add(0, 0, 5), 30, false, 0);
				beast(level, Sky.STORMCREST, field.add(9, 0, 0), -30, false, 0);
				beast(level, Sky.QUETZALCOATLUS, field.add(-10, 12, 0), 60, true, 2);
				beast(level, Sky.DIMORPHODON, field.add(0, 9, 8), 60, true, 0);
				beast(level, Sky.STORMCREST, field.add(12, 12, 0), 40, true, 0);
			});
		} else if (t == 50) {
			Depths.photo(client, name + "_ground");
			server.execute(() -> Depths.look(player, level, field.add(-2, 4, 9), field.add(-9, 2.5, 0)));
		} else if (t == 62) {
			Depths.photo(client, name + "_seat");
			server.execute(() -> Depths.look(player, level, field.add(-6, 15, 5), field.add(-10, 13.4, 0)));
		} else if (t == 74) {
			Depths.photo(client, name + "_flight");
			server.execute(() -> Depths.look(player, level, field.add(2, 14, 11), field.add(12, 14, 0)));
		} else if (t == 86) {
			Depths.photo(client, name + "_storm");
			server.execute(() -> Depths.look(player, level, field.add(2, 10.5, 12), field.add(0, 9.4, 8)));
		} else if (t == 98) {
			Depths.photo(client, name + "_dimo");
		}
		return t > 102;
	}

	private static boolean fight(Minecraft client, MinecraftServer server, ServerPlayer player, ServerLevel level, String name, int t) {
		SkyShape.Isle crown = shape.first(SkyShape.Kind.CROWN);
		if (t == 260) {
			Depths.photo(client, name + "_nest");
			client.options.hideGui = false;
			server.execute(() -> {
				boss = level.getEntitiesOfClass(Stormcrest.class, player.getBoundingBox().inflate(90)).stream().findFirst().orElse(null);
				if (boss == null) {
					boss = (Stormcrest) beast(level, Sky.STORMCREST, crown.middle().add(0, 3, 0), 0, false, 0);
				}
				say("boss %s", boss == null ? "missing" : boss.mode() + " " + boss.position() + " " + boss.getHealth());
				player.setGameMode(GameType.SURVIVAL);
				player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 99999, 3));
				player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 99999, 3));
				player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 99999));
				if (boss != null) {
					boss.hurt(player.damageSources().playerAttack(player), 2);
				}
			});
		}
		if (boss == null || t < 262) {
			return t > 280;
		}
		if (t % 3 == 0) {
			server.execute(() -> {
				if (player.distanceToSqr(crown.middle()) > 42 * 42 || player.getY() < crown.y - 6) {
					Depths.look(player, level, crown.middle().add(6, 6, 0), boss.position());
				} else if (boss.isAlive()) {
					Vec3 way = boss.position().add(0, 2, 0).subtract(player.getEyePosition());
					player.connection.teleport(player.getX(), player.getY(), player.getZ(), (float) Math.toDegrees(Math.atan2(way.z, way.x)) - 90, (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
				}
			});
		}
		if (boss.mode() != last) {
			last = boss.mode();
			seen = t;
			say("t%d %s hp %.0f away %.0f player %.0f", t, last, boss.getHealth(), boss.distanceTo(player), player.getHealth());
		}
		if (t - seen == 24) {
			Depths.photo(client, name + "_" + last.name().toLowerCase());
		}
		if (last == Stormcrest.Mode.CHARGE && t - seen == 30 && t > 900) {
			server.execute(() -> boss.hurt(player.damageSources().playerAttack(player), 8));
		}
		if (t == 2000) {
			server.execute(() -> boss.hurt(player.damageSources().playerAttack(player), 5000));
		}
		if (t == 2070) {
			say("dead %s, drops %s", !boss.isAlive(), level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, player.getBoundingBox().inflate(120)).stream().map(one -> one.getItem().toString()).toList());
			Depths.photo(client, name + "_dead");
			client.options.hideGui = true;
		}
		return t > 2074;
	}

	// ---- a game for two ----------------------------------------------------------------------------------------

	private static ServerPlayer guest(MinecraftServer server) {
		return server.getPlayerList().getPlayers().size() > 1 ? server.getPlayerList().getPlayers().get(1) : null;
	}

	private static int came = -1;
	private static final String[] LANDS = {"hushed_sea", "eras", "below_abyss", "below_abyss"};

	private static boolean host(Minecraft client, MinecraftServer server, ServerPlayer player, ServerLevel level, String name, int t) {
		if (t == 5) {
			server.execute(() -> {
				server.setUsesAuthentication(false);
				say("open to the net: %s", server.publishServer(GameType.CREATIVE, true, 25599));
			});
		}
		ServerPlayer guest = guest(server);
		if (guest == null) {
			return came >= 0 || t > 6000;
		}
		if (came < 0) {
			came = t;
			say("guest %s came at t%d", guest.getName().getString(), t);
		}
		int s = t - came;
		if (s == 100) {
			server.execute(() -> {
				level.getEntitiesOfClass(Dinosaur.class, new AABB(BlockPos.containing(field)).inflate(70)).forEach(net.minecraft.world.entity.Entity::discard);
				Depths.look(guest, level, field.add(9, 4, 12), field.add(0, 3, 0));
				bird = (Quetzalcoatlus) beast(level, Sky.QUETZALCOATLUS, field, 180, false, 0);
				var tag = new net.minecraft.nbt.CompoundTag();
				bird.addAdditionalSaveData(tag);
				tag.putUUID("Owner", player.getUUID());
				bird.readAdditionalSaveData(tag);
				player.startRiding(bird, true);
			});
		} else if (s == 140) {
			server.execute(() -> say("guest gets on: %s, riders %d", bird.interact(guest, net.minecraft.world.InteractionHand.MAIN_HAND), bird.getPassengers().size()));
		} else if (s == 160) {
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			client.options.keyJump.setDown(true);
			client.options.keyUp.setDown(true);
		} else if (s == 200) {
			client.options.keyJump.setDown(false);
		} else if (s == 230) {
			Depths.photo(client, name + "_two");
			say("in the air: height %.1f, riders %d, guest at %.1f", bird.getY() - field.y, bird.getPassengers().size(), guest.distanceTo(player));
		} else if (s == 250) {
			client.options.keyUp.setDown(false);
			client.options.setCameraType(CameraType.FIRST_PERSON);
			server.execute(() -> {
				guest.stopRiding();
				player.stopRiding();
				guest.setGameMode(GameType.CREATIVE);
				player.setGameMode(GameType.SPECTATOR);
				SkyShape.Isle isle = shape.first(SkyShape.Kind.BELL);
				Depths.look(guest, level, isle.middle().add(0, 9, 8), isle.middle());
			});
		} else if (s == 330) {
			server.execute(() -> {
				SkyShape.Isle bell = shape.first(SkyShape.Kind.BELL);
				guest.setGameMode(GameType.SURVIVAL);
				guest.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 9999));
				BlockPos.betweenClosedStream(BlockPos.containing(bell.middle()).offset(-9, -6, -9), BlockPos.containing(bell.middle()).offset(9, 14, 9)).filter(pos -> level.getBlockState(pos).is(Sky.RACE_BELL)).map(BlockPos::immutable).findFirst().ifPresent(at -> RingRace.ring(guest, at));
				say("rings for the guest %d", rings(level, guest).size());
			});
		} else if (s >= 450 && (s - 450) % 260 == 0 && (s - 450) / 260 < LANDS.length) {
			String land = LANDS[(s - 450) / 260];
			server.execute(() -> {
				ServerLevel to = server.getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, LostWorld.id(land)));
				guest.setGameMode(GameType.SPECTATOR);
				if (land.equals("below_abyss")) {
					ride(to, guest);
					return;
				}
				guest.teleportTo(to, guest.getX(), 20, guest.getZ(), 0, 10);
				say("guest sent to %s", to.dimension().location());
			});
		} else if (s > 450 + 260 * (LANDS.length - 1) && s < 450 + 260 * LANDS.length && s % 40 == 0) {
			server.execute(() -> {
				var one = leviathan(guest);
				if (one != null) {
					say("guest on the Leviathan %s, %s, mode %s, health %.1f", one.carries(guest), guest.position(), one.mode(), guest.getHealth());
				}
			});
		} else if (s == 450 + 260 * LANDS.length) {
			server.execute(() -> {
				guest.setGameMode(GameType.CREATIVE);
				Depths.look(guest, level, field.add(0, 3, 10), field);
				for (var item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
					if (net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(LostWorld.ID)) {
						guest.getInventory().add(new ItemStack(item));
					}
				}
				int n = 0;
				for (EntityType<?> type : net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE) {
					if (EntityType.getKey(type).getNamespace().equals(LostWorld.ID) && type.create(level) instanceof net.minecraft.world.entity.Mob mob) {
						mob.moveTo(field.x - 20 + n % 8 * 6, field.y + 1, field.z - 8 - n / 8 * 7, 0, 0);
						mob.setNoAi(true);
						level.addFreshEntity(mob);
						n++;
					}
				}
				say("%d kinds shown to the guest", n);
			});
		} else if (s == 700 + 260 * LANDS.length) {
			say("still two of us: %s", server.getPlayerList().getPlayers().size() == 2);
			return true;
		}
		return false;
	}

	private static com.lostworld.entity.Leviathan leviathan(ServerPlayer guest) {
		return guest.serverLevel().getEntitiesOfClass(com.lostworld.entity.Leviathan.class, guest.getBoundingBox().inflate(150)).stream().findFirst().orElse(null);
	}

	/** First to the vault, then onto the back of what lives there; it dives with the guest. */
	private static void ride(ServerLevel deep, ServerPlayer guest) {
		var one = guest.serverLevel() == deep ? leviathan(guest) : null;
		if (one == null) {
			var vault = ((com.lostworld.world.DeepGenerator) deep.getChunkSource().getGenerator()).shape().vault(0, 0);
			guest.teleportTo(deep, vault.x(), 126, vault.z(), 0, 30);
			say("guest sent to the vault");
			return;
		}
		guest.setGameMode(GameType.SURVIVAL);
		guest.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 9999));
		Vec3 to = one.out(0, com.lostworld.entity.LeviathanShape.deck(0, 8) + 0.5, 8);
		guest.teleportTo(deep, to.x, to.y, to.z, one.getYRot(), 15);
		one.mode(com.lostworld.entity.Leviathan.Mode.DIVE);
	}

	// ---- the guest ---------------------------------------------------------------------------------------------

	private static int joined;

	/** What the second player sees: a picture and a line every five seconds. */
	static void visit(Minecraft client) {
		if (client.level == null || client.player == null) {
			if (joined > 0 || client.screen instanceof net.minecraft.client.gui.screens.DisconnectedScreen) {
				System.out.println("SHOT GUEST out: " + (client.screen == null ? "" : client.screen.getTitle().getString()));
				client.stop();
			}
			return;
		}
		client.options.pauseOnLostFocus = false;
		if (client.screen instanceof net.minecraft.client.gui.screens.PauseScreen) {
			client.setScreen(null);
		}
		if (++joined % 100 == 60) {
			int beasts = 0;
			for (var one : client.level.entitiesForRendering()) {
				beasts += one instanceof Dinosaur ? 1 : 0;
			}
			System.out.printf(java.util.Locale.ROOT, "SHOT GUEST %d in %s at %s, on %s, beasts %d, fps %d%n", joined, client.level.dimension().location(), client.player.blockPosition().toShortString(), client.player.getVehicle() == null ? "foot" : client.player.getVehicle().getType().toShortString(), beasts, client.getFps());
			Depths.photo(client, "guest_" + joined);
		}
	}
}
