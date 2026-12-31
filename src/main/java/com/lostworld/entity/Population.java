package com.lostworld.entity;

import java.util.List;
import java.util.Map;

import com.lostworld.Eras;
import com.lostworld.LostWorld;
import com.lostworld.world.Cavern;
import com.lostworld.world.Cavern.Column;
import com.lostworld.world.Cavern.Fluid;
import com.lostworld.world.CavernHost;
import com.lostworld.world.CavernLocator;
import com.lostworld.world.EraShape;
import com.lostworld.world.SeaGenerator;
import com.lostworld.world.SeaShape;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Keeps the lost world inhabited. The vanilla spawner counts persistent animals out and gives up under a roof, so hunted herds
 * never came back. Here every player has a quota of animals around them, and newcomers arrive out of sight.
 */
public final class Population {
	public static final int INTERVAL = 200;
	private static final double RANGE = 120;
	private static final int GROUND = 9;
	/** The barren zones feed fewer. */
	private static final int BARREN = 5;
	private static final int HUNTERS = 3;
	private static final int FLYERS = 3;
	private static final int MAMMOTHS = 4;
	private static final int POLAR = 6;
	/** Newcomers keep this far from everybody already there. */
	private static final double APART = 36;

	/** A kind of animal and how many arrive together. */
	private record Herd(EntityType<? extends Dinosaur> type, int weight, int min, int max) {
	}

	private static final List<Herd> GRAZERS = List.of(new Herd(LostWorld.BRACHIOSAURUS, 2, 1, 1), new Herd(LostWorld.DIPLODOCUS, 2, 1, 1), new Herd(LostWorld.TRICERATOPS, 4, 1, 2), new Herd(LostWorld.ANKYLOSAURUS, 3, 1, 1),
		new Herd(LostWorld.STEGOSAURUS, 4, 1, 2), new Herd(LostWorld.KENTROSAURUS, 3, 1, 2), new Herd(LostWorld.IGUANODON, 4, 2, 3), new Herd(LostWorld.PACHYCEPHALOSAURUS, 4, 2, 3), new Herd(LostWorld.ARCHAEOPTERYX, 4, 2, 3));
	private static final List<Herd> PREDATORS = List.of(new Herd(LostWorld.TYRANNOSAUR, 2, 1, 1), new Herd(LostWorld.BARYONYX, 3, 1, 1), new Herd(LostWorld.DILOPHOSAURUS, 3, 1, 2),
		new Herd(LostWorld.DAKOTARAPTOR, 3, 1, 2), new Herd(LostWorld.GUANLONG, 3, 1, 2), new Herd(LostWorld.TROODON, 3, 2, 2));

	/** Out after dark, in packs. */
	private static final List<Herd> NIGHT = List.of(new Herd(LostWorld.TROODON, 4, 3, 4), new Herd(LostWorld.DAKOTARAPTOR, 3, 2, 2), new Herd(LostWorld.GUANLONG, 2, 1, 2));

	/** Those that live between the lava and in the chasm. */
	private static final List<Herd> SCORCHED = List.of(new Herd(LostWorld.TROODON, 4, 2, 2), new Herd(LostWorld.DILOPHOSAURUS, 4, 1, 2), new Herd(LostWorld.GUANLONG, 3, 1, 1), new Herd(LostWorld.TYRANNOSAUR, 1, 1, 1));
	private static final List<Herd> CHASM = List.of(new Herd(LostWorld.ARCHAEOPTERYX, 5, 2, 3), new Herd(LostWorld.TROODON, 3, 1, 2), new Herd(LostWorld.GUANLONG, 2, 1, 1));

	private Population() {
	}

	public static void tick(ServerLevel level) {
		if (!(level.getChunkSource().getGenerator().getBiomeSource() instanceof CavernHost host) || host.lostworld$getLocator() == null) {
			return;
		}
		for (ServerPlayer player : level.players()) {
			if (!player.isSpectator()) {
				around(level, player, host.lostworld$getLocator());
			}
		}
	}

