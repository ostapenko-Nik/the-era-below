package com.lostworld.shots;

import java.util.Comparator;

import com.lostworld.LostWorld;
import com.lostworld.block.MirrorBlock;
import com.lostworld.block.StoneEyeBlock;
import com.lostworld.entity.Dinosaur;
import com.lostworld.entity.SeaSong;
import com.lostworld.world.SeaMark;
import com.lostworld.world.SeaShape;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Shots and trials for the reef, the Abyss, the city and those who live there. */
final class Tides {
	private static final net.minecraft.world.entity.EquipmentSlot[] SLOTS = {net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET};
	private static ServerLevel sea(MinecraftServer server) {
		return server.getLevel(LostWorld.SEA_LEVEL);
	}

	/** The origin of a place: middle of it, at its floor. */
	private static BlockPos origin(ServerLevel sea, String what) {
		SeaShape shape = Depths.shape(sea);
		SeaShape.Place p = switch (what) {
			case "city" -> shape.city(0, 0);
			case "cove" -> shape.cove(0, 0);
			case "reef" -> SeaMark.SEA_REEF.around(shape, 0, 0, 1500).stream().min(Comparator.comparingDouble(one -> one.to(0, 0))).orElseThrow();
			default -> SeaMark.SEA_ABYSS.around(shape, 0, 0, 1500).stream().min(Comparator.comparingDouble(one -> shape.column(one.x(), one.z()).floor)).orElseThrow();
		};
		return new BlockPos(p.x(), what.equals("city") ? 4 : what.equals("cove") ? SeaShape.LEVEL : shape.column(p.x(), p.z()).floor, p.z());
	}

