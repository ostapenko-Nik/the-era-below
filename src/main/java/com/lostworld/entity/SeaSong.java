package com.lostworld.entity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

import com.lostworld.LostWorld;
import com.lostworld.Naturalist;
import com.lostworld.Sounds;
import com.lostworld.world.SeaGenerator;
import com.lostworld.world.SeaShape;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The song from the deep. Every few days plesiosaurs gather near somebody at sea and set out for their cove. They wait for whoever
 * follows and lead them there; whoever does not is left behind.
 */
public final class SeaSong {
	/** Ticks between two songs. */
	private static final int REST = 72000;
	private static final int GRID = 16;
	private static final int PATIENCE = 3600;
	private static final Map<ServerPlayer, SeaSong> ACTIVE = new HashMap<>();
	private static long next = -1;

	private final List<SeaBeast> singers = new ArrayList<>();
	private final List<Vec3> way;
	private final SeaShape.Place cove;
	/** Ticks spent on this leg with the follower close by. */
	private int slow;
	private int leg;
	private int waited;
	private boolean arrived;

	private SeaSong(List<Vec3> way, SeaShape.Place cove) {
		this.way = way;
		this.cove = cove;
	}

	public static void forget() {
		ACTIVE.clear();
		next = -1;
	}

	/** Called twice a second. */
	public static void tick(ServerLevel level) {
		ACTIVE.entrySet().removeIf(entry -> entry.getValue().over(level, entry.getKey()));
		long now = level.getGameTime();
		if (next < 0) {
			// The first one comes on the first or second day.
			next = now + 14000 + level.random.nextInt(16000);
		}
		if (now < next || level.players().isEmpty()) {
			return;
		}
		for (ServerPlayer player : level.players()) {
			if (!player.isSpectator() && !ACTIVE.containsKey(player) && start(level, player)) {
				next = now + REST + level.random.nextInt(REST / 2);
			}
		}
		if (now >= next) {
			// Nobody was at sea: soon again.
			next = now + 1200;
		}
	}

	/** Gathers the singers near a player. False where there is no water or no way. */
	public static boolean start(ServerLevel level, ServerPlayer player) {
		if (!(level.getChunkSource().getGenerator() instanceof SeaGenerator sea)) {
			return false;
		}
		SeaShape shape = sea.shape();
		SeaShape.Place cove = shape.cove(player.getX(), player.getZ());
		if (cove.to(player.getX(), player.getZ()) < 70) {
			return false;
		}
		Vec3 spot = null;
		for (int i = 0; i < 40 && spot == null; i++) {
			double a = level.random.nextDouble() * Math.PI * 2;
			double r = 22 + level.random.nextDouble() * 26;
			int x = Mth.floor(player.getX() + Math.cos(a) * r);
			int z = Mth.floor(player.getZ() + Math.sin(a) * r);
			if (deep(shape, x, z) && level.isPositionEntityTicking(new net.minecraft.core.BlockPos(x, 0, z))) {
				spot = new Vec3(x + 0.5, SeaShape.LEVEL - 5, z + 0.5);
			}
		}
		if (spot == null) {
			return false;
		}
		List<Vec3> way = way(shape, spot, cove);
		if (way == null) {
			return false;
		}
		SeaSong song = new SeaSong(way, cove);
		int count = 5 + level.random.nextInt(3);
		for (int i = 0; i < count * 3 && song.singers.size() < count; i++) {
			SeaBeast one = LostWorld.PLESIOSAUR.create(level);
			one.moveTo(spot.x + level.random.nextGaussian() * 5, spot.y + level.random.nextDouble() * 3 - 2, spot.z + level.random.nextGaussian() * 5, level.random.nextFloat() * 360, 0);
			if (level.noCollision(one, one.getBoundingBox()) && one.level().containsAnyLiquid(one.getBoundingBox())) {
				if (song.singers.isEmpty()) {
					one.crown();
				}
				one.lead(spot);
				level.addFreshEntity(one);
				song.singers.add(one);
			}
		}
		if (song.singers.isEmpty()) {
			return false;
		}
		ACTIVE.put(player, song);
		level.playSound(null, spot.x, spot.y, spot.z, Sounds.CHOIR, SoundSource.NEUTRAL, 6, 1);
		player.displayClientMessage(Component.translatable("gui.lostworld.song.begins"), true);
		return true;
	}

	private static boolean deep(SeaShape shape, int x, int z) {
		return shape.column(x, z).floor < SeaShape.LEVEL - 8;
	}

