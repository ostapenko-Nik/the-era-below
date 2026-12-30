package com.lostworld.world;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.lostworld.Homestead;
import com.lostworld.LostWorld;
import com.lostworld.entity.Dinosaur;
import com.lostworld.entity.Hunter;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * The life of each cavern: what is happening in it right now and how its animals fare. Time only passes for a cavern somebody is in,
 * so nobody comes back to a valley that has been through ten eruptions.
 */
public final class Season extends SavedData {
	public enum Event {
		NONE(0), MIGRATION(2600), ERUPTION(3600), ASH_WINTER(9600), COLLAPSE(400), FLOOD(6000);

		/** In ticks. */
		public final int length;

		Event(int length) {
			this.length = length;
		}

		public String id() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	/** One cavern. */
	public static final class State {
		public Event event = Event.NONE;
		/** Ticks until the event is over, or until the next one begins. */
		public int left = 9000;
		/** Plant eaters and hunters, 100 being what the land can feed. */
		public float prey = 100;
		public float hunters = 100;
		/** Not saved: whatever the event needs to remember. */
		Happening now;
	}

	public static GameRules.Key<GameRules.BooleanValue> RULE;
	private static final int STEP = 20;
	private static final int SHORTEST = 18000;
	private static final int LONGEST = 40000;
	/** Seven of ten animals gone, and the hunters go without. */
	private static final float HUNGER = 50;
	private final Map<Long, State> states = new HashMap<>();

	private Season() {
	}

	private static Season of(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(new Factory<>(Season::new, Season::load, null), "lostworld_seasons");
	}

	private static long key(Cavern cavern) {
		return (long) cavern.centerX << 32 | cavern.centerZ & 0xFFFFFFFFL;
	}

	public static State of(ServerLevel level, Cavern cavern) {
		return of(level).states.computeIfAbsent(key(cavern), k -> new State());
	}

	public static Cavern cavern(ServerLevel level, double x, double z) {
		return level.getChunkSource().getGenerator().getBiomeSource() instanceof CavernHost host && host.lostworld$getLocator() != null
			? host.lostworld$getLocator().near((int) Math.floor(x), (int) Math.floor(z), 0) : null;
	}

	/** What is happening around this place. */
	public static Event at(ServerLevel level, BlockPos pos) {
		Cavern cavern = cavern(level, pos.getX(), pos.getZ());
		State state = cavern == null ? null : of(level).states.get(key(cavern));
		return state == null ? Event.NONE : state.event;
	}

	/** Hunters find too little here and take risks. */
	public static boolean hungry(ServerLevel level, BlockPos pos) {
		Cavern cavern = cavern(level, pos.getX(), pos.getZ());
		State state = cavern == null ? null : of(level).states.get(key(cavern));
		return state != null && (state.prey < HUNGER || state.event == Event.ASH_WINTER);
	}

	/** Ground as the cavern was made, not something a player has built. */
	public static boolean untouched(ServerLevel level, BlockPos pos) {
		Cavern cavern = cavern(level, pos.getX(), pos.getZ());
		return cavern != null && Math.abs(cavern.column(pos.getX(), pos.getZ()).floor - pos.getY()) <= 1 && natural(level.getBlockState(pos));
	}

	static boolean natural(BlockState state) {
		return state.is(LostWorld.WILD_GROUND) || state.is(BlockTags.DIRT) || state.is(BlockTags.BASE_STONE_OVERWORLD);
	}

	/** Somebody of the cavern has died; only what players and their beasts do upsets the balance. */
	public static void mourn(Dinosaur dead, boolean byPlayer) {
		if (!byPlayer || !(dead.level() instanceof ServerLevel level) || !dead.breeds() || dead.ownerId() != null || dead.getTags().contains(Homestead.CHALLENGER)) {
			return;
		}
		Cavern cavern = cavern(level, dead.getX(), dead.getZ());
		if (cavern == null || dead.getType() == LostWorld.MAMMOTH) {
			return;
		}
		State state = of(level, cavern);
		if (dead instanceof Hunter) {
			state.hunters = Math.max(0, state.hunters - 9);
		} else {
			state.prey = Math.max(0, state.prey - 5 - dead.getBbWidth());
		}
		of(level).setDirty();
	}

	/** One minute in the wild. */
	private static void live(State state) {
		// Herds grow back, faster if nobody hunts them; hunters follow what there is to eat.
		float room = 100 + Math.max(0, 60 - state.hunters) * 0.6F;
		state.prey = Math.clamp(state.prey + (state.prey < room ? 1.4F + (100 - state.hunters) * 0.012F : -1.5F), 0, 140);
		state.hunters = Math.clamp(state.hunters + Math.clamp((state.prey - HUNGER) / 30, -2F, state.hunters < 100 ? 1.2F : 0), 0, 100);
	}

