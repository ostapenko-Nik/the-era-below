package com.lostworld.world;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import com.lostworld.Expedition;
import com.lostworld.Homestead;
import com.lostworld.LostWorld;
import com.lostworld.block.ExpeditionBoardBlock;
import com.lostworld.entity.Settler;
import com.lostworld.world.Cavern.Point;
import com.lostworld.world.Cavern.Site;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The polar station of a cavern: what it still needs, what is being built, and what its people want done. One for all players, so everybody
 * can bring something and everybody's deeds count.
 */
public final class Station extends SavedData {
	public static final int STAGES = 4;
	private static final int REACH = 34;
	private static final int PER_TICK = 5;

	/** Something a stage needs. */
	private record Need(String id, Item icon, Predicate<ItemStack> takes, int count) {
		Need(Item item, int count) {
			this(BuiltInRegistries.ITEM.getKey(item).getPath(), item, stack -> stack.is(item), count);
		}
	}

	private static final List<List<Need>> NEEDS = List.of(
		List.of(new Need("logs", Items.SPRUCE_LOG, stack -> stack.is(ItemTags.LOGS), 32), new Need("wool", Items.WHITE_WOOL, stack -> stack.is(ItemTags.WOOL), 8), new Need("coals", Items.COAL, stack -> stack.is(ItemTags.COALS), 16), new Need(Items.IRON_INGOT, 8)),
		List.of(new Need("planks", Items.SPRUCE_PLANKS, stack -> stack.is(ItemTags.PLANKS), 48), new Need(Items.GLASS, 32), new Need(Items.COPPER_INGOT, 24), new Need(LostWorld.GIANT_FERN.asItem(), 4), new Need(Items.BOOK, 3)),
		List.of(new Need("planks", Items.SPRUCE_PLANKS, stack -> stack.is(ItemTags.PLANKS), 64), new Need("stones", Items.STONE_BRICKS, stack -> stack.is(ItemTags.STONE_BRICKS), 32), new Need(Items.PAPER, 16), new Need(Items.AMETHYST_SHARD, 8), new Need(LostWorld.AMBERITE_INGOT, 4)),
		List.of(new Need(Items.IRON_INGOT, 48), new Need(Items.COPPER_INGOT, 32), new Need(Items.REDSTONE, 24), new Need(LostWorld.DINO_HIDE, 8), new Need(LostWorld.AMBERITE_INGOT, 12)));

	private static final int BRING = 0;
	private static final int HUNT = 1;
	private static final int WATCH = 2;
	private static final int VISIT = 3;
	private static final int RIDE = 4;

	/** A kind of errand one of the four may ask for. */
	private record Errand(int kind, String what, int count, int pay) {
	}

	private static final List<List<Errand>> ERRANDS = List.of(
		List.of(new Errand(HUNT, "lostworld:troodon", 4, 4), new Errand(HUNT, "lostworld:dilophosaurus", 3, 5), new Errand(HUNT, "lostworld:guanlong", 3, 4), new Errand(HUNT, "lostworld:dakotaraptor", 2, 5), new Errand(HUNT, "lostworld:baryonyx", 1, 5),
			new Errand(HUNT, "lostworld:tyrannosaur", 1, 8), new Errand(HUNT, "lostworld:smilodon", 2, 8), new Errand(BRING, "lostworld:woolly_pelt", 6, 5), new Errand(BRING, "lostworld:dino_hide", 10, 4), new Errand(BRING, "lostworld:cooked_dino_meat", 16, 4)),
		List.of(new Errand(WATCH, "lostworld:triceratops", 3, 4), new Errand(WATCH, "lostworld:brachiosaurus", 2, 4), new Errand(WATCH, "lostworld:stegosaurus", 3, 4), new Errand(WATCH, "lostworld:pteranodon", 3, 5), new Errand(WATCH, "lostworld:tyrannosaur", 1, 5),
			new Errand(WATCH, "lostworld:mammoth", 4, 4), new Errand(WATCH, "lostworld:woolly_rhino", 2, 7), new Errand(WATCH, "lostworld:meganeura", 3, 7), new Errand(BRING, "lostworld:amber", 8, 5), new Errand(WATCH, "lostworld:archaeopteryx", 2, 4), new Errand(BRING, "lostworld:horsetail", 12, 3), new Errand(BRING, "lostworld:dawn_bloom", 8, 4), new Errand(BRING, "lostworld:snapper_plant", 3, 4)),
		List.of(new Errand(VISIT, "", 1, 5), new Errand(VISIT, "", 1, 5), new Errand(VISIT, "", 1, 5), new Errand(BRING, "minecraft:paper", 24, 3), new Errand(BRING, "minecraft:ink_sac", 6, 3), new Errand(BRING, "minecraft:amethyst_shard", 10, 4)),
		List.of(new Errand(BRING, "minecraft:copper_ingot", 32, 4), new Errand(BRING, "minecraft:redstone", 24, 4), new Errand(BRING, "lostworld:crumbling_basalt", 16, 4), new Errand(BRING, "lostworld:raw_amberite", 6, 5), new Errand(BRING, "minecraft:iron_ingot", 20, 5), new Errand(RIDE, "", 300, 5)));

