package com.lostworld.shots;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import com.lostworld.LostWorld;
import com.lostworld.entity.Dinosaur;
import com.lostworld.world.Cavern;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** Sends every walking animal from place to place through the thickest wood and counts how long they hang on the trees. */
final class Grove {
	private static final class Walker {
		final Dinosaur dino;
		Vec3 goal;
		Vec3 mark;
		Vec3 last;
		int since;
		int hung;
		int longest;
		int arrived;
		int jumps;
		/** Ticks in which it really moved: chunks further off come alive a little later. */
		int lived;
		int age;

		Walker(Dinosaur dino) {
			this.dino = dino;
			mark = last = dino.position();
		}
	}

	static volatile boolean busy;
	private static final List<Walker> WALKERS = new ArrayList<>();
	private static boolean listening;
	/** A herd that only stands there, to see what it costs. */
	private static boolean resting;
	private static int left;
	private static int total;
	private static long spent;
	private static Random random;
	private static Cavern cavern;
	private static ServerLevel in;
	private static double cx;
	private static double cz;

	private Grove() {
	}

	static void run(ServerLevel level, ServerPlayer player, Cavern in, int seconds, int idle) {
		resting = idle >= 0;
		cavern = in;
		Grove.in = level;
		random = new Random(11);
		int best = -1;
		int seen = 0;
		for (int i = 0; i < 4000 && seen < 9; i++) {
			double a = random.nextDouble() * Math.PI * 2;
			double r = Math.sqrt(random.nextDouble()) * Cavern.RADIUS * 0.7;
			int x = (int) (in.centerX + Math.cos(a) * r);
			int z = (int) (in.centerZ + Math.sin(a) * r);
			if (!in.column(x, z).open() || in.column(x, z).zone != Cavern.Zone.JUNGLE) {
				continue;
			}
			seen++;
			int wood = 0;
			for (int dx = -40; dx <= 40; dx += 2) {
				for (int dz = -40; dz <= 40; dz += 2) {
					Cavern.Column c = in.column(x + dx, z + dz);
					wood += level.getBlockState(new BlockPos(x + dx, c.floor + 4, z + dz)).is(LostWorld.ANCIENT_WOOD) ? 1 : 0;
				}
			}
			if (wood > best) {
				best = wood;
				cx = x;
				cz = z;
			}
		}
		player.setGameMode(GameType.SPECTATOR);
		player.teleportTo(level, cx, in.column((int) cx, (int) cz).floor + 30, cz, 0, 60);
		for (Dinosaur old : level.getEntitiesOfClass(Dinosaur.class, player.getBoundingBox().inflate(130, 100, 130))) {
			old.discard();
		}
		WALKERS.clear();
		for (int x = -4; x <= 4; x++) {
			for (int z = -4; z <= 4; z++) {
				level.setChunkForced(((int) cx >> 4) + x, ((int) cz >> 4) + z, true);
			}
		}
		for (EntityType<? extends Dinosaur> kind : List.of(LostWorld.TYRANNOSAUR, LostWorld.TRICERATOPS, LostWorld.BRACHIOSAURUS, LostWorld.DIPLODOCUS, LostWorld.STEGOSAURUS, LostWorld.ANKYLOSAURUS, LostWorld.IGUANODON,
			LostWorld.BARYONYX, LostWorld.KENTROSAURUS, LostWorld.PACHYCEPHALOSAURUS, LostWorld.DILOPHOSAURUS, LostWorld.DAKOTARAPTOR)) {
			for (int n = 0; n < (resting ? idle / 12 : 2); n++) {
				Dinosaur one = kind.create(level);
				for (int tries = 0; tries < 400; tries++) {
					Vec3 spot = spot();
					one.moveTo(spot.x, spot.y, spot.z, random.nextFloat() * 360, 0);
					if (level.noCollision(one)) {
						break;
					}
				}
				one.removeAllGoals(goal -> true);
				one.setInvulnerable(true);
				level.addFreshEntity(one);
				WALKERS.add(new Walker(one));
			}
		}
		System.out.println("SHOT GROVE trees " + best + " at " + (int) cx + " " + (int) cz + ", animals " + WALKERS.size());
		left = total = seconds * 20;
		spent = 0;
		busy = true;
		if (!listening) {
			listening = true;
			long[] begun = new long[1];
			ServerTickEvents.START_SERVER_TICK.register(server -> begun[0] = System.nanoTime());
			ServerTickEvents.END_SERVER_TICK.register(server -> {
				if (busy) {
					// The first seconds belong to chunks that still arrive.
					spent += left < total - 300 ? System.nanoTime() - begun[0] : 0;
					tick();
				}
			});
		}
	}

	private static final java.util.Map<String, Integer> WHY = new java.util.TreeMap<>();
	private static final List<String> SAMPLES = new ArrayList<>();

	private static String why(Dinosaur dino) {
		net.minecraft.world.level.pathfinder.Path path = dino.getNavigation().getPath();
		if (path == null) {
			return "no path";
		}
		if (path.isDone()) {
			return path.canReach() ? "done" : "goal out of reach";
		}
		if (!dino.horizontalCollision) {
			return "path, free" + (dino.onGround() ? "" : ", in the air");
		}
		return "path, against " + against(dino);
	}

