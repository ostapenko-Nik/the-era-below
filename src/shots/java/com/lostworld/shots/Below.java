package com.lostworld.shots;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.lostworld.Deep;
import com.lostworld.LostWorld;
import com.lostworld.entity.Bathyscaphe;
import com.lostworld.entity.Dinosaur;
import com.lostworld.entity.Leech;
import com.lostworld.entity.Leviathan;
import com.lostworld.entity.LeviathanShape;
import com.lostworld.entity.SeaBeast;
import com.lostworld.entity.TideChariot;
import com.lostworld.world.DeepGate;
import com.lostworld.world.DeepGenerator;
import com.lostworld.world.DeepShape;
import com.lostworld.world.SeaShape.Place;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Plays for the waters below the Abyss. */
final class Below {
	static final Set<String> PLAYS = Set.of("deeptour", "deepgate", "deepbeasts", "chariot", "levlook", "levwalk", "levfree", "levhurt", "deepkit");

	private record Step(String name, Vec3 eye, Vec3 to) {
	}

	private static final List<Step> STEPS = new ArrayList<>();
	private static DeepShape shape;
	private static Vec3 spot;
	private static Leviathan beast;
	private static TideChariot craft;
	private static BlockPos ring;
	private static Vec3 from = Vec3.ZERO;
	private static SeaBeast whale;
	private static double fastest;
	private static int held;

	private Below() {
	}

	private static void say(String text, Object... args) {
		System.out.println("SHOT PLAY " + String.format(java.util.Locale.ROOT, text, args));
	}

	private static Vec3 at(double x, double y, double z) {
		return new Vec3(x + 0.5, y, z + 0.5);
	}