	private static void around(ServerLevel level, ServerPlayer player, CavernLocator locator) {
		boolean above = level.getBiome(player.blockPosition()).is(LostWorld.ANCIENT_GLACIER);
		if (!above && !level.getBiome(player.blockPosition()).is(LostWorld.CAVERN)) {
			return;
		}
		Cavern cavern = locator.near(player.getBlockX(), player.getBlockZ(), 0);
		if (cavern == null) {
			return;
		}
		int ground = 0;
		int hunters = 0;
		int mammoths = 0;
		// Flyers cover ground quickly: count them as far as chunks are loaded, or new ones would keep coming.
		List<Pteranodon> sky = level.getEntitiesOfClass(Pteranodon.class, player.getBoundingBox().inflate(RANGE * 3, 300, RANGE * 3), one -> one.isAlive() && one.ownerId() == null && one.getType() == LostWorld.PTERANODON);
		int flyers = sky.size();
		// They turn back to where the players are, so on a long walk a flock would gather overhead.
		if (flyers > FLYERS + 1) {
			sky.stream().filter(one -> !one.hooked() && one.distanceToSqr(player) > 50 * 50 && !seen(level, player, one.getBoundingBox())).findFirst().ifPresent(Dinosaur::discard);
		}
		for (Dinosaur one : level.getEntitiesOfClass(Dinosaur.class, player.getBoundingBox().inflate(RANGE, 200, RANGE), one -> one.isAlive() && !one.frozen() && one.ownerId() == null && !(one instanceof Boss))) {
			if (one instanceof Winged) {
				continue;
			}
			if (one.getType() == LostWorld.MAMMOTH) {
				mammoths++;
			} else {
				ground++;
				hunters += one instanceof Hunter ? 1 : 0;
			}
		}
		RandomSource random = level.random;
		BlockPos vale = above ? null : com.lostworld.world.Fate.vale(level, cavern);
		if (vale != null && vale.distToCenterSqr(player.getX(), vale.getY(), player.getZ()) < 110 * 110) {
			vale(level, player, vale);
		}
		if (above) {
			if (com.lostworld.world.Fate.at(level, cavern) == com.lostworld.world.Fate.KEPT && random.nextInt(4) == 0 && ground < POLAR) {
				// The ice stays, and with it those who are at home on it.
				arrive(level, player, cavern, hunters == 0 ? new Herd(LostWorld.CRYOLOPHOSAURUS, 1, 1, 1) : new Herd(LostWorld.LEAELLYNASAURA, 1, 3, 5), true);
			}
			if (mammoths < MAMMOTHS) {
				arrive(level, player, cavern, new Herd(LostWorld.MAMMOTH, 1, 2, 3), true);
			}
			return;
		}
		// How the herds fare decides how many come back.
		com.lostworld.world.Season.State wild = com.lostworld.world.Season.of(level, cavern);
		boolean winter = wild.event == com.lostworld.world.Season.Event.ASH_WINTER;
		int most = Math.round(GROUND * Mth.clamp(wild.prey / 100, 0.25F, 1.4F) * (winter ? 0.6F : 1));
		int night = level.isNight() ? 2 : 0;
		int teeth = Math.round((HUNTERS + night) * Mth.clamp(wild.hunters / 100, 0.1F, 1));
		if (wild.prey < 20) {
			// Nothing left to hunt: they go elsewhere.
			teeth = Math.min(teeth, 1);
		}
		// Not at once: an empty valley fills up again over a few minutes.
		if (random.nextInt(5) > 1) {
			return;
		}
		if (flyers < FLYERS) {
			arrive(level, player, cavern, new Herd(LostWorld.PTERANODON, 1, 1, 1), false);
		}
		if (random.nextInt(3) == 0) {
			tier(level, player, cavern);
		}
		Cavern.Zone zone = cavern.column(player.getBlockX(), player.getBlockZ()).zone;
		boolean scorched = zone == Cavern.Zone.ASH || zone == Cavern.Zone.LAVA;
		if (scorched || zone == Cavern.Zone.CHASM) {
			if (ground < BARREN) {
				arrive(level, player, cavern, pick(scorched ? SCORCHED : CHASM, random), false);
			}
		} else if (hunters < teeth && random.nextInt(night > 0 ? 2 : 3) == 0) {
			arrive(level, player, cavern, pick(night > 0 && random.nextInt(3) > 0 ? NIGHT : PREDATORS, random), false);
		} else if (ground - hunters < most - teeth) {
			arrive(level, player, cavern, pick(GRAZERS, random), false);
		}
	}