	/** name at place a h c to-a to-h to-c [beast distance yaw]: eye and target counted from the middle of the place. */
	static void at(MinecraftServer server, ServerPlayer player, String[] shot) {
		ServerLevel sea = sea(server);
		BlockPos o = origin(sea, shot[2]);
		double[] n = new double[6];
		for (int i = 0; i < 6; i++) {
			n[i] = Double.parseDouble(shot[3 + i]);
		}
		Vec3 eye = new Vec3(o.getX() + n[0] + 0.5, o.getY() + n[1], o.getZ() + n[2] + 0.5);
		Vec3 to = new Vec3(o.getX() + n[3] + 0.5, o.getY() + n[4], o.getZ() + n[5] + 0.5);
		for (int i = 0; i < 20 && Depths.shape(sea).column((int) Math.floor(eye.x), (int) Math.floor(eye.z)).floor >= eye.y - 1; i++) {
			eye = eye.lerp(new Vec3(o.getX() + 0.5, eye.y, o.getZ() + 0.5), 0.15);
		}
		player.setGameMode(GameType.SPECTATOR);
		Vec3 way = to.subtract(eye).normalize();
		player.teleportTo(sea, eye.x, eye.y - 1.62, eye.z, (float) Math.toDegrees(Math.atan2(way.z, way.x)) - 90, (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
		System.out.println("SHOT AT " + shot[2] + " " + o.toShortString());
		if (shot.length > 9) {
			sea.getEntitiesOfClass(Dinosaur.class, new AABB(eye, eye).inflate(60)).forEach(net.minecraft.world.entity.Entity::discard);
			Dinosaur one = (Dinosaur) BuiltInRegistries.ENTITY_TYPE.get(LostWorld.id(shot[9])).create(sea);
			Vec3 spot = eye.add(way.scale(Double.parseDouble(shot[10])));
			float yaw = (float) Math.toDegrees(Math.atan2(way.z, way.x)) - 90 + Float.parseFloat(shot[11]);
			one.moveTo(spot.x, spot.y - one.getBbHeight() / 2, spot.z, yaw, 0);
			one.setYBodyRot(yaw);
			one.setYHeadRot(yaw);
			one.setNoAi(true);
			sea.addFreshEntity(one);
		}
	}

	/** A trial is running. */
	static volatile boolean busy;

	private interface Step {
		boolean run(int tick);
	}

	/** Runs something on the server ten times a second until it says it is done. */
	private static void every(MinecraftServer server, int most, Step step) {
		busy = true;
		new Thread(() -> {
			try {
				Thread.sleep(6000);
				boolean[] over = {false};
				for (int i = 0; i < most && !over[0]; i++) {
					int tick = i;
					server.submit(() -> over[0] = step.run(tick)).join();
					Thread.sleep(100);
				}
				System.out.println("SHOT TRIAL over");
			} catch (InterruptedException | RuntimeException e) {
				e.printStackTrace();
			} finally {
				busy = false;
			}
		}).start();
	}

	/** Solves both riddles the way a player would and says what the gates did. */
	static void solve(MinecraftServer server, ServerPlayer player) {
		ServerLevel sea = sea(server);
		BlockPos o = origin(sea, "city");
		player.setGameMode(GameType.CREATIVE);
		player.teleportTo(sea, o.getX() + 0.5, o.getY() + 1, o.getZ() + 2.5, 180, 0);
		int[][] right = {{5, -9, 0}, {5, -16, 1}, {-5, -16, 0}, {-5, -12, 1}, {0, -12, 0}};
		every(server, 100, tick -> {
			BlockPos first = o.offset(0, 2, -6);
			BlockPos second = o.offset(1, 2, -20);
			if (tick == 0) {
				StringBuilder eyes = new StringBuilder();
				for (int i = 0; i < 5; i++) {
					boolean lit = sea.getBlockState(o.offset(-6 + 3 * i, 5, 8)).getValue(StoneEyeBlock.LIT);
					eyes.append(lit ? 1 : 0);
					BlockPos at = o.offset(-6 + 3 * i, 2, 0);
					if (lit) {
						((LeverBlock) sea.getBlockState(at).getBlock()).pull(sea.getBlockState(at), sea, at, null);
					}
				}
				System.out.println("SHOT CITY eyes " + eyes + ", gates before " + sea.getBlockState(first).getBlock() + " " + sea.getBlockState(second).getBlock());
			}
			if (tick == 30) {
				System.out.println("SHOT CITY first gate " + sea.getBlockState(first).getBlock() + ", second " + sea.getBlockState(second).getBlock());
				for (int[] one : right) {
					BlockPos at = o.offset(one[0], 2, one[1]);
					sea.setBlock(at, sea.getBlockState(at).setValue(MirrorBlock.TURNED, one[2] == 1), 3);
				}
			}
			if (tick == 60) {
				int wet = 0;
				for (BlockPos pos : BlockPos.betweenClosed(o.offset(-10, 1, -28), o.offset(10, 7, 2))) {
					wet += sea.getFluidState(pos).isEmpty() ? 0 : 1;
				}
				System.out.println("SHOT CITY second gate " + sea.getBlockState(second).getBlock() + ", eye " + sea.getBlockState(o.offset(0, 2, -20)).getBlock() + ", water inside " + wet + ", riddles "
					+ player.getAdvancements().getOrStartProgress(server.getAdvancements().get(LostWorld.id("riddles"))).isDone());
				for (int[] c : new int[][] {{-7, 1, -27}, {7, 1, -24}, {0, 2, -26}}) {
					System.out.println("SHOT CITY chest " + (sea.getBlockEntity(o.offset(c[0], c[1], c[2])) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity box ? box.getLootTable() : "none"));
				}
				return true;
			}
			return false;
		});
	}

	/** Tames every beast it can by hand and rides it: name carry. */
	static void carry(MinecraftServer server, ServerPlayer player) {
		ServerLevel sea = sea(server);
		BlockPos o = origin(sea, "reef");
		player.setGameMode(GameType.SURVIVAL);
		player.teleportTo(sea, o.getX() + 0.5, SeaShape.LEVEL - 3, o.getZ() + 0.5, 0, 0);
		Dinosaur[] who = new Dinosaur[1];
		every(server, 120, tick -> {
			if (tick == 0) {
				who[0] = LostWorld.ARCHELON.create(sea);
				who[0].moveTo(player.getX() + 2, SeaShape.LEVEL - 4, player.getZ());
				sea.addFreshEntity(who[0]);
			}
			if (tick < 60 && tick % 10 == 5) {
				player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.KELP, 8));
				who[0].interact(player, net.minecraft.world.InteractionHand.MAIN_HAND);
			}
			if (tick == 60) {
				System.out.println("SHOT CARRY owner " + who[0].ownerId() + " pos " + who[0].position());
				player.getInventory().clearContent();
				player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(LostWorld.CONCH));
				LostWorld.CONCH.use(sea, player, net.minecraft.world.InteractionHand.MAIN_HAND);
				player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(LostWorld.TORN_PAGE, 6));
				for (int i = 0; i < 6; i++) {
					player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(LostWorld.TORN_PAGE));
					LostWorld.TORN_PAGE.use(sea, player, net.minecraft.world.InteractionHand.MAIN_HAND);
					System.out.println("SHOT CARRY page " + player.getMainHandItem() + " " + player.getMainHandItem().get(LostWorld.PAGE));
				}
				System.out.println("SHOT CARRY chart " + player.getInventory().contains(new net.minecraft.world.item.ItemStack(LostWorld.SEA_CHART)) + " " + player.getInventory().items.stream().filter(one -> !one.isEmpty()).map(one -> one.getHoverName().getString()).toList());
			}
			return tick == 80;
		});
	}

	/** name fight beast [boat|maw|armour]: a survivor in open water and what the beast does. */
	static void fight(MinecraftServer server, ServerPlayer player, String[] shot) {
		ServerLevel sea = sea(server);
		boolean deep = shot[2].equals("giant_squid");
		BlockPos o = origin(sea, "abyss");
		String with = shot.length > 3 ? shot[3] : "";
		player.stopRiding();
		player.setGameMode(with.equals("maw") ? GameType.CREATIVE : GameType.SURVIVAL);
		player.setHealth(20);
		player.removeAllEffects();
		player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.CONDUIT_POWER, 4000));
		player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.HEALTH_BOOST, 4000, 39));
		player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION, 100, 9));
		Vec3 at = new Vec3(o.getX() + 0.5, SeaShape.LEVEL - (with.equals("boat") ? -1 : 12), o.getZ() + 0.5);
		player.teleportTo(sea, at.x, at.y, at.z, 0, 0);
		sea.getEntitiesOfClass(Dinosaur.class, new AABB(at, at).inflate(100)).forEach(net.minecraft.world.entity.Entity::discard);
		Dinosaur[] who = new Dinosaur[2];
		String[] last = {""};
		every(server, with.equals("maw") ? 400 : 260, tick -> {
			if (tick == 0) {
				if (with.equals("armour")) {
					for (int i = 0; i < 4; i++) {
						player.setItemSlot(SLOTS[i], new net.minecraft.world.item.ItemStack(new net.minecraft.world.item.Item[] {net.minecraft.world.item.Items.DIAMOND_HELMET, net.minecraft.world.item.Items.DIAMOND_CHESTPLATE, net.minecraft.world.item.Items.DIAMOND_LEGGINGS, net.minecraft.world.item.Items.DIAMOND_BOOTS}[i]));
					}
				}
				if (with.equals("boat")) {
					var boat = new net.minecraft.world.entity.vehicle.Boat(sea, at.x, SeaShape.LEVEL + 1, at.z);
					sea.addFreshEntity(boat);
					player.startRiding(boat, true);
				}
				who[0] = (Dinosaur) BuiltInRegistries.ENTITY_TYPE.get(LostWorld.id(shot[2])).create(sea);
				who[0].moveTo(at.x + 14, SeaShape.LEVEL - (deep ? 22 : 12), at.z + 6);
				sea.addFreshEntity(who[0]);
				if (with.equals("maw")) {
					who[1] = LostWorld.MOSASAUR.create(sea);
					who[1].moveTo(at.x - 12, SeaShape.LEVEL - 20, at.z);
					sea.addFreshEntity(who[1]);
				}
			}
			LivingEntity target = who[0].getTarget();
			String now = String.format(java.util.Locale.ROOT, "%s hp%.0f y%.0f d%.0f -> %s%s | player hp%.0f y%.0f ride %s armour %d%s", who[0].action(), who[0].getHealth(), who[0].getY(), who[0].distanceTo(player), target == null ? "-" : target.getType().toShortString(),
				who[0] instanceof com.lostworld.entity.GiantSquid squid && squid.held() != null ? " HOLDS" : "", player.getHealth(), player.getY(), player.getVehicle() != null, player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).getDamageValue(),
				who[1] == null ? "" : String.format(java.util.Locale.ROOT, " | maw hp%.0f %s y%.0f -> %s", who[1].getHealth(), who[1].action(), who[1].getY(), who[1].getTarget() == null ? "-" : who[1].getTarget().getType().toShortString()));
			if (tick % 20 == 0 && !now.equals(last[0])) {
				last[0] = now;
				System.out.println("SHOT FIGHT " + tick + " " + now);
			}
			return !who[0].isAlive();
		});
	}

	/** name aim beast: strikes every box of its body from three blocks away, then shoots each of them. */
	static void aim(MinecraftServer server, ServerPlayer player, String[] shot) {
		ServerLevel sea = sea(server);
		BlockPos o = origin(sea, "abyss");
		player.stopRiding();
		player.setGameMode(GameType.CREATIVE);
		player.getAbilities().flying = true;
		player.onUpdateAbilities();
		Vec3 at = new Vec3(o.getX() + 0.5, SeaShape.LEVEL - 14, o.getZ() + 0.5);
		player.teleportTo(sea, at.x, at.y, at.z, 0, 0);
		sea.getEntitiesOfClass(Dinosaur.class, new AABB(at, at).inflate(100)).forEach(net.minecraft.world.entity.Entity::discard);
		Dinosaur[] who = new Dinosaur[1];
		float[] before = {0};
		every(server, 600, tick -> {
			if (tick == 0) {
				who[0] = (Dinosaur) BuiltInRegistries.ENTITY_TYPE.get(LostWorld.id(shot[2])).create(sea);
				who[0].moveTo(at.x, at.y, at.z, 37, 25);
				who[0].setYBodyRot(37);
				who[0].setNoAi(true);
				sea.addFreshEntity(who[0]);
				return false;
			}
			com.lostworld.entity.Hull hull = com.lostworld.entity.Hull.of(who[0]);
			int box = tick / 24;
			if (box >= hull.boxes().size() * 2) {
				return true;
			}
			boolean arrow = box >= hull.boxes().size();
			Vec3 heart = hull.boxes().get(box % hull.boxes().size()).getCenter().scale(hull.scale()).xRot(-hull.pitch()).yRot(-hull.yaw()).add(hull.joint());
			Vec3 side = new Vec3(0, arrow ? 6 : 5, 0);
			Vec3 eye = hull.clip(heart.add(side), heart, 0).add(0, arrow ? 4 : 2.6, 0);
			if (tick % 24 == 2) {
				player.teleportTo(sea, eye.x, eye.y - player.getEyeHeight(), eye.z, 0, 90);
				who[0].setHealth(who[0].getMaxHealth());
				before[0] = who[0].getHealth();
			}
			if (tick % 24 == 10) {
				Vec3 end = player.getEyePosition().add(0, -4.5, 0);
				var seen = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(player, player.getEyePosition(), end, player.getBoundingBox().expandTowards(0, -4.5, 0).inflate(1), one -> one.isPickable(), 20.25);
				if (arrow) {
					var one = new net.minecraft.world.entity.projectile.Arrow(sea, eye.x, eye.y, eye.z, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW), null);
					one.setOwner(player);
					one.shoot(0, -1, 0, 3, 0);
					sea.addFreshEntity(one);
				} else {
					player.connection.handleInteract(net.minecraft.network.protocol.game.ServerboundInteractPacket.createAttackPacket(who[0], false));
				}
				System.out.println("SHOT AIM " + (arrow ? "arrow " : "blow ") + box % hull.boxes().size() + " sees " + (seen == null ? "nothing" : seen.getEntity().getType().toShortString()) + ", middle " + String.format(java.util.Locale.ROOT, "%.1f", Math.sqrt(who[0].getBoundingBox().distanceToSqr(player.getEyePosition()))) + " away");
			}
			if (tick % 24 == 22) {
				System.out.println("SHOT AIM   lost " + (before[0] - who[0].getHealth()));
			}
			return false;
		});
	}

	/** name song: starts one and follows it to the end. */
	static void song(MinecraftServer server, ServerPlayer player) {
		ServerLevel sea = sea(server);
		SeaShape shape = Depths.shape(sea);
		SeaShape.Place cove = shape.cove(0, 0);
		player.setGameMode(GameType.CREATIVE);
		for (int k = 0; k < 64; k++) {
			double a = k * 0.7;
			int x = cove.x() + (int) (Math.cos(a) * 190);
			int z = cove.z() + (int) (Math.sin(a) * 190);
			if (shape.column(x, z).floor < SeaShape.LEVEL - 14) {
				player.teleportTo(sea, x + 0.5, SeaShape.LEVEL - 4, z + 0.5, 0, 0);
				break;
			}
		}
		player.getAbilities().flying = true;
		player.onUpdateAbilities();
		System.out.println("SHOT SONG cove " + cove + " from " + player.position());
		boolean[] begun = {false};
		every(server, 2000, tick -> {
			if (tick == 0) {
				long at = System.nanoTime();
				begun[0] = SeaSong.start(sea, player);
				System.out.println("SHOT SONG started " + begun[0] + " in " + (System.nanoTime() - at) / 1000000 + " ms");
			}
			var singer = sea.getEntitiesOfClass(Dinosaur.class, new AABB(player.position(), player.position()).inflate(70), one -> one.getType() == LostWorld.PLESIOSAUR && one.alpha()).stream().findFirst().orElse(null);
			if (singer == null) {
				return true;
			}
			if (tick % 20 == 0) {
				player.teleportTo(sea, singer.getX() + 9, singer.getY() + 1, singer.getZ() + 9, player.getYRot(), 0);
			}
			boolean done = player.getAdvancements().getOrStartProgress(server.getAdvancements().get(LostWorld.id("song"))).isDone();
			if (tick % 150 == 0 || done) {
				System.out.printf(java.util.Locale.ROOT, "SHOT SONG %d at %.0f %.0f %.0f, cove %.0f away, done %s%n", tick, singer.getX(), singer.getY(), singer.getZ(), cove.to(singer.getX(), singer.getZ()), done);
			}
			return done;
		});
	}

	/** name press [shell]: stands at the bottom of the Abyss and counts what it costs. */
	static void press(MinecraftServer server, ServerPlayer player, String[] shot) {
		ServerLevel sea = sea(server);
		BlockPos o = origin(sea, "abyss");
		player.setGameMode(GameType.SURVIVAL);
		player.removeAllEffects();
		player.setHealth(20);
		for (int i = 0; i < 4; i++) {
			player.setItemSlot(SLOTS[i], shot.length > 2 && shot[2].equals("diving") ? new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse("alexscaves:diving_" + new String[] {"helmet", "chestplate", "leggings", "boots"}[i])))
				: shot.length > 2 ? new net.minecraft.world.item.ItemStack(com.lostworld.item.ArmorSets.SHELLGUARD.items[i]) : net.minecraft.world.item.ItemStack.EMPTY);
		}
		player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WATER_BREATHING, 2000));
		player.teleportTo(sea, o.getX() + 0.5, o.getY() + 2, o.getZ() + 0.5, 0, 0);
		every(server, 90, tick -> {
			if (tick % 20 == 0) {
				System.out.println("SHOT PRESS " + tick + " weight " + com.lostworld.Pressure.at(player) + " hp " + player.getHealth() + " " + player.isAlive());
			}
			return !player.isAlive();
		});
	}
}
