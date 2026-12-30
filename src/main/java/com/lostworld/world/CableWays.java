package com.lostworld.world;

import java.util.ArrayList;
import java.util.List;

import com.lostworld.Expedition;
import com.lostworld.Homestead;
import com.lostworld.block.CablePylonBlock;
import com.lostworld.block.CablePylonEntity;
import com.lostworld.entity.CableCabin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** All cable ways of a dimension: between which two pylons they run and which cabin belongs to them. */
public final class CableWays extends SavedData {
	public static final int LONGEST = 160;
	private static final int SHORTEST = 5;
	/** Two for each pylon, so that ways can be chained. */
	private static final int MOST = 2;

	/** From wheel to wheel. The number of a cabin that was replaced is out of date. */
	public static final class Way {
		public int id;
		public BlockPos a;
		public BlockPos b;
		public Vec3 from;
		public Vec3 to;
		public int cabin;
	}

	private final List<Way> ways = new ArrayList<>();
	private int count;

	private CableWays() {
	}

	private static CableWays of(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(new Factory<>(CableWays::new, CableWays::load, null), "lostworld_cables");
	}

	public static Way get(ServerLevel level, int id) {
		for (Way way : of(level).ways) {
			if (way.id == id) {
				return way;
			}
		}
		return null;
	}

	public static List<Vec3> ends(ServerLevel level, BlockPos foot) {
		List<Vec3> all = new ArrayList<>();
		for (Way way : of(level).ways) {
			if (way.a.equals(foot)) {
				all.add(way.to);
			} else if (way.b.equals(foot)) {
				all.add(way.from);
			}
		}
		return all;
	}

	/** How much the cable hangs through in its middle. */
	public static double sag(Vec3 from, Vec3 to) {
		return Math.min(3.5, to.subtract(from).horizontalDistance() * 0.022);
	}

	/** A place on the cable, t from 0 to 1. */
	public static Vec3 on(Vec3 from, Vec3 to, double t) {
		return from.lerp(to, t).add(0, -4 * sag(from, to) * t * (1 - t), 0);
	}

	/** Strings a cable between two pylons. Null if it worked, or what is in the way. */
	public static Component join(ServerLevel level, BlockPos a, BlockPos b) {
		BlockState one = level.getBlockState(a);
		BlockState two = level.getBlockState(b);
		if (!one.is(Expedition.PYLON) || !two.is(Expedition.PYLON) || a.equals(b)) {
			return Component.translatable("gui.lostworld.cable.lost");
		}
		Vec3 from = CablePylonBlock.wheel(a, one.getValue(CablePylonBlock.FACING));
		Vec3 to = CablePylonBlock.wheel(b, two.getValue(CablePylonBlock.FACING));
		double length = from.distanceTo(to);
		if (length < SHORTEST || length > LONGEST) {
			return Component.translatable("gui.lostworld.cable.length", (int) length, SHORTEST, LONGEST);
		}
		CableWays all = of(level);
		int atA = 0;
		int atB = 0;
		for (Way way : all.ways) {
			atA += way.a.equals(a) || way.b.equals(a) ? 1 : 0;
			atB += way.a.equals(b) || way.b.equals(b) ? 1 : 0;
			if (way.a.equals(a) && way.b.equals(b) || way.a.equals(b) && way.b.equals(a)) {
				return Component.translatable("gui.lostworld.cable.there");
			}
		}
		if (atA >= MOST || atB >= MOST) {
			return Component.translatable("gui.lostworld.cable.full");
		}
		// The cabin has to fit through everywhere.
		for (double s = 0; s <= length; s += 0.5) {
			AABB room = CableCabin.room(on(from, to, s / length)).deflate(0.12);
			for (BlockPos pos : BlockPos.betweenClosed(Mth.floor(room.minX), Mth.floor(room.minY), Mth.floor(room.minZ), Mth.floor(room.maxX), Mth.floor(room.maxY), Mth.floor(room.maxZ))) {
				BlockState there = level.getBlockState(pos);
				if (!there.is(Expedition.PYLON) && there.getCollisionShape(level, pos).toAabbs().stream().anyMatch(box -> box.move(pos).intersects(room))) {
					return Component.translatable("gui.lostworld.cable.blocked", there.getBlock().getName(), pos.getX(), pos.getY(), pos.getZ());
				}
			}
		}
		Way way = new Way();
		way.id = ++all.count;
		way.a = a.immutable();
		way.b = b.immutable();
		way.from = from;
		way.to = to;
		all.ways.add(way);
		all.cabin(level, way, 0);
		all.setDirty();
		renew(level, way);
		return null;
	}