	private static final class Task {
		int kind;
		String what = "";
		int need;
		int have;
		int pay;
		/** Beasts that were counted already. Forgotten with the world, which does no harm. */
		final java.util.Set<Integer> seen = new java.util.HashSet<>();

		CompoundTag save() {
			CompoundTag tag = new CompoundTag();
			tag.putInt("Kind", kind);
			tag.putString("What", what);
			tag.putInt("Need", need);
			tag.putInt("Have", have);
			tag.putInt("Pay", pay);
			return tag;
		}

		static Task load(CompoundTag tag) {
			Task task = new Task();
			task.kind = tag.getInt("Kind");
			task.what = tag.getString("What");
			task.need = tag.getInt("Need");
			task.have = tag.getInt("Have");
			task.pay = tag.getInt("Pay");
			return task;
		}
	}

	private static final class Entry {
		int x;
		int z;
		BlockPos base;
		int quarter;
		/** Finished stages, and the one that is being built, 0 if none. */
		int stage;
		int building;
		int[] stock = new int[6];
		final Task[] tasks = new Task[STAGES];
		int[] swapped = new int[STAGES];
		int renown;
		/** Not saved: what is left of the current building. */
		List<Outpost.Part> work;
		int next;
	}

	private final Map<Long, Entry> entries = new HashMap<>();
	/** Huts whose board has been put up. */
	private final java.util.Set<Long> boards = new java.util.HashSet<>();

	private Station() {
	}

	private static Station of(ServerLevel overworld) {
		return overworld.getDataStorage().computeIfAbsent(new Factory<>(Station::new, Station::load, null), "lostworld_station");
	}

	private static long key(int x, int z) {
		return (long) x << 32 | z & 0xFFFFFFFFL;
	}

	public static void forget() {
		// Everything lives in the saved data of the world; nothing is kept here.
	}

	// ---- place --------------------------------------------------------------------------------------------------

	private static Site hut(Cavern cavern, double x, double z, double within) {
		Site best = null;
		for (Site site : cavern.sites()) {
			if (site.kind() == Cavern.SiteKind.STATION && Noise.hypot(site.x() - x, site.z() - z) < within) {
				within = Noise.hypot(site.x() - x, site.z() - z);
				best = site;
			}
		}
		return best;
	}