	/** The air between the islands: one great flyer in sight, and a flock where somebody has come up. */
	private static void tier(ServerLevel level, ServerPlayer player, Cavern cavern) {
		AABB air = player.getBoundingBox().inflate(RANGE * 1.4, 300, RANGE * 1.4);
		if (level.getEntitiesOfClass(Quetzalcoatlus.class, air, one -> one.isAlive() && one.ownerId() == null).isEmpty()) {
			arrive(level, player, cavern, new Herd(com.lostworld.Sky.QUETZALCOATLUS, 1, 1, 1), false);
		}
		boolean high = player.getVehicle() instanceof Winged || player.getY() > cavern.column(player.getBlockX(), player.getBlockZ()).floor + 26;
		int flock = level.getEntitiesOfClass(Dimorphodon.class, air, one -> one.isAlive() && one.ownerId() == null).size();
		if (flock == 0 || high && flock < 5) {
			arrive(level, player, cavern, new Herd(com.lostworld.Sky.DIMORPHODON, 1, high ? 4 : 3, high ? 6 : 4), false);
		}
	}

	/** The hushed sea: schools and a few plesiosaurs in the water, harkers in the thicket. */
	public static void sea(ServerLevel level) {
		if (!(level.getChunkSource().getGenerator() instanceof SeaGenerator sea)) {
			return;
		}
		RandomSource random = level.random;
		boolean calm = level.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL;
		for (ServerPlayer player : level.players()) {
			if (player.isSpectator()) {
				continue;
			}
			Map<EntityType<?>, Integer> around = new java.util.HashMap<>();
			int fish = 0;
			int swimmers = 0;
			int harkers = 0;
			for (Dinosaur one : level.getEntitiesOfClass(Dinosaur.class, player.getBoundingBox().inflate(110, 90, 110), one -> one.isAlive() && one.ownerId() == null)) {
				around.merge(one.getType(), 1, Integer::sum);
				fish += one.getType() == LostWorld.ICHTHYOSAUR ? 1 : 0;
				swimmers += one.getType() == LostWorld.PLESIOSAUR ? 1 : 0;
				harkers += one instanceof Harker ? 1 : 0;
			}
			if (fish < 8) {
				settle(level, player, sea.shape(), LostWorld.ICHTHYOSAUR, 4 + random.nextInt(3));
			}
			if (swimmers < 4) {
				settle(level, player, sea.shape(), LostWorld.PLESIOSAUR, 1 + random.nextInt(2));
			}
			if (harkers < 4 && !calm) {
				settle(level, player, sea.shape(), LostWorld.HARKER, 1);
			}
			if (around.getOrDefault(LostWorld.AMMONITE, 0) < 8) {
				settle(level, player, sea.shape(), LostWorld.AMMONITE, 2 + random.nextInt(3));
			}
			if (around.getOrDefault(LostWorld.TRILOBITE, 0) < 10) {
				settle(level, player, sea.shape(), LostWorld.TRILOBITE, 2 + random.nextInt(4));
			}
			if (around.getOrDefault(LostWorld.ARCHELON, 0) < 2 && random.nextInt(3) == 0) {
				settle(level, player, sea.shape(), LostWorld.ARCHELON, 1);
			}
			if (around.getOrDefault(LostWorld.DUNKLEOSTEUS, 0) < 2 && !calm && random.nextInt(3) == 0) {
				settle(level, player, sea.shape(), LostWorld.DUNKLEOSTEUS, 1);
			}
			if (around.getOrDefault(LostWorld.GIANT_SQUID, 0) < 1 && !calm && random.nextInt(4) == 0) {
				settle(level, player, sea.shape(), LostWorld.GIANT_SQUID, 1);
			}
			reefFish(level, player, sea.shape());
		}
	}

