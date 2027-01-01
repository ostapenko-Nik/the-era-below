package com.lostworld.shots;

import java.awt.image.BufferedImage;
import java.io.File;
import java.util.List;
import java.util.Set;

import com.lostworld.LostWorld;
import com.lostworld.block.Exhibit;
import com.lostworld.block.TrophyBlock;
import com.lostworld.entity.Ashfang;
import com.lostworld.entity.BoneBoat;
import com.lostworld.entity.Dinosaur;
import com.lostworld.item.ArmorSets;
import com.lostworld.world.Cavern;
import com.lostworld.world.SeaGate;
import com.lostworld.world.SeaGenerator;
import com.lostworld.world.SeaShape;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Shots and plays for the tier below, tame beasts and the museum. */
final class Depths {
	static final Set<String> PLAYS = Set.of("deeptour", "deepgate", "deepbeasts", "chariot", "levlook", "levwalk", "levfree", "levhurt", "deepkit", "skytour", "skyspring", "skyrace", "skybeasts", "skyboss", "nethost", "eraice", "eracoal", "eraroad", "eramouth", "erabeasts", "eraclimb", "eramap", "pets", "saddle", "trap", "museum", "glide", "storm", "dive", "mosa", "harker", "sets", "sleepers", "boat", "gear", "whirl", "coats", "homestead", "ring", "migration", "station", "cable", "craft", "camps", "yards", "heads", "chart", "spill", "riddlea", "riddleb", "seams", "temple", "rimecrest", "thaw", "polar", "eruption", "ash_winter", "collapse", "flood", "night", "hunger");
	private static volatile Dinosaur actor;
	private static Vec3 middle;
	private static int found;

	private Depths() {
	}

	private static void say(String text, Object... args) {
		System.out.println("SHOT PLAY " + String.format(java.util.Locale.ROOT, text, args));
	}

	static void photo(Minecraft client, String name) {
		net.minecraft.client.Screenshot.grab(client.gameDirectory, name + ".png", client.getMainRenderTarget(), text -> { });
	}