	/** True once there is nothing left to follow. */
	private boolean over(ServerLevel level, ServerPlayer player) {
		singers.removeIf(one -> !one.isAlive() || one.isRemoved());
		if (singers.isEmpty() || player.isRemoved() || player.level() != level) {
			singers.forEach(one -> one.lead(null));
			return true;
		}
		Vec3 middle = singers.getFirst().position();
		double behind = player.position().subtract(middle).horizontalDistance();
		if (arrived) {
			if (++waited > 400) {
				singers.forEach(one -> one.lead(null));
				return true;
			}
			return false;
		}
		Vec3 to = way.get(leg);
		boolean near = behind < 34;
		waited = near ? 0 : waited + 10;
		if (waited > PATIENCE) {
			player.displayClientMessage(Component.translatable("gui.lostworld.song.lost"), true);
			singers.forEach(one -> one.lead(null));
			return true;
		}
		slow = near ? slow + 10 : slow;
		boolean there = cove.to(middle.x, middle.z) < 21;
		// Caught on a rock: on to the next turn.
		if (near && (there || slow > 300 || middle.subtract(to).horizontalDistance() < (leg > way.size() - 6 ? 5 : 12))) {
			slow = 0;
			if (there || leg == way.size() - 1) {
				arrived = true;
				waited = 0;
				level.playSound(null, middle.x, middle.y, middle.z, Sounds.CHOIR, SoundSource.NEUTRAL, 6, 1.1F);
				player.displayClientMessage(Component.translatable("gui.lostworld.song.arrived"), true);
				Naturalist.award(player, "song", "done");
			} else {
				leg++;
				to = way.get(leg);
			}
		}
		if (arrived) {
			to = new Vec3(cove.x(), SeaShape.LEVEL - 5, cove.z());
		}
		// While they wait they circle where they are.
		for (int i = 0; i < singers.size(); i++) {
			double a = i * 2.4 + (near ? 0 : level.getGameTime() * 0.02);
			double r = arrived ? 14 : i == 0 && near ? 0 : near ? 5 : 9;
			Vec3 at = near || arrived ? to : middle;
			singers.get(i).lead(new Vec3(at.x + Math.cos(a) * r, SeaShape.LEVEL - 4 - i % 3, at.z + Math.sin(a) * r));
		}
		if (level.getGameTime() % 300 < 10) {
			level.playSound(null, middle.x, middle.y, middle.z, Sounds.PLESIOSAUR_SONG, SoundSource.NEUTRAL, 5, 0.9F + level.random.nextFloat() * 0.2F);
		}
		return false;
	}

	private record Node(int x, int z, double cost, double guess) {
	}

	/** A way through deep water on a coarse grid, straightened a little. Null if the cove cannot be reached. */
	private static List<Vec3> way(SeaShape shape, Vec3 from, SeaShape.Place cove) {
		int sx = Math.floorDiv(Mth.floor(from.x), GRID);
		int sz = Math.floorDiv(Mth.floor(from.z), GRID);
		double gate = shape.gate(cove);
		int gx = Math.floorDiv(Mth.floor(cove.x() + Math.cos(gate) * 56), GRID);
		int gz = Math.floorDiv(Mth.floor(cove.z() + Math.sin(gate) * 56), GRID);
		PriorityQueue<Node> open = new PriorityQueue<>(java.util.Comparator.comparingDouble(Node::guess));
		Map<Long, Long> before = new HashMap<>();
		Map<Long, Double> costs = new HashMap<>();
		Set<Long> done = new HashSet<>();
		open.add(new Node(sx, sz, 0, 0));
		costs.put(key(sx, sz), 0.0);
		Node end = null;
		while (!open.isEmpty() && done.size() < 9000) {
			Node node = open.poll();
			if (!done.add(key(node.x, node.z))) {
				continue;
			}
			if (Math.abs(node.x - gx) <= 1 && Math.abs(node.z - gz) <= 1) {
				end = node;
				break;
			}
			for (int i = 0; i < 8; i++) {
				int x = node.x + new int[] {1, -1, 0, 0, 1, 1, -1, -1}[i];
				int z = node.z + new int[] {0, 0, 1, -1, 1, -1, 1, -1}[i];
				double cost = node.cost + (i < 4 ? 1 : 1.42);
				if (done.contains(key(x, z)) || cost >= costs.getOrDefault(key(x, z), 1e9) || !free(shape, node.x, node.z, x, z)) {
					continue;
				}
				costs.put(key(x, z), cost);
				before.put(key(x, z), key(node.x, node.z));
				open.add(new Node(x, z, cost, cost + Math.hypot(x - gx, z - gz)));
			}
		}
		if (end == null) {
			return null;
		}
		List<Vec3> out = new ArrayList<>();
		for (Long at = key(end.x, end.z); at != null; at = before.get(at)) {
			out.add(new Vec3(middle((int) (at >> 32)), SeaShape.LEVEL - 5, middle((int) (long) at)));
		}
		java.util.Collections.reverse(out);
		// Through the gate and in.
		for (int r = 50; r > 12; r -= 9) {
			out.add(new Vec3(cove.x() + 0.5 + Math.cos(gate) * r, SeaShape.LEVEL - 5, cove.z() + 0.5 + Math.sin(gate) * r));
		}
		return out;
	}

	private static long key(int x, int z) {
		return (long) x << 32 | z & 0xFFFFFFFFL;
	}

	private static double middle(int cell) {
		return cell * GRID + GRID / 2.0;
	}

	private static boolean free(SeaShape shape, int x0, int z0, int x1, int z1) {
		for (double t = 0.2; t <= 1.01; t += 0.2) {
			if (!deep(shape, (int) Mth.lerp(t, middle(x0), middle(x1)), (int) Mth.lerp(t, middle(z0), middle(z1)))) {
				return false;
			}
		}
		return true;
	}
}