	/** The waters below the Abyss. */
	public static void deep(ServerLevel level, com.lostworld.world.DeepShape shape) {
		RandomSource random = level.random;
		boolean calm = level.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL;
		for (ServerPlayer player : level.players()) {
			if (player.isSpectator()) {
				continue;
			}
			Map<EntityType<?>, Integer> around = new java.util.HashMap<>();
			for (Dinosaur one : level.getEntitiesOfClass(Dinosaur.class, player.getBoundingBox().inflate(110, 90, 110), one -> one.isAlive() && one.ownerId() == null)) {
				around.merge(one.getType(), 1, Integer::sum);
			}
			if (around.getOrDefault(com.lostworld.Deep.ANOMALOCARIS, 0) < 10) {
				sink(level, player, shape, com.lostworld.Deep.ANOMALOCARIS, 3 + random.nextInt(4));
			}
			if (around.getOrDefault(com.lostworld.Deep.BASILOSAURUS, 0) < 2 && random.nextInt(2) == 0) {
				sink(level, player, shape, com.lostworld.Deep.BASILOSAURUS, 1);
			}
			if (around.getOrDefault(LostWorld.AMMONITE, 0) < 5) {
				sink(level, player, shape, LostWorld.AMMONITE, 2);
			}
			if (around.getOrDefault(com.lostworld.Deep.HELICOPRION, 0) < 2 && !calm && random.nextInt(2) == 0) {
				sink(level, player, shape, com.lostworld.Deep.HELICOPRION, 1);
			}
			if (around.getOrDefault(LostWorld.GIANT_SQUID, 0) < 1 && !calm && random.nextInt(5) == 0) {
				sink(level, player, shape, LostWorld.GIANT_SQUID, 1);
			}
		}
	}

	private static void sink(ServerLevel level, ServerPlayer player, com.lostworld.world.DeepShape shape, EntityType<? extends Dinosaur> type, int count) {
		RandomSource random = level.random;
		for (int attempt = 0; attempt < 20; attempt++) {
			double a = random.nextDouble() * Math.PI * 2;
			double r = 36 + random.nextDouble() * 56;
			int x = Mth.floor(player.getX() + Math.cos(a) * r);
			int z = Mth.floor(player.getZ() + Math.sin(a) * r);
			com.lostworld.world.DeepShape.Column c = shape.column(x, z);
			int top = Math.min(c.ceil, com.lostworld.world.DeepShape.LEVEL);
			boolean room = top - c.floor > (type == LostWorld.GIANT_SQUID ? 40 : 12) && c.vault > com.lostworld.world.DeepShape.VAULT_RADIUS + 10
				&& (type != com.lostworld.Deep.HELICOPRION || c.hollow == null || c.hollow.kind() != 0 || c.dome > 70) && (type != LostWorld.GIANT_SQUID || c.land == com.lostworld.world.DeepShape.Land.GRAVES);
			if (!room || !level.isPositionEntityTicking(new BlockPos(x, 0, z))) {
				continue;
			}
			int placed = 0;
			for (int k = 0; k < count * 2 && placed < count; k++) {
				Dinosaur one = type.create(level);
				if (one == null) {
					return;
				}
				double y = type == LostWorld.AMMONITE ? c.floor + 2 + random.nextDouble() * 4 : c.floor + 4 + random.nextDouble() * (top - c.floor - 9);
				one.moveTo(x + 0.5 + (k == 0 ? 0 : random.nextGaussian() * 4), y, z + 0.5 + (k == 0 ? 0 : random.nextGaussian() * 4), random.nextFloat() * 360, 0);
				if (level.noCollision(one, one.getBoundingBox()) && level.containsAnyLiquid(one.getBoundingBox()) && !seen(level, player, one.getBoundingBox())) {
					one.finalizeSpawn(level, level.getCurrentDifficultyAt(one.blockPosition()), MobSpawnType.NATURAL, null);
					one.rollAlpha();
					level.addFreshEntity(one);
					placed++;
				}
			}
			if (placed > 0) {
				return;
			}
		}
	}