	public static void tick(ServerLevel level) {
		Happening.fly(level);
		if (level.getGameTime() % STEP != 0) {
			return;
		}
		Map<Cavern, List<ServerPlayer>> inside = new LinkedHashMap<>();
		for (ServerPlayer player : level.players()) {
			if (!player.isSpectator() && level.getBiome(player.blockPosition()).is(LostWorld.CAVERN)) {
				Cavern cavern = cavern(level, player.getX(), player.getZ());
				if (cavern != null) {
					inside.computeIfAbsent(cavern, k -> new ArrayList<>()).add(player);
				}
			}
		}
		if (inside.isEmpty()) {
			return;
		}
		Season season = of(level);
		season.setDirty();
		inside.forEach((cavern, players) -> {
			State state = of(level, cavern);
			if (level.getGameTime() % 1200 == 0) {
				live(state);
				if (Fate.at(level, cavern) == Fate.MELTED) {
					// Light and grass: the herds recover faster.
					state.prey = Math.min(140, state.prey + 0.7F);
				}
			}
			state.left -= STEP;
			if (state.event == Event.NONE) {
				if (state.left <= 0) {
					if (!level.getGameRules().getBoolean(RULE)) {
						state.left = SHORTEST;
					} else {
						begin(level, cavern, state, pick(level.random), players);
					}
				}
			} else {
				if (state.now == null) {
					state.now = new Happening(level, cavern, state);
				}
				state.now.step(players);
				if (state.left <= 0) {
					end(level, cavern, state, players);
				}
			}
			if (level.getGameTime() % 40 == 0) {
				players.forEach(player -> ServerPlayNetworking.send(player, new SeasonNote(state.event.ordinal(), Math.round(state.prey), Math.round(state.hunters))));
			}
		});
	}

	private static Event pick(RandomSource random) {
		int roll = random.nextInt(100);
		return roll < 32 ? Event.MIGRATION : roll < 54 ? Event.ERUPTION : roll < 76 ? Event.COLLAPSE : Event.FLOOD;
	}

	private static void begin(ServerLevel level, Cavern cavern, State state, Event event, List<ServerPlayer> players) {
		state.event = event;
		state.left = event.length;
		state.now = new Happening(level, cavern, state);
		state.now.start(players);
		SoundEvent sound = switch (event) {
			case MIGRATION -> SoundEvents.CAMEL_AMBIENT;
			case ERUPTION, ASH_WINTER -> SoundEvents.ENDER_DRAGON_GROWL;
			case COLLAPSE -> SoundEvents.GLASS_BREAK;
			default -> SoundEvents.WEATHER_RAIN_ABOVE;
		};
		for (ServerPlayer player : players) {
			player.displayClientMessage(Component.translatable("event.lostworld." + event.id()), true);
			player.playNotifySound(sound, SoundSource.AMBIENT, 1.4F, 0.4F);
			Homestead.award(player, "seasons", event.id());
		}
		of(level).setDirty();
	}

	private static void end(ServerLevel level, Cavern cavern, State state, List<ServerPlayer> players) {
		Event over = state.event;
		state.now.finish(players);
		state.now = null;
		// A great eruption darkens the sky under the ice for a while.
		if (over == Event.ERUPTION && Fate.at(level, cavern) != Fate.KEPT && level.random.nextInt(5) < 3) {
			begin(level, cavern, state, Event.ASH_WINTER, players);
			return;
		}
		state.event = Event.NONE;
		state.left = SHORTEST + level.random.nextInt(LONGEST - SHORTEST);
		for (ServerPlayer player : players) {
			player.displayClientMessage(Component.translatable("event.lostworld." + over.id() + ".over"), true);
		}
	}

	/** For the command: begins an event at once, or ends the one that is on. */
	public static boolean force(ServerLevel level, double x, double z, Event event) {
		Cavern cavern = cavern(level, x, z);
		if (cavern == null) {
			return false;
		}
		State state = of(level, cavern);
		List<ServerPlayer> players = level.players().stream().filter(one -> cavern(level, one.getX(), one.getZ()) == cavern).toList();
		if (state.event != Event.NONE && state.now != null) {
			state.now.finish(players);
		}
		state.now = null;
		if (event == Event.NONE) {
			state.event = event;
			state.left = SHORTEST;
		} else {
			begin(level, cavern, state, event, players);
		}
		return true;
	}

	public static void forget() {
		Happening.forget();
	}

	private static Season load(CompoundTag tag, HolderLookup.Provider registries) {
		Season season = new Season();
		for (Tag each : tag.getList("Caverns", Tag.TAG_COMPOUND)) {
			CompoundTag one = (CompoundTag) each;
			State state = new State();
			state.event = Arrays.stream(Event.values()).filter(event -> event.id().equals(one.getString("Event"))).findFirst().orElse(Event.NONE);
			state.left = one.getInt("Left");
			state.prey = one.getFloat("Prey");
			state.hunters = one.getFloat("Hunters");
			season.states.put(one.getLong("Place"), state);
		}
		return season;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		ListTag list = new ListTag();
		states.forEach((place, state) -> {
			CompoundTag one = new CompoundTag();
			one.putLong("Place", place);
			one.putString("Event", state.event.id());
			one.putInt("Left", state.left);
			one.putFloat("Prey", state.prey);
			one.putFloat("Hunters", state.hunters);
			list.add(one);
		});
		tag.put("Caverns", list);
		return tag;
	}
}
