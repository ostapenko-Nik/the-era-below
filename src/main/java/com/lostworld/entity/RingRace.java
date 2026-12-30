package com.lostworld.entity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import com.lostworld.Homestead;
import com.lostworld.Sky;
import com.lostworld.world.Cavern;
import com.lostworld.world.Season;
import com.lostworld.world.SkyShape;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A race against the clock through rings of wind, from the bell around the islands and back. */
public final class RingRace {
	private static final int RINGS = 10;
	private static final int LIMIT = 20 * 180;
	/** Blocks a second that earn gold, silver and bronze. */
	private static final double[] PACES = {17, 11, 6};
	private static final Map<UUID, RingRace> RACES = new HashMap<>();

	private final ServerLevel level;
	private final BlockPos bell;
	private final List<Vec3> course;
	private final double length;
	private final WindRing[] shown = new WindRing[2];
	private int next;
	private int time;
	/** The clock starts at the first ring. */
	private boolean running;
	private Vec3 last;

	private RingRace(ServerLevel level, BlockPos bell, List<Vec3> course, Vec3 start) {
		this.level = level;
		this.bell = bell;
		this.course = course;
		this.last = start;
		double sum = 0;
		for (int i = 1; i < course.size(); i++) {
			sum += course.get(i).distanceTo(course.get(i - 1));
		}
		this.length = sum;
	}

	public static void forget() {
		RACES.clear();
	}

	/** Somebody has rung the bell. Ringing it again calls the race off. */
	public static void ring(ServerPlayer player, BlockPos bell) {
		ServerLevel level = player.serverLevel();
		RingRace old = RACES.remove(player.getUUID());
		if (old != null) {
			old.clear();
			say(player, "off");
			return;
		}
		List<Vec3> course = plan(level, bell);
		if (course.size() < 5) {
			say(player, "nowhere");
			return;
		}
		RingRace race = new RingRace(level, bell, course, player.position());
		RACES.put(player.getUUID(), race);
		race.show();
		player.displayClientMessage(Component.translatable("gui.lostworld.race.begins", course.size(), clock(race.par(0))), false);
		Integer best = Records.of(level).best.get(key(player, bell));
		if (best != null) {
			player.displayClientMessage(Component.translatable("gui.lostworld.race.best", clock(best)).withStyle(ChatFormatting.GRAY), false);
		}
	}

	private static void say(ServerPlayer player, String key) {
		player.displayClientMessage(Component.translatable("gui.lostworld.race." + key), true);
	}

	/** Around the island of the bell, up and down, always through open air. */
	static List<Vec3> plan(ServerLevel level, BlockPos bell) {
		Cavern cavern = Season.cavern(level, bell.getX(), bell.getZ());
		SkyShape.Isle isle = cavern == null ? null : SkyShape.of(cavern).first(SkyShape.Kind.BELL);
		double wide = isle != null && isle.to(bell.getX(), bell.getZ()) < 40 ? isle.radius + 30 : 45;
		long seed = bell.asLong() * 31 + (cavern == null ? 0 : cavern.seed);
		double turn = Math.floorMod(seed, 628) / 100.0;
		List<Vec3> out = new ArrayList<>();
		for (int k = 0; k < RINGS; k++) {
			double a = turn + k * Math.PI * 2 / RINGS;
			for (int attempt = 0; attempt < 15; attempt++) {
				double r = wide + 17 * Math.sin(k * 1.9 + turn) + attempt / 5 * -9;
				double up = 1 + 9 * Math.sin(k * 1.3 + turn * 2) + (attempt % 5 + 1) / 2 * (attempt % 2 == 0 ? 7 : -7);
				Vec3 at = new Vec3(bell.getX() + 0.5 + Math.cos(a) * r, bell.getY() + up, bell.getZ() + 0.5 + Math.sin(a) * r);
				if (free(level, at)) {
					out.add(at);
					break;
				}
			}
		}
		// Home through a ring above the bell.
		Vec3 home = Vec3.atCenterOf(bell).add(0, 10, 0);
		if (free(level, home)) {
			out.add(home);
		}
		return out;
	}

	private static boolean free(ServerLevel level, Vec3 at) {
		// On a server the land around a player who has just come may not be there yet.
		for (int i = 0; i < 4; i++) {
			level.getChunk((int) Math.floor(at.x + (i % 2 == 0 ? -5 : 5)) >> 4, (int) Math.floor(at.z + (i < 2 ? -5 : 5)) >> 4);
		}
		return level.noBlockCollision(null, new AABB(at, at).inflate(4.6, 4.8, 4.6)) && !level.containsAnyLiquid(new AABB(at, at).inflate(4.6));
	}

	/** Ticks one may take for gold, silver or bronze. */
	private int par(int medal) {
		return (int) (length / PACES[medal] * 20);
	}

	private void show() {
		for (int i = 0; i < 2; i++) {
			if (next + i >= course.size()) {
				shown[i] = null;
				continue;
			}
			WindRing ring = i == 0 && shown[1] != null ? shown[1] : Sky.WIND_RING.create(level);
			if (ring == null) {
				continue;
			}
			Vec3 at = course.get(next + i);
			Vec3 from = next + i > 0 ? course.get(next + i - 1) : last;
			Vec3 to = next + i + 1 < course.size() ? course.get(next + i + 1) : at.add(at.subtract(from));
			Vec3 way = to.subtract(from);
			ring.setNext(i == 0);
			if (level.getEntity(ring.getId()) != ring) {
				ring.moveTo(at.x, at.y, at.z, (float) Math.toDegrees(Math.atan2(way.z, way.x)) - 90, 0);
				level.addFreshEntity(ring);
			}
			shown[i] = ring;
		}
	}