	/** Schools of small fish over the corals. */
	private static void reefFish(ServerLevel level, ServerPlayer player, SeaShape shape) {
		RandomSource random = level.random;
		if (level.getEntitiesOfClass(net.minecraft.world.entity.animal.TropicalFish.class, player.getBoundingBox().inflate(48, 30, 48)).size() > 18) {
			return;
		}
		for (int attempt = 0; attempt < 12; attempt++) {
			double a = random.nextDouble() * Math.PI * 2;
			double r = 14 + random.nextDouble() * 26;
			int x = Mth.floor(player.getX() + Math.cos(a) * r);
			int z = Mth.floor(player.getZ() + Math.sin(a) * r);
			SeaShape.Column c = shape.column(x, z);
			if (c.land != SeaShape.Land.REEF || c.floor > SeaShape.LEVEL - 4 || !level.isPositionEntityTicking(new BlockPos(x, 0, z))) {
				continue;
			}
			net.minecraft.world.entity.SpawnGroupData school = null;
			for (int k = 0; k < 7; k++) {
				var one = EntityType.TROPICAL_FISH.create(level);
				one.moveTo(x + 0.5 + random.nextGaussian(), SeaShape.LEVEL - 2 - random.nextDouble() * (SeaShape.LEVEL - c.floor - 3), z + 0.5 + random.nextGaussian(), random.nextFloat() * 360, 0);
				if (level.noCollision(one, one.getBoundingBox())) {
					school = one.finalizeSpawn(level, level.getCurrentDifficultyAt(one.blockPosition()), MobSpawnType.NATURAL, school);
					level.addFreshEntity(one);
				}
			}
			return;
		}
	}

	/** Where in the sea each kind is at home. */
	private static boolean home(EntityType<?> type, SeaShape.Column c) {
		int depth = SeaShape.LEVEL - c.floor;
		if (type == LostWorld.HARKER) {
			return c.land == SeaShape.Land.THICKET;
		}
		if (type == LostWorld.TRILOBITE) {
			return depth > 3 && c.land != SeaShape.Land.ABYSS && c.city > 20;
		}
		if (type == LostWorld.AMMONITE) {
			return depth > 5;
		}
		if (type == LostWorld.GIANT_SQUID) {
			// The Abyss, and now and then the waters of its old enemy.
			return c.land == SeaShape.Land.ABYSS && depth > 60 || c.nest > SeaShape.NEST_RADIUS && c.nest < SeaShape.NEST_RADIUS + 25 && depth > 38;
		}
		boolean clear = depth > 9 && c.nest > SeaShape.NEST_RADIUS + 20;
		return type == LostWorld.DUNKLEOSTEUS ? clear && depth > 18 && c.land != SeaShape.Land.REEF : clear;
	}

