package com.lostworld.world;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.lostworld.Glacier;
import com.lostworld.Homestead;
import com.lostworld.block.GlacierHeartBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Which caverns have an open way to their temple, and what was decided there about the ice. */
public final class Fate extends SavedData {
	public static final int OPEN = 0;
	public static final int KEPT = 1;
	public static final int MELTED = 2;

	/** One end of a journey. */
	public record Way(Vec3 spot, float yaw) {
	}

	static final class Entry {
		int x;
		int z;
		BlockPos gate = BlockPos.ZERO;
		Direction face = Direction.SOUTH;
		int fate;
		/** Middle of the vale at the height of its lake, once chosen, and how many of its columns are done. */
		BlockPos vale;
		int done;
	}

	private final Map<Long, Entry> entries = new HashMap<>();

	private Fate() {
	}

	private static Fate of(ServerLevel overworld) {
		return overworld.getDataStorage().computeIfAbsent(new Factory<>(Fate::new, Fate::load, null), "lostworld_fate");
	}

	private static long key(int x, int z) {
		return (long) x << 32 | z & 0xFFFFFFFFL;
	}

	/** Remembers a gate. False outside the caverns. */
	public static boolean open(ServerLevel overworld, BlockPos middle, Direction face) {
		Cavern cavern = Season.cavern(overworld, middle.getX(), middle.getZ());
		if (cavern == null) {
			return false;
		}
		Fate all = of(overworld);
		Entry entry = all.entries.computeIfAbsent(key(cavern.centerX, cavern.centerZ), k -> new Entry());
		entry.x = cavern.centerX;
		entry.z = cavern.centerZ;
		entry.gate = middle;
		entry.face = face;
		all.setDirty();
		return true;
	}

	/** From a gate in the world above down to the temple of its cavern. */
	public static Way in(ServerLevel overworld, BlockPos gate) {
		Cavern cavern = Season.cavern(overworld, gate.getX(), gate.getZ());
		if (cavern == null) {
			return null;
		}
		BlockPos middle = HeartGenerator.middle(cavern.centerX, cavern.centerZ);
		return new Way(new Vec3(middle.getX() + 0.5, middle.getY() + 1.05, middle.getZ() + 3.5), 180);
	}

	private static Entry below(ServerLevel overworld, BlockPos inTemple) {
		BlockPos middle = HeartGenerator.middle(inTemple.getX(), inTemple.getZ());
		for (Entry entry : of(overworld).entries.values()) {
			if (HeartGenerator.middle(entry.x, entry.z).equals(middle)) {
				return entry;
			}
		}
		return null;
	}

	public static Way out(ServerLevel overworld, BlockPos inTemple) {
		Entry entry = below(overworld, inTemple);
		if (entry == null) {
			return new Way(Vec3.atBottomCenterOf(overworld.getSharedSpawnPos()), 0);
		}
		return new Way(Vec3.atBottomCenterOf(entry.gate.relative(entry.face, 2)), entry.face.toYRot());
	}

	public static boolean known(ServerPlayer player, BlockPos heart) {
		return player.level().dimension() == Glacier.LEVEL && below(player.server.overworld(), heart) != null;
	}

	/** What was decided for the cavern at this place. */
	public static int at(ServerLevel overworld, Cavern cavern) {
		Entry entry = of(overworld).entries.get(key(cavern.centerX, cavern.centerZ));
		return entry == null ? OPEN : entry.fate;
	}

	/** Middle of the melted vale of this cavern, or null. */
	public static BlockPos vale(ServerLevel overworld, Cavern cavern) {
		Entry entry = of(overworld).entries.get(key(cavern.centerX, cavern.centerZ));
		return entry == null ? null : entry.vale;
	}