	static void look(ServerPlayer player, ServerLevel level, Vec3 eye, Vec3 to) {
		Vec3 way = to.subtract(eye);
		player.teleportTo(level, eye.x, eye.y - 1.62, eye.z, (float) Math.toDegrees(Math.atan2(way.z, way.x)) - 90, (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
	}

	static SeaShape shape(ServerLevel sea) {
		return ((SeaGenerator) sea.getChunkSource().getGenerator()).shape();
	}

	static void census(MinecraftServer server, ServerPlayer player, Cavern cavern, String what) {
		boolean sea = what.equals("SEA");
		ServerLevel level = sea ? server.getLevel(LostWorld.SEA_LEVEL) : server.overworld();
		Vec3 spot = null;
		if (sea) {
			SeaShape.Place p = shape(level).spring(0, 0);
			spot = new Vec3(p.x() + 24.5, shape(level).column(p.x() + 24, p.z()).floor + 1, p.z() + 0.5);
		} else if (what.equals("GLACIER")) {
			int x = cavern.centerX + 40;
			int z = cavern.centerZ + 40;
			level.getChunk(x >> 4, z >> 4);
			spot = new Vec3(x, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z), z);
		} else {
			int most = -1;
			for (int x = cavern.centerX - 500; x < cavern.centerX + 500; x += 20) {
				for (int z = cavern.centerZ - 500; z < cavern.centerZ + 500; z += 20) {
					Cavern.Column c = cavern.column(x, z);
					if (!c.open() || !c.zone.name().equals(what) || c.fluid != Cavern.Fluid.NONE || what.equals("CHASM") && c.floor < Cavern.GAS_LEVEL + 3) {
						continue;
					}
					int near = 0;
					for (int k = 0; k < 16; k++) {
						near += cavern.column(x + (int) (Math.cos(k * 0.3927) * 45), z + (int) (Math.sin(k * 0.3927) * 45)).zone == c.zone ? 1 : 0;
					}
					if (near > most) {
						most = near;
						spot = new Vec3(x + 0.5, c.floor + 1, z + 0.5);
					}
				}
			}
		}
		if (spot == null) {
			System.out.println("SHOT CENSUS no " + what);
			return;
		}
		look(player, level, spot, spot.add(5, 0, 5));
		player.setGameMode(GameType.CREATIVE);
		Vec3 at = spot;
		Tides.busy = true;
		new Thread(() -> {
			try {
				Thread.sleep(12000);
				server.execute(() -> level.getEntitiesOfClass(Dinosaur.class, new AABB(at, at).inflate(400), one -> !(one instanceof com.lostworld.entity.Boss)).forEach(net.minecraft.world.entity.Entity::discard));
				Thread.sleep(500);
				server.execute(() -> {
					for (int i = 0; i < 180; i++) {
						if (sea) {
							com.lostworld.entity.Population.sea(level);
						} else {
							com.lostworld.entity.Population.tick(level);
						}
					}
					java.util.Map<String, Integer> who = new java.util.TreeMap<>();
					level.getEntitiesOfClass(Dinosaur.class, new AABB(at, at).inflate(150), one -> !(one instanceof com.lostworld.entity.Boss)).forEach(one -> who.merge(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(one.getType()).getPath(), 1, Integer::sum));
					System.out.println("SHOT CENSUS " + what + " " + at + " " + who.values().stream().mapToInt(i -> i).sum() + " " + who);
					Tides.busy = false;
				});
			} catch (InterruptedException ignored) {
			}
		}).start();
	}

	/** Room between lairs and currents, cliffs in the bed, and a mosasaur thrown on dry land. */
	static void lairs(MinecraftServer server, ServerPlayer player) {
		ServerLevel sea = server.getLevel(LostWorld.SEA_LEVEL);
		SeaShape shape = shape(sea);
		double least = 9999;
		int shallow = 0;
		int all = 0;
		for (int i = -8; i < 9; i++) {
			for (int j = -8; j < 9; j++) {
				for (SeaShape.Place nest : shape.nests(i * 704 + 352, j * 704 + 352, 1)) {
					all++;
					least = Math.min(least, shape.spring(nest.x(), nest.z()).to(nest.x(), nest.z()));
					for (int k = 0; k < 16; k++) {
						shallow += shape.column(nest.x() + (int) (Math.cos(k * 0.3927) * 36), nest.z() + (int) (Math.sin(k * 0.3927) * 36)).floor > SeaShape.LEVEL - 12 ? 1 : 0;
					}
				}
			}
		}
		int cliffs = 0;
		StringBuilder where = new StringBuilder();
		for (int x = -900; x < 900; x += 2) {
			SeaShape.Column last = shape.column(x, -900);
			for (int z = -899; z < 900; z++) {
				SeaShape.Column c = shape.column(x, z);
				if (Math.abs(c.floor - last.floor) > 5 && c.ceil - c.floor > 12 && last.ceil - last.floor > 12) {
					if (cliffs++ % 40 == 0) {
						where.append(String.format(" [%d %d: %d-%d spring %.0f nest %.0f %s]", x, z, last.floor, c.floor, c.spring, c.nest, c.land));
					}
				}
				last = c;
			}
		}
		System.out.println("SHOT LAIRS " + all + ", least room " + least + ", shallow spots " + shallow + ", cliffs " + cliffs + " of 1620000" + where.substring(0, Math.min(1500, where.length())));
		SeaShape.Place nest = shape.nest(0, 0);
		SeaShape.Place spring = shape.spring(0, 0);
		look(player, sea, new Vec3(spring.x() + 30, SeaShape.LEVEL + 30, spring.z() + 30), new Vec3(spring.x(), SeaShape.LEVEL + 5, spring.z()));
		sea.getChunk(spring.x() >> 4, spring.z() >> 4);
		com.lostworld.entity.Mosasaur lost = LostWorld.MOSASAUR.create(sea);
		lost.moveTo(spring.x() + 14, shape.column(spring.x() + 14, spring.z()).floor + 4, spring.z(), 0, 0);
		lost.addTag("beached");
		lost.setPersistenceRequired();
		sea.addFreshEntity(lost);
		System.out.println("SHOT LAIRS nest " + nest + " spring " + spring + " beached at " + lost.position());
	}

	/** name sea what distance height degrees [target height]: something of the lower tier from one side. what: sea shore thicket graveyard spring nest wreck */
	static void sea(MinecraftServer server, ServerPlayer player, String[] shot) {
		ServerLevel sea = server.getLevel(LostWorld.SEA_LEVEL);
		SeaShape shape = shape(sea);
		int x = 0;
		int z = 0;
		String what = shot[2];
		SeaShape.Place place = switch (what) {
			case "spring" -> shape.spring(0, 0);
			case "nest" -> shape.nest(0, 0);
			case "wreck" -> {
				int deep = 0;
				SeaShape.Place best = null;
				for (int i = -4; i < 5; i++) {
					for (int j = -4; j < 5; j++) {
						SeaShape.Place one = shape.wreck(i, j);
						deep += one == null ? 0 : 1;
						if (one != null && (best == null || one.to(0, 0) < best.to(0, 0))) {
							best = one;
						}
					}
				}
				System.out.println("SHOT SEA wrecks in 81 cells: " + deep);
				yield best;
			}
			default -> null;
		};
		if (place != null) {
			x = place.x();
			z = place.z();
		} else {
			SeaShape.Land land = SeaShape.Land.valueOf(what.toUpperCase(java.util.Locale.ROOT));
			search:
			for (int r = 0; r < 4000; r += 24) {
				for (int k = 0; k < 40; k++) {
					x = (int) (Math.cos(k * Math.PI / 20) * r);
					z = (int) (Math.sin(k * Math.PI / 20) * r);
					boolean all = true;
					for (int s = 0; s < 8; s++) {
						all &= shape.column(x + (int) (Math.cos(s * 0.785) * 36), z + (int) (Math.sin(s * 0.785) * 36)).land == land;
					}
					if (all && shape.column(x, z).land == land) {
						break search;
					}
				}
			}
		}
		double a = Math.toRadians(Double.parseDouble(shot[5]));
		double r = Double.parseDouble(shot[3]);
		int floor = shape.column(x, z).floor;
		int base = what.equals("wreck") || what.equals("nest") ? floor : Math.max(floor, SeaShape.LEVEL);
		Vec3 eye = new Vec3(x + Math.cos(a) * r, base + Double.parseDouble(shot[4]), z + Math.sin(a) * r);
		eye = new Vec3(eye.x, Math.max(eye.y, shape.column((int) eye.x, (int) eye.z).floor + 2.5), eye.z);
		System.out.println("SHOT SEA " + what + " at " + x + " " + base + " " + z);
		player.setGameMode(GameType.SPECTATOR);
		look(player, sea, eye, new Vec3(x, base + (shot.length > 6 ? Double.parseDouble(shot[6]) : 4), z));
	}

	static boolean chest(MinecraftServer server, ServerPlayer player, Cavern cavern, String[] shot) {
		String table = shot[2];
		boolean sea = table.equals("castaway") || table.equals("mosasaur_hoard");
		ServerLevel level = sea ? server.getLevel(LostWorld.SEA_LEVEL) : server.overworld();
		List<double[]> where = new java.util.ArrayList<>();
		switch (table) {
			case "castaway" -> {
				SeaShape shape = shape(level);
				where.add(new double[] {shape.spring(0, 0).x() + 19, shape.spring(0, 0).z() + 4, 1});
				com.lostworld.world.SeaMark.SEA_CAMP.around(shape, 0, 0, 1500).forEach(p -> where.add(new double[] {p.x(), p.z(), 0}));
			}
			case "mosasaur_hoard" -> where.add(new double[] {shape(level).nest(0, 0).x(), shape(level).nest(0, 0).z(), 0});
			case "glacier_entrance", "glacier_cache" -> {
				where.add(new double[] {cavern.shaft.x(), cavern.shaft.z(), 6});
				com.lostworld.world.GlacierBuilder.halls(cavern, cavern.seed, 520).forEach(hall -> where.add(new double[] {hall.x, hall.z, 0}));
			}
			case "bone_maze" -> {
				Cavern.Point p = com.lostworld.world.Landmark.BONE_MAZE.in(cavern);
				where.add(new double[] {p.x(), p.z(), 3});
			}
			default -> {
				if (table.equals("lava_hoard")) {
					Cavern.Point p = com.lostworld.world.Landmark.LAVA_LAKE.in(cavern);
					where.add(new double[] {p.x(), p.z(), 4});
					break;
				}
				for (int i = 0; i < 50; i++) {
					double a = com.lostworld.world.Noise.rand(cavern.seed, i, 221, 0) * Math.PI * 2;
					double r = 0.88 * Math.sqrt(com.lostworld.world.Noise.rand(cavern.seed, i, 222, 0));
					Cavern.Point p = cavern.toWorld(Math.cos(a) * r, Math.sin(a) * r);
					where.add(new double[] {p.x(), p.z(), 0});
				}
			}
		}
		int left = Integer.parseInt(shot[3]);
		for (double[] one : where) {
			int reach = (int) one[2];
			java.util.Set<net.minecraft.world.level.ChunkPos> chunks = new java.util.LinkedHashSet<>();
			for (int i = -8; i <= 8; i += 16) {
				for (int j = -8; j <= 8; j += 16) {
					for (int cx = -reach; cx <= reach; cx++) {
						for (int cz = -reach; cz <= reach; cz++) {
							chunks.add(new net.minecraft.world.level.ChunkPos(((int) Math.floor(one[0] + i) >> 4) + cx, ((int) Math.floor(one[1] + j) >> 4) + cz));
						}
					}
				}
			}
			for (net.minecraft.world.level.ChunkPos at : chunks) {
				for (var entry : level.getChunk(at.x, at.z).getBlockEntities().entrySet()) {
					if (entry.getValue() instanceof net.minecraft.world.level.block.entity.ChestBlockEntity box && box.getLootTable() != null && box.getLootTable().location().getPath().equals("chests/" + table) && left-- == 0) {
						Vec3 to = Vec3.atCenterOf(entry.getKey());
						net.minecraft.core.Direction front = box.getBlockState().getValue(net.minecraft.world.level.block.ChestBlock.FACING);
						double turn = Math.atan2(front.getStepZ(), front.getStepX()) + Math.toRadians(Double.parseDouble(shot[6]));
						Vec3 centre = to.add(front.getStepX() * 3, 0.5, front.getStepZ() * 3);
						System.out.println("SHOT CHEST " + table + " " + entry.getKey());
						player.setGameMode(GameType.SPECTATOR);
						look(player, level, centre.add(Math.cos(turn) * Double.parseDouble(shot[4]), Double.parseDouble(shot[5]), Math.sin(turn) * Double.parseDouble(shot[4])), centre);
						return true;
					}
				}
			}
		}
		System.out.println("SHOT CHEST none " + table);
		return false;
	}

	/** Draws the lower tier from above and in section, and counts what it is made of. */
	static void map(MinecraftServer server) {
		System.out.println("SHOT LIFE " + server.getWorldData().worldGenSettingsLifecycle());
		server.registryAccess().registries().filter(one -> one.value().registryLifecycle() != com.mojang.serialization.Lifecycle.stable()).forEach(one -> System.out.println("SHOT LIFE " + one.key().location() + " " + one.value().registryLifecycle() + " "
			+ one.value().registryKeySet().stream().filter(key -> life(one.value(), key)).toList()));
		SeaShape shape = shape(server.getLevel(LostWorld.SEA_LEVEL));
		int n = 800;
		int by = 4;
		BufferedImage image = new BufferedImage(n, n + 240, BufferedImage.TYPE_INT_RGB);
		int[] lands = new int[SeaShape.Land.values().length];
		long begun = System.nanoTime();
		for (int i = 0; i < n; i++) {
			for (int j = 0; j < n; j++) {
				SeaShape.Column c = shape.column((i - n / 2) * by, (j - n / 2) * by);
				lands[c.land.ordinal()]++;
				int h = Math.clamp((c.floor + 64) * 255 / 180, 0, 255);
				int color = switch (c.land) {
					case SEA -> h / 4 << 16 | h / 2 << 8 | Math.min(255, 60 + h);
					case SHORE -> h << 16 | h << 8 | h * 3 / 4;
					case THICKET -> h / 3 << 16 | h << 8 | h / 2;
					case GRAVEYARD -> h << 16 | h * 3 / 4 << 8 | h / 2;
					case REEF -> h << 16 | h / 2 << 8 | h * 3 / 4;
					case ABYSS -> h / 6 << 16 | h / 4 << 8 | h / 2;
				};
				if (c.spring < 8) {
					color = 0xFFFFFF;
				} else if (c.nest < 58 && c.nest > 50) {
					color = 0xFF3030;
				}
				image.setRGB(i, j, color);
			}
		}
		double each = (System.nanoTime() - begun) / 1000.0 / n / n;
		for (int i = 0; i < n; i++) {
			SeaShape.Column c = shape.column(i - n / 2, 0);
			for (int y = -64; y < 176; y++) {
				image.setRGB(i, n + 175 - y, y <= c.floor || y >= c.ceil ? 0x504840 : y <= SeaShape.LEVEL ? 0x2060A0 : 0x101418);
			}
		}
		try {
			javax.imageio.ImageIO.write(image, "png", new File("screenshots/seamap.png"));
		} catch (java.io.IOException e) {
			throw new IllegalStateException(e);
		}
		double all = n * n / 100.0;
		System.out.printf("SHOT SEAMAP sea %.0f%% shore %.0f%% thicket %.0f%% graveyard %.0f%%, %.1f us a column%n", lands[0] / all, lands[1] / all, lands[2] / all, lands[3] / all, each);
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	private static boolean life(net.minecraft.core.Registry registry, net.minecraft.resources.ResourceKey key) {
		return ((java.util.Optional<net.minecraft.core.RegistrationInfo>) registry.registrationInfo(key)).map(info -> info.lifecycle() != com.mojang.serialization.Lifecycle.stable()).orElse(true);
	}

	// ---- plays -------------------------------------------------------------------------------------------------

	static Dinosaur tame(ServerLevel level, ServerPlayer player, String type, Vec3 at, float yaw, int gear, boolean still, boolean alpha) {
		Dinosaur one = (Dinosaur) BuiltInRegistries.ENTITY_TYPE.get(LostWorld.id(type)).create(level);
		CompoundTag tag = new CompoundTag();
		one.saveWithoutId(tag);
		if (gear >= 0) {
			tag.putUUID("Owner", player.getUUID());
			tag.putInt("BondAge", 24000);
			tag.putInt("Trust", 90);
			tag.putInt("Gear", gear);
			tag.putBoolean("Stay", still);
		}
		one.load(tag);
		if (alpha) {
			tag.putBoolean("Alpha", true);
			one.load(tag);
		}
		one.moveTo(at.x, at.y, at.z, yaw, 0);
		one.setYBodyRot(yaw);
		one.setYHeadRot(yaw);
		one.setNoAi(still);
		level.addFreshEntity(one);
		return one;
	}

	static void set(MinecraftServer server, ServerPlayer player, Cavern cavern, String scene) {
		ServerLevel level = server.overworld();
		if (player.serverLevel() != level) {
			player.teleportTo(level, cavern.centerX, 0, cavern.centerZ, 0, 0);
		}
		actor = null;
		if (scene.equals("storm")) {
			Cavern.Point p = com.lostworld.world.Landmark.ARENA.in(cavern);
			middle = new Vec3(p.x(), Cavern.ARENA_FLOOR + 1, p.z());
			player.setGameMode(GameType.CREATIVE);
			look(player, level, middle.add(0, 2.6, 20), middle);
			return;
		}
		if (scene.equals("dive") || scene.equals("whirl")) {
			Cavern.Point p = SeaGate.of(cavern);
			middle = new Vec3(p.x() + 0.5, 0, p.z() + 0.5);
			player.setGameMode(GameType.CREATIVE);
			player.getAbilities().flying = false;
			player.onUpdateAbilities();
			int floor = cavern.column((int) p.x(), (int) p.z()).floor;
			look(player, level, new Vec3(p.x() + 9, floor + 12, p.z() + 9), new Vec3(p.x(), floor + 2, p.z()));
			return;
		}
		if (scene.equals("mosa") || scene.equals("harker") || scene.equals("boat")) {
			ServerLevel sea = server.getLevel(LostWorld.SEA_LEVEL);
			SeaShape shape = shape(sea);
			player.setGameMode(GameType.CREATIVE);
			player.getAbilities().flying = false;
			player.onUpdateAbilities();
			if (scene.equals("harker")) {
				sea(server, player, new String[] {"", "", "thicket", "0", "3", "0"});
				player.setGameMode(GameType.CREATIVE);
				middle = player.position();
			} else {
				SeaShape.Place nest = shape.nest(0, 0);
				middle = new Vec3(nest.x() + (scene.equals("boat") ? 200 : 6), SeaShape.LEVEL + 1, nest.z());
				look(player, sea, middle.add(0, 2, 0), middle.add(9, 0, 0));
			}
			return;
		}
		Scenes.set(level, player, cavern, "ride");
		double[] f = Scenes.field();
		middle = new Vec3(f[0], f[1], f[2]);
		level.getEntitiesOfClass(Dinosaur.class, new AABB(middle, middle).inflate(40)).forEach(net.minecraft.world.entity.Entity::discard);
		player.getInventory().clearContent();
		if (Below.PLAYS.contains(scene)) {
			Below.set(level, player, scene);
			return;
		}
		if (Heights.PLAYS.contains(scene)) {
			Heights.set(level, player, cavern, scene, middle);
			return;
		}
		if (Ages.PLAYS.contains(scene)) {
			Ages.set(level, player, cavern, scene, middle);
			return;
		}
		if (Camping.PLAYS.contains(scene)) {
			Camping.set(level, player, cavern, scene, middle);
			return;
		}
		if (Frost.PLAYS.contains(scene)) {
			Frost.set(level, player, cavern, scene, middle);
			return;
		}
		if (Living.PLAYS.contains(scene)) {
			Living.set(level, player, cavern, scene, middle);
			return;
		}
		if (Legacy.PLAYS.contains(scene)) {
			Legacy.set(level, player, scene, middle);
			return;
		}
		if (Set.of("pets", "sleepers", "museum", "sets").contains(scene)) {
			player.setGameMode(GameType.SPECTATOR);
		}
		switch (scene) {
			case "pets" -> {
				String[] types = {"triceratops", "dakotaraptor", "mammoth", "ankylosaurus", "iguanodon", "stegosaurus"};
				for (int i = 0; i < types.length; i++) {
					tame(level, player, types[i], middle.add(-11 + (i % 3) * 11, 0, 9 - (i / 3) * 10), 200, i == 5 ? 3 : 7, true, false);
				}
				look(player, level, middle.add(5, 8, -15), middle.add(0, 1.5, 4));
			}
			case "sleepers" -> {
				String[] types = {"triceratops", "tyrannosaur", "dakotaraptor", "stegosaurus", "mammoth", "iguanodon"};
				for (int i = 0; i < types.length; i++) {
					tame(level, player, types[i], middle.add(-12 + (i % 3) * 12, 0, 10 - (i / 3) * 13), 200, -1, true, i != 5);
				}
				look(player, level, middle.add(0, 8, -11), middle.add(0, 1, 6));
			}
			case "saddle" -> actor = tame(level, player, "triceratops", middle.add(0, 0, 5), 0, 7, false, false);
			case "trap" -> {
				level.setBlockAndUpdate(BlockPos.containing(middle.add(0, 0, 5)), LostWorld.BEAST_TRAP.defaultBlockState());
				actor = tame(level, player, "dakotaraptor", middle.add(0, 0, 5), 90, -1, false, false);
				player.getInventory().setItem(0, new ItemStack(LostWorld.DINO_MEAT, 16));
			}
			case "gear" -> {
				for (int i = -4; i <= 4; i++) {
					for (int j = 2; j <= 14; j++) {
						level.setBlockAndUpdate(BlockPos.containing(middle.add(i, -1, j)), Blocks.LAVA.defaultBlockState());
					}
				}
				for (int k = 0; k < 4; k++) {
					player.setItemSlot(List.of(net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET).get(k), new ItemStack(ArmorSets.FIREWALKER.items[k]));
				}
				ItemStack lure = new ItemStack(LostWorld.LURE);
				lure.set(LostWorld.SPECIES, LostWorld.id("triceratops"));
				player.getInventory().setItem(0, lure);
				player.getInventory().setItem(1, new ItemStack(LostWorld.SMOKE_BOMB, 4));
				player.getInventory().selected = 0;
				player.setGameMode(GameType.SURVIVAL);
				look(player, level, middle.add(0, 1.7, 0), middle.add(0, 1.2, 10));
			}
			case "glide" -> {
				player.getInventory().setItem(0, new ItemStack(LostWorld.BONE_GLIDER));
				look(player, level, middle.add(0, 24, -10), middle.add(0, 20, 20));
			}
			case "sets" -> {
				List<net.minecraft.world.item.Item> held = List.of(LostWorld.GRAPPLE, LostWorld.AMBERITE_SWORD, LostWorld.ABYSS_CLEAVER, LostWorld.AMBERITE_AXE, LostWorld.AMBERITE_PICKAXE, LostWorld.ROPE_HOOK);
				for (int i = 0; i < 6; i++) {
					var stand = new net.minecraft.world.entity.decoration.ArmorStand(level, middle.x - 4.5 + i * 1.8, middle.y, middle.z + 4);
					stand.setShowArms(true);
					stand.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(held.get(i)));
					for (int k = 0; k < 4; k++) {
						stand.setItemSlot(List.of(net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET).get(k),
							new ItemStack(i == 5 ? List.of(LostWorld.PATHFINDER_HELMET, LostWorld.PATHFINDER_CHESTPLATE, LostWorld.PATHFINDER_LEGGINGS, LostWorld.PATHFINDER_BOOTS).get(k) : ArmorSets.values()[i].items[k]));
					}
					stand.setYRot(180);
					level.addFreshEntity(stand);
				}
				look(player, level, middle.add(0, 1.9, -1.6), middle.add(0, 0.9, 4));
			}
			case "museum" -> {
				String[] types = {"tyrannosaur", "triceratops", "stegosaurus", "mammoth", "plesiosaur", "mosasaur", "brachiosaurus", "ankylosaurus", "dakotaraptor", "pteranodon"};
				for (int i = 0; i < types.length; i++) {
					BlockPos at = BlockPos.containing(middle.add(-12 + (i % 5) * 6, 0, 2 + (i / 5) * 8));
					level.setBlockAndUpdate(at, LostWorld.SKELETON_STAND.defaultBlockState());
					Exhibit exhibit = (Exhibit) level.getBlockEntity(at);
					exhibit.species = LostWorld.id(types[i]);
					exhibit.bones = i == 8 ? 7 : 31;
					exhibit.turn = 3;
					exhibit.size = i == 6 ? 0 : 1;
					exhibit.changed();
				}
				String[] heads = {"tyrannosaur", "triceratops", "stegosaurus", "mammoth", "brachiosaurus", "baryonyx", "dakotaraptor", "ankylosaurus", "pachycephalosaurus", "iguanodon", "plesiosaur", "dilophosaurus"};
				for (int i = 0; i < 6; i++) {
					for (int j = 0; j < 4; j++) {
						level.setBlockAndUpdate(BlockPos.containing(middle.add(-7 + i * 2, j, -6)), Blocks.STRIPPED_SPRUCE_WOOD.defaultBlockState());
						level.setBlockAndUpdate(BlockPos.containing(middle.add(-6 + i * 2, j, -6)), Blocks.STRIPPED_SPRUCE_WOOD.defaultBlockState());
					}
					for (int j = 0; j < 2; j++) {
						BlockPos at = BlockPos.containing(middle.add(-7 + i * 2, 0.5 + j * 2, -7));
						level.setBlockAndUpdate(at, LostWorld.TROPHY_BLOCK.defaultBlockState().setValue(TrophyBlock.FACING, Direction.NORTH));
						Exhibit exhibit = (Exhibit) level.getBlockEntity(at);
						exhibit.species = LostWorld.id(heads[i + j * 6]);
						exhibit.changed();
					}
				}
				var row = List.of(LostWorld.GLOWCAP, LostWorld.DUSKCAP, LostWorld.GLOWCAP_STEM, LostWorld.GLOWWORMS, LostWorld.SPORE_TUFT, LostWorld.BEAST_TRAP, LostWorld.DISPLAY_CASE, LostWorld.DISPLAY_CASE);
				for (int i = 0; i < row.size(); i++) {
					BlockPos at = BlockPos.containing(middle.add(-7 + i * 1.5, 0, -9));
					level.setBlockAndUpdate(at, row.get(i).defaultBlockState());
					if (level.getBlockEntity(at) instanceof Exhibit exhibit) {
						exhibit.item = new ItemStack(i == 6 ? LostWorld.ABYSS_CLEAVER : LostWorld.MOSASAUR_FANG);
						exhibit.changed();
					}
				}
				look(player, level, middle.add(-1.5, 2.6, -11.5), middle.add(-1.5, 1.7, -7));
			}
			default -> {
			}
		}
	}

	static boolean tick(Minecraft client, MinecraftServer server, String scene, String name, int t) {
		boolean end = switch (scene) {
			case "pets", "sleepers", "museum", "sets" -> still(client, server, scene, name, t);
			case "migration", "eruption", "ash_winter", "collapse", "flood", "night", "hunger" -> Living.tick(client, server, scene, name, t);
			case "station", "cable", "craft", "camps", "yards", "heads", "chart", "spill", "riddlea", "riddleb", "seams" -> Camping.tick(client, server, scene, name, t);
			case "deeptour", "deepgate", "deepbeasts", "chariot", "levlook", "levwalk", "levfree", "levhurt", "deepkit" -> Below.tick(client, server, scene, name, t);
			case "skytour", "skyspring", "skyrace", "skybeasts", "skyboss", "nethost" -> Heights.tick(client, server, scene, name, t);
			case "eraice", "eracoal", "eraroad", "eramouth", "erabeasts", "eraclimb", "eramap" -> Ages.tick(client, server, scene, name, t);
			case "temple", "rimecrest", "thaw", "polar" -> Frost.tick(client, server, scene, name, t);
			case "coats", "homestead", "ring" -> Legacy.tick(client, server, scene, name, t);
			case "saddle" -> saddle(client, server, name, t);
			case "trap" -> trap(client, server, name, t);
			case "glide" -> glide(client, name, t);
			case "gear" -> gear(client, server, name, t);
			case "storm" -> storm(client, server, name, t);
			case "whirl" -> whirl(client, server, t);
			case "dive" -> dive(client, server, name, t);
			case "harker" -> harker(client, server, name, t);
			default -> mosa(client, server, scene, name, t);
		};
		if (end) {
			client.options.keyUp.setDown(false);
			client.options.keyJump.setDown(false);
			client.options.keyShift.setDown(false);
			client.options.keyUse.setDown(false);
			client.options.setCameraType(CameraType.FIRST_PERSON);
			client.options.fov().set(70);
		}
		return end;
	}

	private static boolean still(Minecraft client, MinecraftServer server, String scene, String name, int t) {
		if (t == 5) {
			client.player.getAbilities().flying = true;
			server.execute(() -> server.getPlayerList().getPlayers().getFirst().setGameMode(GameType.SPECTATOR));
		}
		if (scene.equals("sets")) {
			client.options.fov().set(50);
		}
		if (t == 60) {
			photo(client, name + "_a");
			server.execute(() -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				ServerLevel level = server.overworld();
				if (scene.equals("museum")) {
					look(player, level, middle.add(0, 7, -5), middle.add(0, 0.5, 5));
				}
				if (scene.equals("sleepers")) {
					level.getEntitiesOfClass(Dinosaur.class, new AABB(middle, middle).inflate(30)).forEach(one -> one.act(Dinosaur.Action.SLEEP));
				}
				if (scene.equals("sets")) {
					look(player, level, middle.add(2, 2.4, 8), middle.add(0, 1, 4));
				}
			});
		}
		if (t == 120) {
			photo(client, name + "_b");
			if (scene.equals("sleepers")) {
				server.execute(() -> server.overworld().getEntitiesOfClass(Dinosaur.class, new AABB(middle, middle).inflate(30)).forEach(one -> one.act(Dinosaur.Action.DRINK)));
			}
			if (scene.equals("pets")) {
				client.level.getEntitiesOfClass(Dinosaur.class, new AABB(middle, middle).inflate(30)).stream().filter(one -> one.getType() == LostWorld.TRICERATOPS).findFirst().ifPresent(one -> {
					server.execute(() -> look(server.getPlayerList().getPlayers().getFirst(), server.overworld(), one.position().add(4, 3, -6), one.position().add(0, 2, 0)));
					client.options.hideGui = false;
				});
			}
		}
		if (t == 140 && scene.equals("pets")) {
			client.level.getEntitiesOfClass(Dinosaur.class, new AABB(middle, middle).inflate(30)).stream().filter(one -> one.getType() == LostWorld.TRICERATOPS).findFirst().ifPresent(Dinosaur.petScreen);
		}
		if (scene.equals("sets") && (t == 130 || t == 150)) {
			// Every picture of an item that is not a block, in the slots of a chest.
			List<ItemStack> all = net.minecraft.core.registries.BuiltInRegistries.ITEM.stream().filter(i -> net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(i).getNamespace().equals("lostworld")
				&& !(i instanceof net.minecraft.world.item.BlockItem) && !(i instanceof net.minecraft.world.item.SpawnEggItem)).map(ItemStack::new).toList();
			var chest = new net.minecraft.world.SimpleContainer(54);
			for (int i = 0; i < 54 && i + (t - 130) / 20 * 54 < all.size(); i++) {
				chest.setItem(i, all.get(i + (t - 130) / 20 * 54));
			}
			client.setScreen(new net.minecraft.client.gui.screens.inventory.ContainerScreen(net.minecraft.world.inventory.ChestMenu.sixRows(0, client.player.getInventory(), chest), client.player.getInventory(), net.minecraft.network.chat.Component.literal(all.size() + " items")));
		}
		if (scene.equals("sets") && t == 148) {
			photo(client, name + "_items");
		}
		if (t == 170) {
			photo(client, name + "_c");
			client.setScreen(null);
			if (scene.equals("sleepers")) {
				server.execute(() -> server.overworld().getEntitiesOfClass(Dinosaur.class, new AABB(middle, middle).inflate(30)).forEach(one -> one.act(Dinosaur.Action.STUN)));
			}
		}
		if (t == 210 && scene.equals("sleepers")) {
			photo(client, name + "_d");
		}
		return t > 220;
	}