	private static void settle(ServerLevel level, ServerPlayer player, SeaShape shape, EntityType<? extends Dinosaur> type, int count) {
		RandomSource random = level.random;
		boolean swims = type != LostWorld.HARKER;
		for (int attempt = 0; attempt < 20; attempt++) {
			double a = random.nextDouble() * Math.PI * 2;
			double r = 34 + random.nextDouble() * 60;
			int x = Mth.floor(player.getX() + Math.cos(a) * r);
			int z = Mth.floor(player.getZ() + Math.sin(a) * r);
			SeaShape.Column c = shape.column(x, z);
			if (!level.isPositionEntityTicking(new BlockPos(x, 0, z)) || !home(type, c)) {
				continue;
			}
			int placed = 0;
			for (int k = 0; k < count * 2 && placed < count; k++) {
				Dinosaur one = type.create(level);
				if (one == null) {
					return;
				}
				double y = type == LostWorld.TRILOBITE ? c.floor + 1.1 : type == LostWorld.AMMONITE ? c.floor + 2 + random.nextDouble() * 3 : type == LostWorld.GIANT_SQUID ? c.floor + 12 : swims ? c.floor + 4 + random.nextDouble() * (SeaShape.LEVEL - c.floor - 7) : c.floor + 1;
				one.moveTo(x + 0.5 + (k == 0 ? 0 : random.nextGaussian() * 4), y, z + 0.5 + (k == 0 ? 0 : random.nextGaussian() * 4), random.nextFloat() * 360, 0);
				if (level.noCollision(one, one.getBoundingBox()) && (!swims || level.containsAnyLiquid(one.getBoundingBox())) && !seen(level, player, one.getBoundingBox())) {
					one.finalizeSpawn(level, level.getCurrentDifficultyAt(one.blockPosition()), MobSpawnType.NATURAL, null);
					one.rollAlpha();
					level.addFreshEntity(one);
					placed++;
				}
			}
			if (placed > 0) {
				return;
			}
		}
	}

	private static final List<Herd> COLD = List.of(new Herd(LostWorld.MAMMOTH, 3, 2, 3), new Herd(Eras.WOOLLY_RHINO, 4, 1, 2), new Herd(Eras.GIANT_SLOTH, 3, 1, 2));
	private static final List<Herd> FANGS = List.of(new Herd(Eras.SMILODON, 4, 1, 2), new Herd(Eras.CAVE_LION, 2, 1, 2));

	/** The caverns of other ages. */
	public static void eras(ServerLevel level, EraShape shape) {
		RandomSource random = level.random;
		for (ServerPlayer player : level.players()) {
			EraShape.Column here = shape.column(player.getBlockX(), player.getBlockZ());
			if (player.isSpectator() || here.d > 1.15) {
				continue;
			}
			int grazers = 0;
			int hunters = 0;
			int flyers = 0;
			for (Dinosaur one : level.getEntitiesOfClass(Dinosaur.class, player.getBoundingBox().inflate(150, 90, 150), one -> one.isAlive() && one.ownerId() == null)) {
				grazers += one instanceof Grazer ? 1 : 0;
				hunters += one instanceof Hunter ? 1 : 0;
				flyers += one instanceof Meganeura ? 1 : 0;
			}
			if (here.ice) {
				if (grazers < 9) {
					arrive(level, player, shape, here.hall, pick(COLD, random));
				}
				if (hunters < 6 && random.nextInt(3) == 0) {
					arrive(level, player, shape, here.hall, pick(FANGS, random));
				}
			} else {
				if (grazers < 6) {
					arrive(level, player, shape, here.hall, new Herd(Eras.ARTHROPLEURA, 1, 1, 2));
				}
				if (flyers < 9) {
					arrive(level, player, shape, here.hall, new Herd(Eras.MEGANEURA, 1, 2, 4));
				}
			}
		}
	}