	static void set(ServerLevel any, ServerPlayer player, String scene) {
		ServerLevel level = any.getServer().getLevel(Deep.LEVEL);
		shape = ((DeepGenerator) level.getChunkSource().getGenerator()).shape();
		STEPS.clear();
		beast = null;
		craft = null;
		fastest = held = 0;
		player.setGameMode(GameType.CREATIVE);
		player.setInvulnerable(false);
		player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 99999, 0, true, false, false));
		Place rift = shape.rift(0, 0);
		Place vault = shape.vault(0.0, 0.0);
		Place field = shape.field(0.0, 0.0);
		Place grave = shape.grave(0.0, 0.0);
		say("rift %s vault %s field %s grave %s", rift, vault, field, grave);
		switch (scene) {
			case "deeptour" -> {
				if (rift != null) {
					Place down = DeepShape.ring(rift);
					STEPS.add(new Step("ring", at(down.x() + 4, 92, down.z() + 9), at(down.x(), 92, down.z())));
					DeepShape.Hollow home = DeepShape.landing(rift);
					STEPS.add(new Step("landing", at(home.x() + home.radius() * 0.8, 112, home.z() + 6), at(home.x(), 100, home.z())));
				}
				for (int kind = 1; kind <= 3; kind++) {
					DeepShape.Hollow found = null;
					for (int cx = -6; cx <= 6 && found == null; cx++) {
						for (int cz = -6; cz <= 6 && found == null; cz++) {
							DeepShape.Hollow one = shape.hollowIn(cx, cz);
							found = one != null && one.kind() == kind ? one : null;
						}
					}
					if (found != null) {
						STEPS.add(new Step("dome" + kind, at(found.x() + found.radius() * 0.8, 113, found.z() + 8), at(found.x(), 102, found.z())));
						STEPS.add(new Step("shore" + kind, at(found.x() + found.shore() * 0.7, 105, found.z() - 6), at(found.x(), 103, found.z())));
					}
				}
				DeepShape.Column c = shape.column(field.x(), field.z());
				STEPS.add(new Step("vents_far", at(field.x() + 44, c.floor + 26, field.z() + 20), at(field.x(), c.floor + 16, field.z())));
				STEPS.add(new Step("vents_near", at(field.x() + 17, c.floor + 9, field.z() + 12), at(field.x(), c.floor + 12, field.z())));
				c = shape.column(grave.x(), grave.z());
				STEPS.add(new Step("graves_far", at(grave.x() + 46, c.floor + 24, grave.z() + 26), at(grave.x(), c.floor + 8, grave.z())));
				STEPS.add(new Step("graves_near", at(grave.x() + 14, c.floor + 14, grave.z() + 18), at(grave.x(), c.floor + 8, grave.z())));
				STEPS.add(new Step("graves_side", at(grave.x() - 50, c.floor + 14, grave.z() + 40), at(grave.x() - 74, c.floor + 4, grave.z() + 58)));
				Place isle = shape.isle(vault, 0);
				STEPS.add(new Step("isle", at(isle.x() + 16, 113, isle.z() + 12), at(isle.x(), 101, isle.z())));
				int x = vault.x() + 170;
				STEPS.add(new Step("plain", at(x, shape.column(x, vault.z()).floor + 14, vault.z()), at(x + 30, shape.column(x + 30, vault.z()).floor + 6, vault.z() + 20)));
			}
			case "deepgate" -> {
				ServerLevel sea = any.getServer().getLevel(LostWorld.SEA_LEVEL);
				ring = DeepGate.near(sea, 0, 0);
				say("upper ring at %s", ring);
				Depths.look(player, sea, ring.getCenter().add(4, 3, 13), ring.getCenter());
			}
			case "levlook", "levwalk", "levfree", "levhurt" -> {
				spot = at(vault.x(), DeepShape.LEVEL, vault.z());
				Depths.look(player, level, spot.add(0, 26, 0), spot.add(30, 0, 0));
			}
			default -> {
				int x = vault.x() + 175;
				spot = at(x, 66, vault.z());
				Depths.look(player, level, spot, spot.add(10, 0, 0));
			}
		}
		if (!STEPS.isEmpty()) {
			Depths.look(player, level, STEPS.getFirst().eye, STEPS.getFirst().to);
		}
	}

	static boolean tick(Minecraft client, MinecraftServer server, String scene, String name, int t) {
		ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
		ServerLevel level = server.getLevel(Deep.LEVEL);
		if (scene.equals("deeptour") || scene.equals("deepbeasts") || scene.equals("levlook") || scene.equals("deepgate") && t < 300 || t < 200) {
			client.player.getAbilities().flying = true;
			client.player.setDeltaMovement(Vec3.ZERO);
		}
		return switch (scene) {
			case "deeptour" -> tour(client, server, player, level, name, t);
			case "deepgate" -> gate(client, server, player, name, t);
			case "deepbeasts" -> beasts(client, server, player, level, name, t);
			case "chariot" -> drive(client, server, player, level, name, t);
			case "levlook" -> look(client, server, player, level, name, t);
			case "deepkit" -> kit(client, server, player, level, name, t);
			case "levhurt" -> hurt(client, server, player, level, name, t);
			case "levwalk" -> walk(client, server, player, level, name, t);
			default -> free(client, server, player, level, name, t);
		};
	}

	private static boolean tour(Minecraft client, MinecraftServer server, ServerPlayer player, ServerLevel level, String name, int t) {
		int each = 190;
		int k = t / each;
		if (k >= STEPS.size()) {
			return true;
		}
		if (t % each == 1) {
			server.execute(() -> Depths.look(player, level, STEPS.get(k).eye, STEPS.get(k).to));
		} else if (t % each == each - 3) {
			Depths.photo(client, name + "_" + STEPS.get(k).name);
			say("%s fps %d biome %s", STEPS.get(k).name, client.getFps(), client.level.getBiome(client.player.blockPosition()).unwrapKey().get().location());
		}
		return false;
	}

	private static boolean gate(Minecraft client, MinecraftServer server, ServerPlayer player, String name, int t) {
		if (t == 260) {
			Depths.photo(client, name + "_upper");
		} else if (t == 300) {
			server.execute(() -> player.teleportTo(ring.getX() + 0.5, ring.getY() - 1, ring.getZ() + 0.5));
		} else if (t == 420 || t == 700) {
			say("now in %s at %s", player.level().dimension().location(), player.position());
			Depths.photo(client, name + "_" + t);
		} else if (t == 560) {
			// Back up the same way.
			server.execute(() -> {
				Place down = DeepShape.ring(shape.rift(player.getX(), player.getZ()));
				player.teleportTo(down.x() + 0.5, DeepShape.LEVEL - 9, down.z() + 0.5);
			});
		}
		if (t == 720) {
			server.execute(() -> {
				ServerLevel sea = player.serverLevel();
				craft = new TideChariot(Deep.CHARIOT, sea);
				craft.moveTo(ring.getX() + 0.5, ring.getY() - 1, ring.getZ() + 9.5, 180, 0);
				sea.addFreshEntity(craft);
				SeaBeast one = spawn(sea, Deep.BASILOSAURUS, craft.position().add(0, 0, 4), 180);
				var tag = one.saveWithoutId(new net.minecraft.nbt.CompoundTag());
				tag.putUUID("Owner", player.getUUID());
				tag.putInt("BondAge", 999999);
				one.load(tag);
				player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.LEAD));
				craft.interact(player, InteractionHand.MAIN_HAND);
				player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
				player.startRiding(craft);
				say("team before the ring %d", craft.team().size());
			});
		} else if (t == 725) {
			client.player.setYRot(180);
			client.player.setXRot(0);
		} else if (t == 790) {
			Bathyscaphe.helm = () -> 4;
		} else if (t > 740 && t % 30 == 0) {
			say("t%d %s in %s at %s, riding %s, team %s", t, player.getGameProfile().getName(), player.level().dimension().location(), player.position(), player.getVehicle(), player.getVehicle() instanceof TideChariot own ? own.team().size() : -1);
		}
		if (t == 900) {
			Depths.photo(client, name + "_drive");
		}
		if (t == 920) {
			Bathyscaphe.helm = () -> 0;
			server.execute(() -> {
				if (!(player.getVehicle() instanceof TideChariot own)) {
					return;
				}
				ServerLevel deep = player.serverLevel();
				Vec3 at = own.position();
				player.stopRiding();
				own.discard();
				var lower = DeepShape.ring(((DeepGenerator) deep.getChunkSource().getGenerator()).shape().rift(at.x, at.z));
				Bathyscaphe ball = new Bathyscaphe(com.lostworld.Expedition.BATHYSCAPHE, deep);
				ball.moveTo(lower.x() + 0.5, DeepShape.LEVEL - 6.5, lower.z() + 6.5, 180, 0);
				deep.addFreshEntity(ball);
				player.startRiding(ball);
			});
		} else if (t == 930) {
			client.player.setYRot(180);
			client.player.setXRot(0);
		} else if (t == 990) {
			Bathyscaphe.helm = () -> 4;
		} else if (t == 1100) {
			Bathyscaphe.helm = () -> 0;
			Depths.photo(client, name + "_ball");
		}
		return t > 1115;
	}

	private static <T extends Dinosaur> T spawn(ServerLevel level, EntityType<T> type, Vec3 at, float yaw) {
		T one = type.create(level);
		one.moveTo(at.x, at.y, at.z, yaw, 0);
		one.setPersistenceRequired();
		level.addFreshEntity(one);
		return one;
	}

	private static boolean beasts(Minecraft client, MinecraftServer server, ServerPlayer player, ServerLevel level, String name, int t) {
		List<EntityType<? extends Dinosaur>> kinds = List.of(Deep.HELICOPRION, Deep.BASILOSAURUS, Deep.ANOMALOCARIS);
		int k = (t - 150) / 90;
		if (t < 150) {
			return false;
		}
		if (k >= kinds.size()) {
			if (t == 150 + 90 * kinds.size()) {
				server.execute(() -> {
					player.setGameMode(GameType.SURVIVAL);
					player.removeAllEffects();
					player.setHealth(20);
					spawn(level, Deep.HELICOPRION, player.position().add(12, 0, 0), 90);
				});
			}
			if (player.hurtTime == 9) {
				say("hunt: t%d bitten, health %.1f", t, player.getHealth());
				if (player.getHealth() < 9) {
					player.setHealth(20);
				}
			}
			if (t % 40 == 0) {
				say("hunt: health %.1f food %d %s, target %s", player.getHealth(), player.getFoodData().getFoodLevel(), player.gameMode.getGameModeForPlayer(), level.getEntitiesOfClass(Dinosaur.class, player.getBoundingBox().inflate(50), d -> d.getType() == Deep.HELICOPRION).stream().map(d -> String.format(java.util.Locale.ROOT, "%s %.1f away at %.2f", d.getTarget() == player, d.distanceTo(player), d.getDeltaMovement().length())).toList());
			}
			if (t == 150 + 90 * kinds.size() + 130) {
				Depths.photo(client, name + "_hunt");
			}
			return t > 150 + 90 * kinds.size() + 420;
		}
		if ((t - 150) % 90 == 0) {
			server.execute(() -> {
				level.getEntitiesOfClass(Dinosaur.class, new AABB(spot, spot).inflate(90)).forEach(net.minecraft.world.entity.Entity::discard);
				EntityType<? extends Dinosaur> type = kinds.get(k);
				double far = type == Deep.BASILOSAURUS ? 13 : type == Deep.HELICOPRION ? 8 : 3;
				Dinosaur one = spawn(level, type, spot.add(far, -1, 0), 25);
				one.setNoAi(true);
				Depths.look(player, level, spot.add(0, 1, 0), spot.add(far, 0, 0));
			});
		} else if ((t - 150) % 90 == 80) {
			Depths.photo(client, name + "_" + k);
		}
		return false;
	}

	private static boolean drive(Minecraft client, MinecraftServer server, ServerPlayer player, ServerLevel level, String name, int t) {
		if (t == 200) {
			server.execute(() -> {
				craft = new TideChariot(Deep.CHARIOT, level);
				craft.moveTo(spot.x, spot.y, spot.z, -90, 0);
				level.addFreshEntity(craft);
				for (EntityType<SeaBeast> type : List.of(Deep.BASILOSAURUS, LostWorld.PLESIOSAUR)) {
					SeaBeast one = spawn(level, type, spot.add(9, 0, type == LostWorld.PLESIOSAUR ? 6 : -6), -90);
					var tag = one.saveWithoutId(new net.minecraft.nbt.CompoundTag());
					tag.putUUID("Owner", player.getUUID());
					tag.putInt("BondAge", 999999);
					one.load(tag);
				}
			});
		} else if (t == 215) {
			server.execute(() -> {
				player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.LEAD, 2));
				craft.interact(player, InteractionHand.MAIN_HAND);
				craft.interact(player, InteractionHand.MAIN_HAND);
				say("team %s", craft.team().stream().map(one -> one.getType().toShortString()).toList());
				player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
				Depths.look(player, level, spot.add(6, 7, -17), spot.add(8, 0, 0));
			});
		} else if (t == 216) {
			client.player.getAbilities().flying = true;
		} else if (t == 243) {
			server.execute(() -> Depths.look(player, level, craft.position().add(-3.6, 3, -4), craft.position().add(0.4, 1.1, 0)));
		} else if (t == 258) {
			Depths.photo(client, name + "_near");
			server.execute(() -> Depths.look(player, level, craft.position().add(5.4, 2.4, 3.6), craft.position().add(0, 1.1, 0)));
		} else if (t == 270) {
			Depths.photo(client, name + "_team");
			server.execute(() -> player.startRiding(craft));
		} else if (t == 285) {
			client.player.setYRot(-90);
			client.player.setXRot(0);
			Bathyscaphe.helm = () -> 4;
		} else if (t == 330) {
			Depths.photo(client, name + "_inside");
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		} else if (t == 360) {
			Depths.photo(client, name + "_behind");
			client.options.setCameraType(CameraType.FIRST_PERSON);
		} else if (t == 400) {
			server.execute(() -> spawn(level, Deep.HELICOPRION, craft.position().add(Vec3.directionFromRotation(craft.getXRot(), craft.getYRot()).scale(30)), 90));
		} else if (t == 480) {
			server.execute(() -> {
				player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHEARS));
				craft.interact(player, InteractionHand.MAIN_HAND);
				say("after shears team %d, riding %s", craft.team().size(), player.getVehicle() == craft);
			});
			return true;
		}
		if (t > 285 && client.player.getVehicle() instanceof TideChariot own) {
			fastest = Math.max(fastest, own.position().subtract(own.xo, own.yo, own.zo).length());
			if (t % 40 == 0) {
				say("t%d at %s speed %.2f best %.2f pressure %.2f hull %d", t, own.position(), own.pace, fastest, player.getHealth(), own.damage());
			}
		}
		return false;
	}

	private static boolean find(ServerLevel level) {
		beast = level.getEntitiesOfClass(Leviathan.class, new AABB(spot, spot).inflate(90, 90, 90)).stream().findFirst().orElse(null);
		if (beast != null) {
			// As if nobody had been here before.
			var tag = beast.saveWithoutId(new net.minecraft.nbt.CompoundTag());
			for (int i = 0; i < Leviathan.SPOTS.length; i++) {
				tag.putFloat("Leech" + i, i == Leviathan.SPOTS.length - 1 ? 150 : 60);
			}
			tag.putBoolean("Free", false);
			beast.load(tag);
		}
		return beast != null;
	}

	private static boolean look(Minecraft client, MinecraftServer server, ServerPlayer player, ServerLevel level, String name, int t) {
		if (t < 360) {
			return false;
		}
		if (t == 360) {
			say("found %s, leeches %d", find(level) ? beast.position() : "nobody", level.getEntitiesOfClass(Leech.class, new AABB(spot, spot).inflate(120)).size());
			return beast == null;
		}
		double[][] views = {{38, 16, 46, 0, 2, 4}, {-20, 1, 62, 0, 0, 36}, {-26, -6, 40, 0, -3, 24}, {24, -14, -30, 0, -2, 0}, {-16, 15, -52, 0, 4, -10}, {6, 13, 6, -3, 8, 20}, {34, 0, 30, 9, 0, 31}, {3, -5, 78, 0, -1, 40}, {22, 2, 38, 9, 0, 24}, {-14, -2, 66, 0, -3, 40}};
		int k = (t - 361) / 50;
		if (k >= views.length) {
			return true;
		}
		int in = (t - 361) % 50;
		if (in == 0 || in == 20 || in == 38) {
			double[] v = views[k];
			server.execute(() -> {
				if (k == views.length - 1 && beast.mode() != Leviathan.Mode.INHALE) {
					beast.mode(Leviathan.Mode.INHALE);
				}
				if (k == views.length - 4 && beast.mode() == Leviathan.Mode.ASLEEP) {
					beast.mode(Leviathan.Mode.CIRCLE);
				}
				Depths.look(player, level, beast.out(v[0], v[1], v[2]), beast.out(v[3], v[4], v[5]));
			});
		} else if (in == 46) {
			Depths.photo(client, name + "_" + k);
			say("view %d fps %d", k, client.getFps());
		}
		return false;
	}

	/** Stands, walks, is shaken, holds on and goes under with it, all in survival. */
	/** Its spout under standing feet, then its mouth in the water. */
	private static boolean hurt(Minecraft client, MinecraftServer server, ServerPlayer player, ServerLevel level, String name, int t) {
		if (t < 360) {
			return false;
		}
		if (t == 360) {
			if (!find(level)) {
				return true;
			}
			server.execute(() -> {
				player.removeAllEffects();
				player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 99999, 0, true, false, false));
				player.setGameMode(GameType.SURVIVAL);
				player.setHealth(20);
				Vec3 to = beast.out(0, LeviathanShape.deck(0, 6) + 1.2, 6);
				player.teleportTo(level, to.x, to.y, to.z, beast.getYRot(), 10);
				beast.mode(Leviathan.Mode.CIRCLE);
			});
			client.player.getAbilities().flying = false;
			return false;
		}
		if (t == 420) {
			server.execute(() -> beast.mode(Leviathan.Mode.SPOUT));
		} else if (t == 462) {
			Depths.photo(client, name + "_spout");
		} else if (t == 520) {
			server.execute(() -> {
				Vec3 to = beast.out(4, -2, 72);
				Depths.look(player, level, to, beast.out(0, -1, 44));
				player.setGameMode(GameType.SURVIVAL);
				player.setHealth(20);
				beast.mode(Leviathan.Mode.INHALE);
			});
		} else if (t == 575) {
			Depths.photo(client, name + "_mouth");
		}
		if (t > 415 && t % 15 == 0) {
			say("t%d %s health %.1f aboard %s from the mouth %.1f", t, beast.mode(), player.getHealth(), beast.carries(player), player.getEyePosition().distanceTo(beast.out(0, -1.5, 44)));
		}
		return t > 660;
	}

	/** The new things in the hand, one after another. */
	private static boolean kit(Minecraft client, MinecraftServer server, ServerPlayer player, ServerLevel level, String name, int t) {
		if (t < 200) {
			return false;
		}
		if (t == 200) {
			server.execute(() -> {
				player.removeAllEffects();
				player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 99999, 4, true, false, false));
				player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 99999, 0, true, false, false));
				player.setGameMode(GameType.SURVIVAL);
				player.setHealth(20);
				player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Deep.ECHO_SOUNDER));
			});
			client.player.getAbilities().flying = false;
		} else if (t == 215 || t == 260 || t == 340) {
			client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
		} else if (t == 222) {
			Depths.photo(client, name + "_echo");
		} else if (t == 240) {
			server.execute(() -> player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Deep.CURRENT_SPEAR)));
		} else if (t == 255) {
			from = player.position();
		} else if (t == 266) {
			Depths.photo(client, name + "_spear");
		} else if (t == 285) {
			say("spear pulled %.1f blocks, wear %d, health %.1f", player.position().distanceTo(from), player.getMainHandItem().getDamageValue(), player.getHealth());
		} else if (t == 300) {
			server.execute(() -> {
				Dinosaur shark = spawn(level, Deep.HELICOPRION, player.position().add(14, 0, 0), 90);
				shark.setTarget(player);
				player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Deep.SONG_SHELL));
			});
		} else if (t == 338 || t == 350 || t == 400 || t == 460) {
			say("t%d hunters %d, effects %s", t, level.getEntitiesOfClass(Dinosaur.class, player.getBoundingBox().inflate(40), d -> d.getTarget() == player).size(), player.getActiveEffects().stream().map(e -> e.getEffect().getRegisteredName()).toList());
		} else if (t == 480) {
			server.execute(() -> {
				level.getEntitiesOfClass(Dinosaur.class, player.getBoundingBox().inflate(60)).forEach(net.minecraft.world.entity.Entity::discard);
				whale = spawn(level, Deep.BASILOSAURUS, player.position().add(3, -1, 0), 0);
				player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COD, 16));
			});
		} else if (t > 490 && t <= 550 && t % 20 == 10) {
			server.execute(() -> say("fed %s, owner %s", whale.interact(player, InteractionHand.MAIN_HAND), whale.ownerId() != null));
		} else if (t == 560) {
			server.execute(() -> {
				var tag = whale.saveWithoutId(new net.minecraft.nbt.CompoundTag());
				say("trust %d", tag.getInt("Trust"));
				tag.putInt("Trust", 100);
				whale.load(tag);
				player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(LostWorld.BEAST_SADDLE));
				say("saddle %s", whale.interact(player, InteractionHand.MAIN_HAND));
				player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
				say("mount %s, riding %s", whale.interact(player, InteractionHand.MAIN_HAND), player.getVehicle());
			});
		} else if (t == 580) {
			from = player.position();
			client.options.keyUp.setDown(true);
			client.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
		} else if (t == 640) {
			Depths.photo(client, name + "_ride");
			say("rode %.1f blocks in 60 ticks", player.position().distanceTo(from));
			client.options.keyUp.setDown(false);
			client.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
		} else if (t == 660) {
			java.util.Map<String, Integer> census = new java.util.TreeMap<>();
			for (var one : level.getAllEntities()) {
				census.merge(EntityType.getKey(one.getType()).getPath(), 1, Integer::sum);
			}
			say("around: %s", census);
		}
		return t > 670;
	}

	private static boolean walk(Minecraft client, MinecraftServer server, ServerPlayer player, ServerLevel level, String name, int t) {
		if (t < 360) {
			return false;
		}
		if (t == 360) {
			if (!find(level)) {
				return true;
			}
			server.execute(() -> {
				player.setGameMode(GameType.SURVIVAL);
				player.setHealth(20);
				Vec3 to = beast.out(0, LeviathanShape.deck(0, 6) + 1.2, 6);
				player.teleportTo(level, to.x, to.y, to.z, beast.getYRot(), 10);
				beast.mode(Leviathan.Mode.CIRCLE);
			});
			client.player.getAbilities().flying = false;
			return false;
		}
		if (t == 420 || t == 560 || t == 660 || t == 800) {
			Depths.photo(client, name + "_" + t);
		}
		if (t == 430) {
			client.options.keyUp.setDown(true);
		} else if (t == 500) {
			client.options.keyUp.setDown(false);
		} else if (t == 520) {
			client.options.keyShift.setDown(true);
			server.execute(() -> beast.mode(Leviathan.Mode.SHAKE));
		} else if (t == 640) {
			server.execute(() -> beast.mode(Leviathan.Mode.DIVE));
		} else if (t == 940) {
			client.options.keyShift.setDown(false);
			server.execute(() -> beast.mode(Leviathan.Mode.SHAKE));
		}
		if (t % 20 == 0) {
			Vec3 s = Leviathan.in(beast.position(), beast.getYRot(), player.position());
			say("t%d %s at %.1f %.1f %.1f over %.2f ground %s aboard %s health %.1f beast y %.1f", t, beast.mode(), s.x, s.y, s.z, s.y - LeviathanShape.deck(s.x, s.z), client.player.onGround(), beast.carries(player), player.getHealth(), beast.getY());
		}
		return t > 1060;
	}

	private static boolean free(Minecraft client, MinecraftServer server, ServerPlayer player, ServerLevel level, String name, int t) {
		if (t < 360) {
			return false;
		}
		if (t == 360) {
			if (!find(level)) {
				return true;
			}
			server.execute(() -> {
				player.setGameMode(GameType.SURVIVAL);
				player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 99999, 4, true, false, false));
				player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_SWORD));
			});
			client.player.getAbilities().flying = false;
			return false;
		}
		int k = -1;
		for (int i = 0; i < Leviathan.SPOTS.length && k < 0; i++) {
			k = beast.leech(i) ? i : -1;
		}
		if (k < 0) {
			if (held++ == 0) {
				say("free after %d ticks: %s", t - 360, beast.mode());
			}
			if (held == 60) {
				Depths.photo(client, name + "_free");
				say("inventory %s", player.getInventory().items.stream().filter(s -> !s.isEmpty()).toList());
			}
			return held > 80;
		}
		int spotNow = k;
		if (t % 40 == 1) {
			server.execute(() -> {
				double[] s = Leviathan.SPOTS[spotNow];
				Vec3 to = beast.out(s[0], LeviathanShape.deck(s[0], s[1] - 2.8) + 0.3, s[1] - 2.8);
				Depths.look(player, level, to.add(0, 1.62, 0), beast.spot(spotNow).add(0, 1.2, 0));
			});
		} else if (t % 13 == 5) {
			boolean hit = client.hitResult instanceof net.minecraft.world.phys.EntityHitResult e && e.getEntity() instanceof Leech;
			if (hit) {
				client.gameMode.attack(client.player, ((net.minecraft.world.phys.EntityHitResult) client.hitResult).getEntity());
				client.player.resetAttackStrengthTicker();
			}
			if (t % 39 == 5) {
				say("t%d leech %d hit %s left %.0f mode %s health %.1f aboard %s", t, spotNow, hit, beast.left(spotNow), beast.mode(), player.getHealth(), beast.carries(player));
			}
		}
		if (t == 480 || t == 900) {
			Depths.photo(client, name + "_" + t);
		}
		return t > 4200;
	}
}