	private void cabin(ServerLevel level, Way way, double at) {
		way.cabin++;
		setDirty();
		CableCabin cabin = Expedition.CABIN.create(level);
		cabin.hang(way, at);
		level.addFreshEntity(cabin);
	}

	private static void renew(ServerLevel level, Way way) {
		for (BlockPos foot : new BlockPos[] {way.a, way.b}) {
			if (level.isLoaded(foot) && level.getBlockEntity(foot) instanceof CablePylonEntity pylon) {
				pylon.renew(level);
			}
		}
	}

	/** Somebody at a pylon wants to ride. */
	public static void call(ServerPlayer player, BlockPos foot) {
		ServerLevel level = player.serverLevel();
		CableWays all = of(level);
		boolean any = false;
		for (Way way : all.ways) {
			if (!way.a.equals(foot) && !way.b.equals(foot)) {
				continue;
			}
			any = true;
			CableCabin cabin = null;
			for (Entity one : level.getEntitiesOfClass(CableCabin.class, new AABB(way.from, way.to).inflate(6))) {
				if (((CableCabin) one).way() == way.id && ((CableCabin) one).number() == way.cabin) {
					cabin = (CableCabin) one;
				}
			}
			double end = way.a.equals(foot) ? 0 : 1;
			if (cabin == null) {
				// Too far away to be loaded: a new one takes over here.
				all.cabin(level, way, end);
				player.displayClientMessage(Component.translatable("gui.lostworld.cable.here"), true);
			} else if (cabin.at(end)) {
				player.displayClientMessage(Component.translatable("gui.lostworld.cable.here"), true);
			} else if (cabin.isVehicle()) {
				player.displayClientMessage(Component.translatable("gui.lostworld.cable.busy"), true);
			} else {
				cabin.send(end);
				player.displayClientMessage(Component.translatable("gui.lostworld.cable.comes"), true);
				level.playSound(null, foot, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 1, 1.4F);
			}
		}
		if (!any) {
			player.displayClientMessage(Component.translatable("gui.lostworld.cable.none"), true);
		}
	}

	/** A pylon is gone, and its cables with it. */
	public static void cut(ServerLevel level, BlockPos foot) {
		CableWays all = of(level);
		for (Way way : List.copyOf(all.ways)) {
			if (way.a.equals(foot) || way.b.equals(foot)) {
				all.ways.remove(way);
				all.setDirty();
				Block.popResource(level, foot, new net.minecraft.world.item.ItemStack(Expedition.SPOOL));
				renew(level, way);
			}
		}
	}

	/** Whoever has crossed something for the first time. */
	public static void arrived(ServerPlayer player, int blocks) {
		Station.rode(player, blocks);
		if (blocks >= 40) {
			Homestead.award(player, "cable", "done");
		}
	}

	private static CableWays load(CompoundTag tag, HolderLookup.Provider registries) {
		CableWays all = new CableWays();
		all.count = tag.getInt("Count");
		for (Tag each : tag.getList("Ways", Tag.TAG_COMPOUND)) {
			CompoundTag one = (CompoundTag) each;
			Way way = new Way();
			way.id = one.getInt("Id");
			way.cabin = one.getInt("Cabin");
			way.a = BlockPos.of(one.getLong("A"));
			way.b = BlockPos.of(one.getLong("B"));
			way.from = vec(one, "From");
			way.to = vec(one, "To");
			all.ways.add(way);
		}
		return all;
	}

	private static Vec3 vec(CompoundTag tag, String name) {
		return new Vec3(tag.getDouble(name + "X"), tag.getDouble(name + "Y"), tag.getDouble(name + "Z"));
	}

	private static void vec(CompoundTag tag, String name, Vec3 v) {
		tag.putDouble(name + "X", v.x);
		tag.putDouble(name + "Y", v.y);
		tag.putDouble(name + "Z", v.z);
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		tag.putInt("Count", count);
		ListTag list = new ListTag();
		for (Way way : ways) {
			CompoundTag one = new CompoundTag();
			one.putInt("Id", way.id);
			one.putInt("Cabin", way.cabin);
			one.putLong("A", way.a.asLong());
			one.putLong("B", way.b.asLong());
			vec(one, "From", way.from);
			vec(one, "To", way.to);
			list.add(one);
		}
		tag.put("Ways", list);
		return tag;
	}
}