	/** The floor of the hut, found by its roof or its boards, or the ground if nothing is left of it. */
	private static BlockPos base(ServerLevel level, Site site) {
		int x = (int) Math.floor(site.x());
		int z = (int) Math.floor(site.z());
		int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) + 1;
		for (int y = top; y > top - 16; y--) {
			BlockPos pos = new BlockPos(x, y, z);
			if (level.getBlockState(pos).is(Blocks.DARK_OAK_PLANKS)) {
				return pos.below(8);
			}
			if (level.getBlockState(pos).is(Blocks.SPRUCE_PLANKS)) {
				return pos;
			}
		}
		return new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
	}

	private static int quarter(Site site) {
		return Math.floorMod(Math.round(GlacierBuilder.square(site.turn()) / (Math.PI / 2)), 4);
	}

	private static Entry entry(ServerLevel level, double x, double z) {
		Cavern cavern = Season.cavern(level, x, z);
		return cavern == null ? null : of(level).entries.get(key(cavern.centerX, cavern.centerZ));
	}

	/** Somebody reads the board: opens the station here, or says where it is. */
	public static void read(ServerPlayer player, BlockPos board) {
		if (!(player.level() instanceof ServerLevel level) || level.dimension() != net.minecraft.world.level.Level.OVERWORLD) {
			player.displayClientMessage(Component.translatable("gui.lostworld.station.nowhere"), true);
			return;
		}
		Cavern cavern = Season.cavern(level, board.getX(), board.getZ());
		if (cavern == null) {
			player.displayClientMessage(Component.translatable("gui.lostworld.station.nowhere"), true);
			return;
		}
		Station all = of(level);
		Entry entry = all.entries.get(key(cavern.centerX, cavern.centerZ));
		if (entry == null) {
			Site site = hut(cavern, board.getX(), board.getZ(), REACH);
			if (site == null) {
				Site near = hut(cavern, board.getX(), board.getZ(), 1e9);
				player.displayClientMessage(near == null ? Component.translatable("gui.lostworld.station.nowhere") : Component.translatable("gui.lostworld.station.far", (int) near.x(), (int) near.z()), true);
				return;
			}
			entry = new Entry();
			entry.x = cavern.centerX;
			entry.z = cavern.centerZ;
			entry.base = base(level, site);
			entry.quarter = quarter(site);
			all.entries.put(key(cavern.centerX, cavern.centerZ), entry);
			all.setDirty();
		}
		if (Noise.hypot(entry.base.getX() - board.getX(), entry.base.getZ() - board.getZ()) > REACH) {
			player.displayClientMessage(Component.translatable("gui.lostworld.station.far", entry.base.getX(), entry.base.getZ()), true);
			return;
		}
		ServerPlayNetworking.send(player, new StationNote(board(entry, board)));
	}

	private static CompoundTag board(Entry entry, BlockPos board) {
		CompoundTag tag = new CompoundTag();
		tag.putLong("Board", board.asLong());
		tag.putInt("Stage", entry.stage);
		tag.putBoolean("Building", entry.building > 0);
		tag.putInt("Renown", entry.renown);
		ListTag needs = new ListTag();
		if (entry.stage < STAGES && entry.building == 0) {
			List<Need> all = NEEDS.get(entry.stage);
			for (int i = 0; i < all.size(); i++) {
				CompoundTag one = new CompoundTag();
				one.putString("Id", all.get(i).id);
				one.putString("Icon", BuiltInRegistries.ITEM.getKey(all.get(i).icon).toString());
				one.putInt("Have", entry.stock[i]);
				one.putInt("Need", all.get(i).count);
				needs.add(one);
			}
		}
		tag.put("Needs", needs);
		ListTag tasks = new ListTag();
		for (int i = 0; i < entry.stage; i++) {
			tasks.add(task(entry, i).save());
		}
		tag.put("Tasks", tasks);
		return tag;
	}

	// ---- orders -------------------------------------------------------------------------------------------------

	public static void order(ServerPlayer player, StationOrder order) {
		if (player.isSpectator() || !(player.level() instanceof ServerLevel level) || level.dimension() != net.minecraft.world.level.Level.OVERWORLD) {
			return;
		}
		if (order.settler() < 0) {
			Entry entry = entry(level, order.board().getX(), order.board().getZ());
			if (entry != null && order.action() == StationOrder.GIVE && player.distanceToSqr(Vec3.atCenterOf(order.board())) < 100 && level.getBlockState(order.board()).is(Expedition.BOARD)) {
				give(player, level, entry);
				ServerPlayNetworking.send(player, new StationNote(board(entry, order.board())));
			}
			return;
		}
		if (!(level.getEntity(order.settler()) instanceof Settler settler) || player.distanceToSqr(settler) > 100) {
			return;
		}
		Entry entry = entry(level, settler.getX(), settler.getZ());
		if (entry == null || settler.role() >= entry.stage) {
			return;
		}
		switch (order.action()) {
			case StationOrder.TRADE -> settler.trade(player);
			case StationOrder.CLAIM -> {
				claim(player, level, entry, settler);
				talk(player, settler);
			}
			case StationOrder.SWAP -> {
				int now = (int) (level.getGameTime() / 20);
				if (now - entry.swapped[settler.role()] > 300 || entry.swapped[settler.role()] == 0) {
					entry.swapped[settler.role()] = now;
					entry.tasks[settler.role()] = null;
					of(level).setDirty();
				}
				talk(player, settler);
			}
			default -> {
			}
		}
	}

	private static int take(ServerPlayer player, Predicate<ItemStack> what, int most) {
		int taken = 0;
		for (int i = 0; i < player.getInventory().getContainerSize() && taken < most; i++) {
			ItemStack stack = player.getInventory().getItem(i);
			if (!stack.isEmpty() && what.test(stack)) {
				int n = Math.min(stack.getCount(), most - taken);
				taken += n;
				stack.shrink(n);
			}
		}
		return taken;
	}

	private static void give(ServerPlayer player, ServerLevel level, Entry entry) {
		if (entry.stage >= STAGES || entry.building > 0) {
			return;
		}
		List<Need> needs = NEEDS.get(entry.stage);
		boolean full = true;
		int given = 0;
		for (int i = 0; i < needs.size(); i++) {
			Need need = needs.get(i);
			int open = need.count - entry.stock[i];
			int got = player.isCreative() ? open : take(player, need.takes, open);
			entry.stock[i] += got;
			given += got;
			full &= entry.stock[i] >= need.count;
		}
		if (given > 0) {
			level.playSound(null, player.blockPosition(), SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.PLAYERS, 1, 0.8F);
		}
		if (full) {
			entry.building = entry.stage + 1;
			entry.stock = new int[6];
			tell(level, entry, Component.translatable("gui.lostworld.station.begun." + entry.building));
		}
		of(level).setDirty();
	}

	private static void tell(ServerLevel level, Entry entry, Component text) {
		for (ServerPlayer player : near(level, entry, 80)) {
			player.displayClientMessage(text, false);
		}
	}

	private static List<ServerPlayer> near(ServerLevel level, Entry entry, double within) {
		return level.getPlayers(player -> !player.isSpectator() && Noise.hypot(player.getX() - entry.base.getX(), player.getZ() - entry.base.getZ()) < within);
	}

	// ---- errands ------------------------------------------------------------------------------------------------

	private static Task task(Entry entry, int role) {
		if (entry.tasks[role] == null) {
			RandomSource random = RandomSource.create();
			List<Errand> all = ERRANDS.get(role);
			Errand errand = all.get(random.nextInt(all.size()));
			Task task = new Task();
			task.kind = errand.kind;
			task.what = errand.what;
			task.need = errand.count;
			task.pay = errand.pay;
			if (task.kind == VISIT) {
				Landmark[] marks = {Landmark.LAKES, Landmark.SINKHOLE, Landmark.LEANING_STONES, Landmark.NEST, Landmark.LAVA_LAKE, Landmark.CHASM, Landmark.BONE_MAZE, Landmark.SHIP, Landmark.SHRINE};
				task.what = marks[random.nextInt(marks.length)].id;
			}
			entry.tasks[role] = task;
		}
		return entry.tasks[role];
	}

	/** Opens the talk with one of the settlers. */
	public static void talk(ServerPlayer player, Settler settler) {
		if (!(settler.level() instanceof ServerLevel level)) {
			return;
		}
		Entry entry = entry(level, settler.getX(), settler.getZ());
		if (entry == null || settler.role() >= entry.stage) {
			return;
		}
		Task task = task(entry, settler.role());
		of(level).setDirty();
		CompoundTag tag = new CompoundTag();
		tag.putInt("Settler", settler.getId());
		tag.putInt("Role", settler.role());
		tag.putInt("Renown", entry.renown);
		tag.put("Task", task.save());
		int mine = task.kind != BRING ? 0 : player.getInventory().countItem(BuiltInRegistries.ITEM.get(ResourceLocation.parse(task.what)));
		tag.putBoolean("Ready", task.kind == BRING ? mine > 0 : task.have >= task.need);
		int since = (int) (level.getGameTime() / 20) - entry.swapped[settler.role()];
		tag.putBoolean("Swap", entry.swapped[settler.role()] == 0 || since > 300);
		ServerPlayNetworking.send(player, new StationNote(tag));
	}

	private static void claim(ServerPlayer player, ServerLevel level, Entry entry, Settler settler) {
		Task task = task(entry, settler.role());
		if (task.kind == BRING) {
			Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(task.what));
			task.have += take(player, stack -> stack.is(item), task.need - task.have);
			of(level).setDirty();
		}
		if (task.have < task.need) {
			return;
		}
		entry.renown++;
		// All who are at the station share in it.
		for (ServerPlayer one : near(level, entry, 60)) {
			ItemStack marks = new ItemStack(Expedition.MARK, task.pay);
			if (!one.getInventory().add(marks)) {
				one.drop(marks, false);
			}
			Homestead.award(one, "errand", "done");
			if (entry.renown >= 12) {
				Homestead.award(one, "renown", "done");
			}
		}
		entry.tasks[settler.role()] = null;
		settler.cheer();
		of(level).setDirty();
	}

	private static void count(ServerPlayer player, int kind, String what, int by, Integer beast) {
		if (!(player.level() instanceof ServerLevel level) || level.dimension() != net.minecraft.world.level.Level.OVERWORLD) {
			return;
		}
		Station all = of(level);
		if (all.entries.isEmpty()) {
			return;
		}
		Entry entry = entry(level, player.getX(), player.getZ());
		if (entry == null) {
			return;
		}
		for (int i = 0; i < entry.stage; i++) {
			Task task = entry.tasks[i];
			if (task == null || task.kind != kind || !task.what.equals(what) || task.have >= task.need || beast != null && !task.seen.add(beast)) {
				continue;
			}
			task.have = Math.min(task.need, task.have + by);
			all.setDirty();
			if (kind != RIDE || task.have >= task.need) {
				player.displayClientMessage(Component.translatable(task.have >= task.need ? "gui.lostworld.station.ready" : "gui.lostworld.station.counted", Component.translatable("entity.lostworld.settler." + i), task.have, task.need), true);
			}
		}
	}

	public static void hunted(ServerPlayer player, LivingEntity dead) {
		count(player, HUNT, BuiltInRegistries.ENTITY_TYPE.getKey(dead.getType()).toString(), 1, null);
	}

	public static void watched(ServerPlayer player, LivingEntity seen) {
		count(player, WATCH, BuiltInRegistries.ENTITY_TYPE.getKey(seen.getType()).toString(), 1, seen.getId());
	}

	/** So many blocks in a cable cabin. */
	public static void rode(ServerPlayer player, int blocks) {
		count(player, RIDE, "", blocks, null);
	}

	// ---- time ---------------------------------------------------------------------------------------------------

	public static void tick(ServerLevel level) {
		Station all = of(level);
		long time = level.getGameTime();
		if (time % 40 == 7) {
			for (ServerPlayer player : level.players()) {
				if (!player.isSpectator()) {
					visit(level, all, player);
				}
			}
		}
		for (Entry entry : all.entries.values()) {
			if (!level.isLoaded(entry.base)) {
				entry.work = null;
				continue;
			}
			if (entry.building > 0 && time % 2 == 0 && !near(level, entry, 90).isEmpty()) {
				build(level, all, entry);
			}
			if (time % 100 == 50 && !near(level, entry, 48).isEmpty()) {
				for (int role = 0; role < entry.stage; role++) {
					settle(level, entry, role);
				}
			}
		}
	}

	private static void visit(ServerLevel level, Station all, ServerPlayer player) {
		var biome = level.getBiome(player.blockPosition());
		if (!biome.is(LostWorld.CAVERN) && !biome.is(LostWorld.ANCIENT_GLACIER)) {
			return;
		}
		Cavern cavern = Season.cavern(level, player.getX(), player.getZ());
		if (cavern == null) {
			return;
		}
		Entry entry = all.entries.get(key(cavern.centerX, cavern.centerZ));
		if (entry != null) {
			for (int i = 0; i < entry.stage; i++) {
				Task task = entry.tasks[i];
				if (task != null && task.kind == VISIT && task.have < task.need) {
					for (Landmark mark : Landmark.values()) {
						Point p = mark.id.equals(task.what) ? mark.in(cavern) : null;
						if (p != null && Noise.hypot(p.x() - player.getX(), p.z() - player.getZ()) < 36) {
							count(player, VISIT, task.what, 1, null);
						}
					}
				}
			}
			return;
		}
		// A board waits in every hut that nobody has moved into yet.
		if (!biome.is(LostWorld.ANCIENT_GLACIER)) {
			return;
		}
		Site site = hut(cavern, player.getX(), player.getZ(), 20);
		if (site != null && all.boards.add(key((int) site.x(), (int) site.z()))) {
			BlockPos base = base(level, site);
			int[] b = Outpost.BOARD;
			BlockPos at = Outpost.at(base, quarter(site), b[0], b[1], b[2]);
			if (level.getBlockState(at).isAir() && level.getBlockState(at.below()).isSolidRender(level, at.below())) {
				BlockState state = Expedition.BOARD.defaultBlockState().setValue(ExpeditionBoardBlock.FACING, net.minecraft.world.level.block.Rotation.values()[quarter(site)].rotate(net.minecraft.core.Direction.SOUTH));
				level.setBlockAndUpdate(at, state);
			}
			all.setDirty();
		}
	}

	private static void build(ServerLevel level, Station all, Entry entry) {
		if (entry.work == null) {
			Cavern cavern = Season.cavern(level, entry.x, entry.z);
			entry.work = Outpost.work(level, entry.base, entry.quarter, entry.building, cavern == null ? 0 : cavern.seed);
			entry.next = 0;
		}
		for (int i = 0; i < PER_TICK && entry.next < entry.work.size(); i++) {
			Outpost.Part part = entry.work.get(entry.next++);
			if (!level.isLoaded(part.pos())) {
				entry.work = null;
				return;
			}
			if (!Outpost.fits(level, part)) {
				i--;
				continue;
			}
			BlockState state = part.state();
			level.setBlock(part.pos(), state, 2 | 16);
			if (i == 0) {
				BlockState look = state.isAir() ? Blocks.SNOW_BLOCK.defaultBlockState() : state;
				level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, look), part.pos().getX() + 0.5, part.pos().getY() + 0.5, part.pos().getZ() + 0.5, 8, 0.4, 0.4, 0.4, 0);
				if (level.getGameTime() % 6 == 0) {
					level.playSound(null, part.pos(), look.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 0.8F, 0.9F + level.random.nextFloat() * 0.2F);
				}
			}
		}
		if (entry.next < entry.work.size()) {
			return;
		}
		entry.work = null;
		entry.stage = entry.building;
		entry.building = 0;
		all.setDirty();
		settle(level, entry, entry.stage - 1);
		tell(level, entry, Component.translatable("gui.lostworld.station.done." + entry.stage));
		level.playSound(null, entry.base.above(3), SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 2, 1);
		for (ServerPlayer player : near(level, entry, 80)) {
			Homestead.award(player, "station", "stage" + entry.stage);
		}
	}

	/** Makes sure that somebody of this trade lives here. */
	private static void settle(ServerLevel level, Entry entry, int role) {
		List<Settler> there = level.getEntitiesOfClass(Settler.class, new AABB(entry.base).inflate(56, 40, 56), one -> one.role() == role);
		if (!there.isEmpty()) {
			for (int i = 1; i < there.size(); i++) {
				there.get(i).discard();
			}
			return;
		}
		int[] post = Outpost.POSTS[role];
		int[] bed = Outpost.BEDS[role];
		BlockPos at = Outpost.at(entry.base, entry.quarter, post[0], post[1], post[2]);
		if (!level.isLoaded(at)) {
			return;
		}
		Settler settler = Expedition.SETTLER.create(level);
		settler.settle(role, at, Outpost.at(entry.base, entry.quarter, bed[0], bed[1], bed[2]));
		settler.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.random.nextFloat() * 360, 0);
		level.addFreshEntity(settler);
	}

	/** How often the station is turned by a quarter. */
	public static int quarterOf(ServerLevel level, BlockPos base) {
		Entry entry = entry(level, base.getX(), base.getZ());
		return entry == null ? 0 : entry.quarter;
	}

	/** What the board would show. */
	public static CompoundTag note(ServerLevel level, BlockPos base) {
		Entry entry = entry(level, base.getX(), base.getZ());
		return entry == null ? new CompoundTag() : board(entry, base);
	}

	/** For the operators' command and for tests: everything a station lacks up to this stage is simply there. */
	public static BlockPos force(ServerLevel level, double x, double z) {
		Cavern cavern = Season.cavern(level, x, z);
		if (cavern == null) {
			return null;
		}
		Station all = of(level);
		Entry entry = all.entries.get(key(cavern.centerX, cavern.centerZ));
		if (entry == null) {
			Site site = hut(cavern, x, z, 1e9);
			if (site == null) {
				return null;
			}
			level.getChunk((int) site.x() >> 4, (int) site.z() >> 4);
			entry = new Entry();
			entry.x = cavern.centerX;
			entry.z = cavern.centerZ;
			entry.base = base(level, site);
			entry.quarter = quarter(site);
			all.entries.put(key(cavern.centerX, cavern.centerZ), entry);
		}
		if (entry.stage < STAGES && entry.building == 0) {
			entry.building = entry.stage + 1;
			entry.stock = new int[6];
		}
		all.setDirty();
		return entry.base;
	}

	// ---- saving -------------------------------------------------------------------------------------------------

	private static Station load(CompoundTag tag, HolderLookup.Provider registries) {
		Station all = new Station();
		for (long one : tag.getLongArray("Boards")) {
			all.boards.add(one);
		}
		for (Tag each : tag.getList("Stations", Tag.TAG_COMPOUND)) {
			CompoundTag one = (CompoundTag) each;
			Entry entry = new Entry();
			entry.x = one.getInt("X");
			entry.z = one.getInt("Z");
			entry.base = BlockPos.of(one.getLong("Base"));
			entry.quarter = one.getInt("Quarter");
			entry.stage = one.getInt("Stage");
			entry.building = one.getInt("Building");
			entry.renown = one.getInt("Renown");
			entry.stock = java.util.Arrays.copyOf(one.getIntArray("Stock"), 6);
			entry.swapped = java.util.Arrays.copyOf(one.getIntArray("Swapped"), STAGES);
			for (int i = 0; i < STAGES; i++) {
				if (one.contains("Task" + i)) {
					entry.tasks[i] = Task.load(one.getCompound("Task" + i));
				}
			}
			all.entries.put(key(entry.x, entry.z), entry);
		}
		return all;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		tag.putLongArray("Boards", boards.stream().mapToLong(Long::longValue).toArray());
		ListTag list = new ListTag();
		for (Entry entry : entries.values()) {
			CompoundTag one = new CompoundTag();
			one.putInt("X", entry.x);
			one.putInt("Z", entry.z);
			one.putLong("Base", entry.base.asLong());
			one.putInt("Quarter", entry.quarter);
			one.putInt("Stage", entry.stage);
			one.putInt("Building", entry.building);
			one.putInt("Renown", entry.renown);
			one.putIntArray("Stock", entry.stock);
			one.putIntArray("Swapped", entry.swapped);
			for (int i = 0; i < STAGES; i++) {
				if (entry.tasks[i] != null) {
					one.put("Task" + i, entry.tasks[i].save());
				}
			}
			list.add(one);
		}
		tag.put("Stations", list);
		return tag;
	}
}