	private static Dinosaur seen(Minecraft client) {
		return actor != null && client.level.getEntity(actor.getId()) instanceof Dinosaur one ? one : null;
	}

	private static boolean saddle(Minecraft client, MinecraftServer server, String name, int t) {
		Dinosaur one = seen(client);
		if (one == null) {
			return t > 300;
		}
		if (t == 60) {
			client.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, one.getBoundingBox().getCenter());
			client.player.getInventory().selected = 5;
			say("mount %s", client.gameMode.interact(client.player, one, InteractionHand.MAIN_HAND));
		}
		if (t == 75) {
			say("riding %s controls %s", client.player.isPassenger(), one.getControllingPassenger() == client.player);
			client.options.hideGui = false;
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			client.options.keyUp.setDown(true);
			photo(client, name + "_seat");
		}
		if (t == 110) {
			client.options.keyJump.setDown(true);
		}
		if (t == 128) {
			client.options.keyJump.setDown(false);
		}
		if (t > 75 && t < 190 && t % 8 == 0) {
			say("saddle t%d at %.1f %.1f speed %.2f action %s ready %s", t, one.getX() - middle.x, one.getZ() - middle.z, Math.hypot(one.getX() - one.xo, one.getZ() - one.zo), one.action(), one.bond().ready());
		}
		if (t == 136) {
			photo(client, name + "_ram");
		}
		if (t == 170) {
			client.options.keyUp.setDown(false);
			ClientHelp.attack(client);
		}
		if (t == 178) {
			say("strike %s", one.action());
			photo(client, name + "_strike");
		}
		if (t == 200) {
			client.options.keyShift.setDown(true);
		}
		if (t == 215) {
			client.options.keyShift.setDown(false);
			say("riding after sneak %s", client.player.isPassenger());
			client.options.hideGui = true;
		}
		return t > 230;
	}

	private static boolean trap(Minecraft client, MinecraftServer server, String name, int t) {
		Dinosaur one = seen(client);
		if (one == null) {
			return t > 300;
		}
		client.player.getInventory().selected = 0;
		client.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, one.getBoundingBox().getCenter());
		if (t % 20 == 0) {
			say("trap t%d snared %s at %.1f %.1f owner %s action %s", t, actor.snared(), actor.getX() - middle.x, actor.getZ() - middle.z, actor.ownerId() != null, actor.action());
		}
		if (t == 70) {
			photo(client, name + "_a");
		}
		if (t == 90 || t == 110 || t == 130) {
			say("feed %s", client.gameMode.interact(client.player, one, InteractionHand.MAIN_HAND));
		}
		return t > 180;
	}

	private static boolean glide(Minecraft client, String name, int t) {
		client.player.getInventory().selected = 0;
		if (t == 1) {
			// While the first chunks came the player has fallen to the ground.
			var server = client.getSingleplayerServer();
			server.execute(() -> look(server.getPlayerList().getPlayers().getFirst(), server.overworld(), middle.add(0, 24, -10), middle.add(0, 20, 20)));
		}
		if (t == 6) {
			client.options.keyUse.setDown(true);
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		}
		if (t % 10 == 0 && t < 130) {
			say("glide t%d using %s height %.1f v %.2f %.2f", t, client.player.isUsingItem(), client.player.getY() - middle.y, client.player.getDeltaMovement().horizontalDistance(), client.player.getDeltaMovement().y);
		}
		if (t == 40) {
			photo(client, name + "_a");
			client.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
		}
		if (t == 60) {
			photo(client, name + "_b");
		}
		return t > 130;
	}

	private static net.minecraft.world.entity.Entity[] fallen;

	/** A pig, a loose stone and a boat with the player in it get into the funnel. */
	private static boolean whirl(Minecraft client, MinecraftServer server, int t) {
		if (t == 60) {
			server.execute(() -> {
				ServerLevel level = server.overworld();
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				double y = player.getY() + 6;
				fallen = new net.minecraft.world.entity.Entity[] {net.minecraft.world.entity.EntityType.PIG.create(level), new net.minecraft.world.entity.item.ItemEntity(level, middle.x + 2, y, middle.z - 2, new ItemStack(net.minecraft.world.item.Items.STONE)),
					new net.minecraft.world.entity.vehicle.Boat(level, middle.x - 5, y, middle.z)};
				fallen[0].moveTo(middle.x + 3, y, middle.z + 1);
				for (net.minecraft.world.entity.Entity one : fallen) {
					level.addFreshEntity(one);
				}
				player.setGameMode(GameType.SURVIVAL);
				player.startRiding(fallen[2], true);
			});
		}
		if (t > 60 && t % 20 == 0 && fallen != null) {
			server.execute(() -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				say("whirl t%d pig %s %.1f %.1f, stone %s, player in %s riding %s health %.1f", t, fallen[0].isAlive(), fallen[0].getY(), Math.hypot(fallen[0].getX() - middle.x, fallen[0].getZ() - middle.z), fallen[1].isRemoved() ? "gone" : "here " + (int) fallen[1].getY(),
					player.level().dimension().location(), player.getVehicle(), player.getHealth());
			});
		}
		return t > 320;
	}

	private static boolean gear(Minecraft client, MinecraftServer server, String name, int t) {
		if (t == 5) {
			client.options.keyUp.setDown(true);
		}
		if (t == 45) {
			client.options.keyUp.setDown(false);
			say("on lava: block below %s, ground %s, burning %s, health %.1f", client.level.getBlockState(client.player.getOnPos()).getBlock().getDescriptionId(), client.player.onGround(), client.player.isOnFire(), client.player.getHealth());
			photo(client, name + "_lava");
			server.execute(() -> actor = tame(server.overworld(), server.getPlayerList().getPlayers().getFirst(), "triceratops", middle.add(-9, 0, -10), 0, -1, false, false));
		}
		if (t == 60) {
			client.player.getInventory().selected = 0;
			client.options.keyUse.setDown(true);
		}
		if (t == 62) {
			client.options.keyUse.setDown(false);
		}
		if (t > 45 && t < 200 && t % 20 == 0 && actor != null) {
			say("lure t%d triceratops %.1f away, action %s", t, actor.distanceTo(client.player), actor.action());
		}
		if (t == 200) {
			server.execute(() -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				actor.discard();
				player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 4000, 4, true, false));
				actor = tame(server.overworld(), player, "dakotaraptor", player.position().add(-7, 0, -7), 0, -1, false, false);
				actor.setTarget(player);
			});
		}
		if (t == 230) {
			client.player.getInventory().selected = 1;
			client.player.setXRot(80);
			client.options.keyUse.setDown(true);
		}
		if (t == 233) {
			client.options.keyUse.setDown(false);
			client.player.setXRot(10);
		}
		if (t > 200 && t % 10 == 0) {
			say("smoke t%d raptor %.1f away, target %s", t, actor.distanceTo(client.player), actor.getTarget() != null);
		}
		if (t == 260) {
			photo(client, name + "_smoke");
		}
		return t > 340;
	}

	private static boolean storm(Minecraft client, MinecraftServer server, String name, int t) {
		if (t > 0 && t % 20 == 0 || t == 101) {
			server.execute(() -> {
				ServerLevel level = server.overworld();
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				List<Ashfang> all = level.getEntitiesOfClass(Ashfang.class, new AABB(BlockPos.containing(middle)).inflate(120, 60, 120));
				if (all.isEmpty()) {
					say("no ashfang");
					return;
				}
				Ashfang one = all.getFirst();
				if (t == 100) {
					player.setGameMode(GameType.SURVIVAL);
					player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 4000, 4, true, false));
					player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 4000, 4, true, false));
					one.hurt(level.damageSources().playerAttack(player), one.getMaxHealth() * 0.62F);
				}
				if (t > 100 && t % 100 == 0) {
					float before = one.getHealth();
					one.invulnerableTime = 0;
					one.hurt(level.damageSources().playerAttack(player), 20);
					say("hit of 20 took %.1f", before - one.getHealth());
					one.setHealth(before);
				}
				say("storm t%d hidden %s flaring %s action %s health %.0f, %.1f from the middle, %.1f from me", t, one.hidden(), one.flaring(), one.action(), one.getHealth(), one.position().subtract(middle).horizontalDistance(), one.distanceTo(player));
				actor = one;
			});
		}
		if (t > 100 && actor != null && client.level.getEntity(actor.getId()) != null) {
			client.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, client.level.getEntity(actor.getId()).getBoundingBox().getCenter());
		}
		if (t > 130 && t % 40 == 10) {
			photo(client, name + "_" + t);
		}
		return t > 900;
	}

	private static boolean dive(Minecraft client, MinecraftServer server, String name, int t) {
		if (t == 60) {
			photo(client, name + "_lake");
			server.execute(() -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				player.teleportTo(middle.x, player.getY(), middle.z);
			});
		}
		if (t > 60 && t < 260) {
			client.player.setXRot(80);
			client.options.keyShift.setDown(client.level.dimension() != LostWorld.SEA_LEVEL);
		}
		if (t % 20 == 0) {
			say("dive t%d in %s at %s, block %s", t, client.level.dimension().location(), client.player.blockPosition().toShortString(), client.level.getBlockState(client.player.blockPosition()).getBlock().getDescriptionId());
		}
		if (t == 260) {
			client.options.keyShift.setDown(false);
			client.player.setXRot(5);
		}
		if (t == 300) {
			photo(client, name + "_sea");
			server.execute(() -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				if (player.serverLevel().dimension() == LostWorld.SEA_LEVEL) {
					SeaShape.Place spring = shape(player.serverLevel()).spring(player.getX(), player.getZ());
					say("spring at %d %d", spring.x(), spring.z());
					player.teleportTo(spring.x() + 0.5, SeaShape.LEVEL + 3, spring.z() + 0.5);
				}
			});
		}
		if (t == 620) {
			photo(client, name + "_back");
		}
		return t > 640;
	}

	private static boolean harker(Minecraft client, MinecraftServer server, String name, int t) {
		if (t == 60) {
			server.execute(() -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				ServerLevel sea = player.serverLevel();
				Dinosaur one = (Dinosaur) BuiltInRegistries.ENTITY_TYPE.get(LostWorld.id("harker")).create(sea);
				int x = player.getBlockX() + 14;
				one.moveTo(x, shape(sea).column(x, player.getBlockZ()).floor + 1.5, player.getZ(), 90, 0);
				sea.addFreshEntity(one);
				actor = one;
				player.setGameMode(GameType.SURVIVAL);
				player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 4000, 4, true, false));
			});
		}
		// First quietly, then at a run.
		client.options.keyShift.setDown(t > 60 && t < 220);
		client.options.keyUp.setDown(t > 100 && t < 120 || t > 240 && t < 300);
		client.options.keySprint.setDown(t > 240 && t < 300);
		Dinosaur one = seen(client);
		if (one != null) {
			client.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, one.getBoundingBox().getCenter());
		}
		if (t > 0 && t % 20 == 0 && actor != null) {
			say("harker t%d distance %.1f target %s action %s", t, actor.distanceTo(client.player), actor.getTarget() != null, actor.action());
		}
		if (t == 90 || t == 200 || t == 300 || t == 340) {
			photo(client, name + "_" + t);
		}
		return t > 360;
	}

	private static boolean mosa(Minecraft client, MinecraftServer server, String scene, String name, int t) {
		if (t == 50) {
			server.execute(() -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				ServerLevel sea = player.serverLevel();
				BoneBoat boat = new BoneBoat(LostWorld.BONE_BOAT_ENTITY, sea);
				boat.moveTo(player.getX(), SeaShape.LEVEL + 1.2, player.getZ(), -90, 0);
				sea.addFreshEntity(boat);
				player.startRiding(boat, true);
				if (scene.equals("mosa")) {
					player.setGameMode(GameType.SURVIVAL);
					player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 4000, 4, true, false));
					player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 4000, 4, true, false));
				} else {
					for (int i = 0; i < 3; i++) {
						Dinosaur one = tame(sea, player, i == 2 ? "ichthyosaur" : "plesiosaur", new Vec3(player.getX() + 9 + i * 4, SeaShape.LEVEL - 1.5, player.getZ() - 5 + i * 4), 90, i == 0 ? 7 : -1, false, false);
						say("sea beast %s", one);
					}
				}
			});
		}
		client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		if (scene.equals("boat")) {
			client.options.keyUp.setDown(t > 120 && t < 200);
			if (t > 0 && t % 20 == 0) {
				say("boat t%d riding %s speed %.2f", t, client.player.isPassenger(), client.player.getVehicle() == null ? 0 : client.player.getVehicle().getDeltaMovement().horizontalDistance());
			}
			if (t == 110 || t == 160) {
				photo(client, name + "_" + t);
			}
			return t > 210;
		}
		if (t > 0 && t % 20 == 0) {
			server.execute(() -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				for (var one : player.serverLevel().getEntitiesOfClass(com.lostworld.entity.Mosasaur.class, player.getBoundingBox().inflate(90))) {
					say("mosa t%d d %.1f y %.1f v %.2f action %s target %s boat %s hp %.0f", t, one.distanceTo(player), one.getY(), one.getDeltaMovement().length(), one.action(), one.getTarget() != null, player.isPassenger(), one.getHealth());
					actor = one;
					if (t == 500) {
						one.hurt(player.damageSources().playerAttack(player), one.getMaxHealth() * 0.6F);
					}
				}
			});
		}
		Dinosaur one = seen(client);
		if (one != null) {
			client.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, one.getBoundingBox().getCenter());
		}
		if (t > 100 && t % 50 == 0) {
			photo(client, name + "_" + t);
		}
		return t > 900;
	}

	/** Presses the attack button the way the mouse does. */
	private static final class ClientHelp {
		static void attack(Minecraft client) {
			net.minecraft.client.KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.Type.MOUSE.getOrCreate(0));
		}
	}
}