	private static void arrive(ServerLevel level, ServerPlayer player, EraShape shape, EraShape.Hall hall, Herd herd) {
		RandomSource random = level.random;
		int left = Mth.nextInt(random, herd.min(), herd.max());
		for (int attempt = 0; attempt < 24 && left > 0; attempt++) {
			double a = random.nextDouble() * Math.PI * 2;
			double r = 26 + random.nextDouble() * 80;
			for (int k = 0; k < 6 && left > 0; k++) {
				int x = Mth.floor(player.getX() + Math.cos(a) * r + (k == 0 ? 0 : random.nextGaussian() * 6));
				int z = Mth.floor(player.getZ() + Math.sin(a) * r + (k == 0 ? 0 : random.nextGaussian() * 6));
				EraShape.Column c = shape.column(x, z);
				boolean flies = herd.type() == Eras.MEGANEURA;
				if (c.hall != hall || c.d > 0.86 || c.glacier > 0 || !flies && c.floor < hall.level() || hall.den.to(x, z) < 16 || !level.isPositionEntityTicking(new BlockPos(x, 0, z))) {
					break;
				}
				Dinosaur one = herd.type().create(level);
				for (int lift = 0; lift < 4 && one != null; lift++) {
					one.moveTo(x + 0.5, Math.max(c.floor, hall.level()) + 1 + lift + (flies ? 3 : 0), z + 0.5, random.nextFloat() * 360, 0);
					if (level.noCollision(one, one.getBoundingBox()) && !level.containsAnyLiquid(one.getBoundingBox())) {
						if (!seen(level, player, one.getBoundingBox())) {
							one.finalizeSpawn(level, level.getCurrentDifficultyAt(one.blockPosition()), MobSpawnType.NATURAL, null);
							one.rollAlpha();
							level.addFreshEntity(one);
							left--;
						}
						break;
					}
				}
			}
		}
	}

	private static Herd pick(List<Herd> herds, RandomSource random) {
		int roll = random.nextInt(herds.stream().mapToInt(Herd::weight).sum());
		for (Herd herd : herds) {
			roll -= herd.weight();
			if (roll < 0) {
				return herd;
			}
		}
		return herds.getFirst();
	}