	/** What stands within a hand's breadth of the body. */
	private static String against(Dinosaur dino) {
		java.util.Set<String> kinds = new java.util.TreeSet<>();
		net.minecraft.world.phys.AABB box = dino.getBoundingBox().inflate(0.1, -0.05, 0.1);
		for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
			var state = dino.level().getBlockState(pos);
			if (!state.getCollisionShape(dino.level(), pos, net.minecraft.world.phys.shapes.CollisionContext.of(dino)).isEmpty()) {
				boolean low = pos.getY() < dino.getY() + 1.01;
				kinds.add((state.is(net.minecraft.tags.BlockTags.LOGS) ? "wood" : state.is(net.minecraft.tags.BlockTags.LEAVES) ? "leaves" : "rock") + (low ? " low" : " high"));
			}
		}
		return kinds.toString();
	}

	private static String sample(Dinosaur dino, String why) {
		var path = dino.getNavigation().getPath();
		return String.format(Locale.ROOT, "%s w%.1f at %.1f %.1f %.1f, %s, %s, node %s, speed %.3f, around %s", dino.getType().toShortString(), dino.getBbWidth(), dino.getX(), dino.getY(), dino.getZ(), why,
			path == null ? "-" : path.getNextNodeIndex() + "/" + path.getNodeCount(), path == null || path.isDone() ? "-" : path.getNextNodePos().toShortString(), dino.getDeltaMovement().horizontalDistance(), against(dino));
	}

	private static Vec3 spot() {
		for (int i = 0; i < 100; i++) {
			int x = (int) (cx + (random.nextDouble() - 0.5) * 90);
			int z = (int) (cz + (random.nextDouble() - 0.5) * 90);
			Cavern.Column c = cavern.column(x, z);
			if (c.open() && c.fluidLevel < c.floor) {
				return new Vec3(x + 0.5, c.floor + 1, z + 0.5);
			}
		}
		return new Vec3(cx, cavern.column((int) cx, (int) cz).floor + 1, cz);
	}

	private static void tick() {
		for (Walker w : WALKERS) {
			if (w.dino.tickCount == w.age) {
				continue;
			}
			w.age = w.dino.tickCount;
			w.lived++;
			Vec3 at = w.dino.position();
			if (at.distanceTo(w.last) > 4) {
				w.jumps++;
				w.mark = at;
				w.since = 0;
			}
			w.last = at;
			if (w.goal == null || at.subtract(w.goal).horizontalDistance() < w.dino.getBbWidth() / 2 + 3) {
				w.arrived += w.goal == null ? 0 : 1;
				w.goal = spot();
				w.mark = at;
				w.since = 0;
			}
			if (!resting && w.lived % 20 == 0 && !w.dino.getNavigation().isInProgress()) {
				w.dino.getNavigation().moveTo(w.goal.x, w.goal.y, w.goal.z, 1.1);
				if (!w.dino.getNavigation().isInProgress() && random.nextInt(4) == 0) {
					// Nowhere to go from here to there: another place.
					w.goal = spot();
				}
			} else if (!resting && w.dino.getNavigation().isDone() && w.dino.getNavigation().getPath() != null && !w.dino.getNavigation().getPath().canReach()) {
				w.goal = spot();
			}
			if (at.distanceTo(w.mark) > 2) {
				w.mark = at;
				w.since = 0;
			} else if (++w.since > 60) {
				w.hung++;
				String why = why(w.dino);
				WHY.merge(why, 1, Integer::sum);
				if (w.since == 100 && SAMPLES.size() < 40) {
					SAMPLES.add(sample(w.dino, why));
				}
				w.longest = Math.max(w.longest, w.since);
			}
		}
		if (--left <= 0) {
			busy = false;
			int hung = 0;
			int arrived = 0;
			int jumps = 0;
			int all = 0;
			ServerLevel level = in;
			for (int x = -4; x <= 4; x++) {
				for (int z = -4; z <= 4; z++) {
					level.setChunkForced(((int) cx >> 4) + x, ((int) cz >> 4) + z, false);
				}
			}
			for (Walker w : WALKERS) {
				if (!resting) System.out.println(String.format(Locale.ROOT, "SHOT GROVE %s w%.1f arrived %d, hung %.0f of %.0f s, longest %.0f s, jumped %d, at %s", w.dino.getType().toShortString(), w.dino.getBbWidth(), w.arrived, w.hung / 20.0, w.lived / 20.0, w.longest / 20.0, w.jumps, w.dino.blockPosition().toShortString()));
				hung += w.hung;
				arrived += w.arrived;
				jumps += w.jumps;
				all += w.lived;
				w.dino.discard();
			}
			WHY.forEach((why, ticks) -> System.out.println("SHOT GROVE WHY " + ticks / 20 + " s " + why));
			SAMPLES.forEach(line -> System.out.println("SHOT GROVE SAMPLE " + line));
			WHY.clear();
			SAMPLES.clear();
			System.out.println(String.format(Locale.ROOT, "SHOT GROVE TOTAL arrived %d, hung %.1f%% of the time, jumps %d, tick %.2f ms", arrived, 100.0 * hung / Math.max(1, all), jumps, spent / 1e6 / (total - 300)));
		}
	}
}