	private void clear() {
		for (WindRing ring : shown) {
			if (ring != null) {
				ring.discard();
			}
		}
	}

	public static void tick(MinecraftServer server) {
		RACES.entrySet().removeIf(entry -> {
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			RingRace race = entry.getValue();
			if (player == null || !player.isAlive() || player.serverLevel() != race.level || !race.step(player)) {
				race.clear();
				return true;
			}
			return false;
		});
	}

	/** False when it is over. */
	private boolean step(ServerPlayer player) {
		Vec3 now = player.getRootVehicle().position().add(0, 1, 0);
		time++;
		if (time > LIMIT || player.distanceToSqr(bell.getCenter()) > 320 * 320) {
			say(player, "late");
			return false;
		}
		if (player.getAbilities().flying) {
			say(player, "wings");
			return false;
		}
		Vec3 ring = course.get(next);
		if (reach(last, now, ring) < WindRing.RADIUS + 0.4) {
			if (!running) {
				running = true;
				time = 0;
			}
			level.playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 1.2F, 0.7F + next * 0.07F);
			level.sendParticles(ParticleTypes.GUST, ring.x, ring.y, ring.z, 3, 1.5, 1.5, 1.5, 0);
			shown[0].discard();
			if (++next >= course.size()) {
				finish(player);
				return false;
			}
			show();
		}
		last = now;
		if (time % 2 == 0) {
			MutableComponent line = Component.translatable("gui.lostworld.race.ring", next + 1, course.size(), running ? clock(time) : "0:00.0");
			player.displayClientMessage(line.append(Component.literal(String.format(Locale.ROOT, "  %.0f m", now.distanceTo(course.get(next)))).withStyle(ChatFormatting.GRAY)), true);
		}
		return true;
	}

	/** How close the way from a to b came to a point. */
	private static double reach(Vec3 a, Vec3 b, Vec3 point) {
		Vec3 way = b.subtract(a);
		double t = way.lengthSqr() < 1e-6 ? 0 : Math.clamp(point.subtract(a).dot(way) / way.lengthSqr(), 0, 1);
		return a.add(way.scale(t)).distanceTo(point);
	}

	private void finish(ServerPlayer player) {
		int medal = 3;
		for (int i = 2; i >= 0; i--) {
			if (time <= par(i)) {
				medal = i;
			}
		}
		Records records = Records.of(level);
		String key = key(player, bell);
		Integer best = records.best.get(key);
		// Each prize is paid out once for each bell.
		int before = best == null ? 3 : medalFor(best);
		if (best == null || time < best) {
			records.best.put(key, time);
			records.setDirty();
		}
		player.displayClientMessage(Component.translatable("gui.lostworld.race.done", clock(time), Component.translatable("gui.lostworld.race.medal" + medal)).withStyle(ChatFormatting.GOLD), false);
		if (medal > 0) {
			player.displayClientMessage(Component.translatable("gui.lostworld.race.need", clock(par(medal - 1))).withStyle(ChatFormatting.GRAY), false);
		}
		for (int i = before - 1; i >= medal; i--) {
			for (ItemStack prize : switch (i) {
				case 0 -> List.of(new ItemStack(Sky.WIND_HORN));
				case 1 -> List.of(new ItemStack(Items.DIAMOND, 3), new ItemStack(Items.FIREWORK_ROCKET, 8));
				default -> List.of(new ItemStack(Items.EMERALD, 6), new ItemStack(Items.PHANTOM_MEMBRANE, 3));
			}) {
				if (!player.getInventory().add(prize)) {
					player.drop(prize, false);
				}
			}
		}
		player.giveExperiencePoints(40 + 40 * (3 - medal));
		level.playSound(null, player.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1, 1);
		Homestead.award(player, "ring_race", "done");
		if (medal == 0) {
			Homestead.award(player, "ring_gold", "done");
		}
	}

	private int medalFor(int ticks) {
		for (int i = 0; i < 3; i++) {
			if (ticks <= par(i)) {
				return i;
			}
		}
		return 3;
	}

	private static String clock(int ticks) {
		return String.format(Locale.ROOT, "%d:%04.1f", ticks / 1200, ticks % 1200 / 20.0);
	}

	private static String key(ServerPlayer player, BlockPos bell) {
		return player.getUUID() + "/" + bell.asLong();
	}

	/** The best time of everybody at every bell, in ticks. */
	private static final class Records extends SavedData {
		final Map<String, Integer> best = new HashMap<>();

		static Records of(ServerLevel level) {
			return level.getDataStorage().computeIfAbsent(new Factory<>(Records::new, Records::load, null), "lostworld_races");
		}

		private static Records load(CompoundTag tag, HolderLookup.Provider registries) {
			Records records = new Records();
			for (String key : tag.getAllKeys()) {
				records.best.put(key, tag.getInt(key));
			}
			return records;
		}

		@Override
		public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
			best.forEach(tag::putInt);
			return tag;
		}
	}
}