	/** Around the lake and on the terraces of a melted vale. */
	private static void vale(ServerLevel level, ServerPlayer player, BlockPos middle) {
		RandomSource random = level.random;
		List<Dinosaur> there = level.getEntitiesOfClass(Dinosaur.class, new AABB(middle).inflate(64, 90, 64), one -> one.isAlive() && one.ownerId() == null);
		long hunters = there.stream().filter(one -> one.getType() == LostWorld.CRYOLOPHOSAURUS).count();
		long small = there.stream().filter(one -> one.getType() == LostWorld.LEAELLYNASAURA).count();
		EntityType<? extends Dinosaur> type = small < 8 ? LostWorld.LEAELLYNASAURA : hunters < 2 ? LostWorld.CRYOLOPHOSAURUS : null;
		if (type == null || random.nextInt(3) > 0) {
			return;
		}
		double a = random.nextDouble() * Math.PI * 2;
		boolean high = type == LostWorld.LEAELLYNASAURA && random.nextInt(3) == 0;
		double r = high ? 26 + random.nextDouble() * 18 : 22 + random.nextDouble() * 16;
		for (int k = 0; k < (type == LostWorld.LEAELLYNASAURA ? 4 : 1); k++) {
			int x = Mth.floor(middle.getX() + Math.cos(a) * r + random.nextGaussian() * 2);
			int z = Mth.floor(middle.getZ() + Math.sin(a) * r + random.nextGaussian() * 2);
			if (!level.isPositionEntityTicking(new BlockPos(x, 0, z))) {
				continue;
			}
			int y = high ? level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) : middle.getY() - 1;
			Dinosaur animal = type.create(level);
			for (int lift = 0; animal != null && lift < 8; lift++) {
				animal.moveTo(x + 0.5, y + lift, z + 0.5, random.nextFloat() * 360, 0);
				if (level.noCollision(animal) && !level.containsAnyLiquid(animal.getBoundingBox())) {
					if (!seen(level, player, animal.getBoundingBox())) {
						animal.finalizeSpawn(level, level.getCurrentDifficultyAt(animal.blockPosition()), MobSpawnType.NATURAL, null);
						animal.rollAlpha();
						level.addFreshEntity(animal);
					}
					break;
				}
			}
		}
	}

	private static void arrive(ServerLevel level, ServerPlayer player, Cavern cavern, Herd herd, boolean glacier) {
		RandomSource random = level.random;
		int left = Mth.nextInt(random, herd.min(), herd.max());
		for (int attempt = 0; attempt < 14; attempt++) {
			double a = random.nextDouble() * Math.PI * 2;
			double r = 44 + random.nextDouble() * 66;
			double x = player.getX() + Math.cos(a) * r;
			double z = player.getZ() + Math.sin(a) * r;
			if (!level.getEntitiesOfClass(Dinosaur.class, new AABB(x, player.getY(), z, x, player.getY(), z).inflate(APART, 120, APART), Dinosaur::isAlive).isEmpty()) {
				continue;
			}
			for (int k = 0; k < 8 && left > 0; k++) {
				if (place(level, player, cavern, herd.type(), Mth.floor(x + (k == 0 ? 0 : random.nextGaussian() * 9)), Mth.floor(z + (k == 0 ? 0 : random.nextGaussian() * 9)), glacier)) {
					left--;
				} else if (k == 0) {
					break;
				}
			}
			if (left <= 0) {
				return;
			}
		}
	}

	private static boolean place(ServerLevel level, ServerPlayer player, Cavern cavern, EntityType<? extends Dinosaur> type, int x, int z, boolean glacier) {
		if (!level.isPositionEntityTicking(new BlockPos(x, 0, z))) {
			return false;
		}
		Column c = cavern.column(x, z);
		boolean flies = type == LostWorld.PTERANODON || type == com.lostworld.Sky.QUETZALCOATLUS || type == com.lostworld.Sky.DIMORPHODON;
		int y;
		if (glacier) {
			if (c.d > 0.85 || cavern.peak(x, z) > 1) {
				return false;
			}
			y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
		} else if (flies) {
			if (!c.open() || c.d > 0.85 || c.ceil - c.floor < 46) {
				return false;
			}
			y = c.floor + 26 + level.random.nextInt(c.ceil - c.floor - 38);
		} else {
			boolean land = switch (c.zone) {
				case JUNGLE, NEST, PLATES, RIVER, LAKE -> true;
				case ASH -> SCORCHED.stream().anyMatch(herd -> herd.type() == type);
				// Above the gas.
				case CHASM -> c.floor > Cavern.GAS_LEVEL + 1 && CHASM.stream().anyMatch(herd -> herd.type() == type);
				default -> false;
			};
			if (!c.open() || c.d > 0.88 || !land || c.fluid != Fluid.NONE) {
				return false;
			}
			y = c.floor + 1;
		}
		Dinosaur animal = type.create(level);
		if (animal == null) {
			return false;
		}
		for (int lift = 0; lift < 4; lift++) {
			animal.moveTo(x + 0.5, y + lift, z + 0.5, level.random.nextFloat() * 360, 0);
			AABB box = animal.getBoundingBox();
			if (level.noCollision(animal, box) && !level.containsAnyLiquid(box)) {
				if (seen(level, player, box)) {
					return false;
				}
				animal.finalizeSpawn(level, level.getCurrentDifficultyAt(animal.blockPosition()), MobSpawnType.NATURAL, null);
				animal.rollAlpha();
				return level.addFreshEntity(animal);
			}
		}
		return false;
	}

	/** Whether any player nearby would watch it pop into existence. */
	private static boolean seen(Level level, ServerPlayer player, AABB box) {
		for (Vec3 point : new Vec3[] {box.getCenter(), new Vec3(box.getCenter().x, box.maxY, box.getCenter().z)}) {
			Vec3 way = point.subtract(player.getEyePosition());
			if (way.normalize().dot(player.getLookAngle()) > 0.45
				&& level.clip(new ClipContext(player.getEyePosition(), point, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS) {
				return true;
			}
		}
		return false;
	}
}