	/** A player has answered the Heart. */
	public static void choose(ServerPlayer player, FateNote note) {
		if (!(player.level() instanceof ServerLevel temple) || temple.dimension() != Glacier.LEVEL || player.isSpectator() || player.distanceToSqr(Vec3.atCenterOf(note.heart())) > 100) {
			return;
		}
		BlockState heart = temple.getBlockState(note.heart());
		Entry entry = below(player.server.overworld(), note.heart());
		if (!heart.is(Glacier.HEART_BLOCK) || heart.getValue(GlacierHeartBlock.FATE) != 0 || entry == null) {
			return;
		}
		int fate = note.melt() ? MELTED : KEPT;
		entry.fate = fate;
		of(player.server.overworld()).setDirty();
		temple.setBlockAndUpdate(note.heart(), heart.setValue(GlacierHeartBlock.FATE, fate));
		temple.playSound(null, note.heart(), note.melt() ? SoundEvents.TOTEM_USE : SoundEvents.CONDUIT_ACTIVATE, SoundSource.BLOCKS, 2, note.melt() ? 0.6F : 0.5F);
		Vec3 at = Vec3.atCenterOf(note.heart());
		temple.sendParticles(note.melt() ? ParticleTypes.FLAME : ParticleTypes.SNOWFLAKE, at.x, at.y, at.z, 260, 2, 2, 2, 0.12);
		for (ServerPlayer near : temple.getEntitiesOfClass(ServerPlayer.class, new AABB(note.heart()).inflate(60))) {
			ItemStack gift = new ItemStack(note.melt() ? Glacier.LIVING_EMBER : Glacier.WINTER_HEART);
			if (!near.getInventory().add(gift)) {
				near.drop(gift, false);
			}
			Homestead.award(near, "fate", "done");
		}
		player.server.getPlayerList().broadcastSystemMessage(Component.translatable("gui.lostworld.fate.told." + fate, player.getDisplayName()), false);
	}

	/** Melts on, a few columns at a time, also after a restart. */
	public static void tick(ServerLevel overworld) {
		Fate all = of(overworld);
		for (Entry entry : all.entries.values()) {
			if (entry.fate == MELTED && entry.done < Thaw.COLUMNS) {
				Cavern cavern = Season.cavern(overworld, entry.x, entry.z);
				if (cavern == null) {
					continue;
				}
				if (entry.vale == null) {
					entry.vale = Thaw.choose(overworld, cavern);
				}
				entry.done = Thaw.melt(overworld, cavern, entry.vale, entry.done);
				all.setDirty();
			}
		}
	}

	public static void forget() {
		Thaw.forget();
	}

	/** For the operators' command and for tests. */
	public static BlockPos force(ServerLevel overworld, double x, double z, boolean melt) {
		Cavern cavern = Season.cavern(overworld, x, z);
		if (cavern == null) {
			return null;
		}
		Fate all = of(overworld);
		Entry entry = all.entries.computeIfAbsent(key(cavern.centerX, cavern.centerZ), k -> new Entry());
		entry.x = cavern.centerX;
		entry.z = cavern.centerZ;
		entry.fate = melt ? MELTED : KEPT;
		if (melt && entry.vale == null) {
			entry.vale = Thaw.choose(overworld, cavern);
		}
		all.setDirty();
		return melt ? entry.vale : BlockPos.ZERO;
	}

	static List<int[]> places(ServerLevel overworld) {
		return of(overworld).entries.values().stream().map(entry -> new int[] {entry.x, entry.z, entry.fate}).toList();
	}

	private static Fate load(CompoundTag tag, HolderLookup.Provider registries) {
		Fate all = new Fate();
		for (Tag each : tag.getList("Caverns", Tag.TAG_COMPOUND)) {
			CompoundTag one = (CompoundTag) each;
			Entry entry = new Entry();
			entry.x = one.getInt("X");
			entry.z = one.getInt("Z");
			entry.gate = NbtUtils.readBlockPos(one, "Gate").orElse(BlockPos.ZERO);
			entry.face = Direction.from2DDataValue(one.getInt("Face"));
			entry.fate = one.getInt("Fate");
			entry.vale = NbtUtils.readBlockPos(one, "Vale").orElse(null);
			entry.done = one.getInt("Done");
			all.entries.put(key(entry.x, entry.z), entry);
		}
		return all;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		ListTag list = new ListTag();
		for (Entry entry : entries.values()) {
			CompoundTag one = new CompoundTag();
			one.putInt("X", entry.x);
			one.putInt("Z", entry.z);
			one.put("Gate", NbtUtils.writeBlockPos(entry.gate));
			one.putInt("Face", entry.face.get2DDataValue());
			one.putInt("Fate", entry.fate);
			if (entry.vale != null) {
				one.put("Vale", NbtUtils.writeBlockPos(entry.vale));
			}
			one.putInt("Done", entry.done);
			list.add(one);
		}
		tag.put("Caverns", list);
		return tag;
	}
}
