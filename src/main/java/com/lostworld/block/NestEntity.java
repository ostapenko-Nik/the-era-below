package com.lostworld.block;

import java.util.List;
import java.util.UUID;

import com.lostworld.Homestead;
import com.lostworld.entity.Dinosaur;
import com.lostworld.item.Clutch;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Keeps an egg and counts the time until it hatches. Without an egg it looks out for a pair. */
public class NestEntity extends BlockEntity {
	/** Ten minutes; a third of that on something hot. */
	private static final int TIME = 12000;
	private static final int STEP = 20;
	private Clutch clutch;
	private UUID owner;
	private int time;
	private int courting;

	public NestEntity(BlockPos pos, BlockState state) {
		super(Homestead.NEST_ENTITY, pos, state);
	}

	public Clutch clutch() {
		return clutch;
	}

	public int percent() {
		return Math.min(100, time * 100 / TIME);
	}

	public boolean ready() {
		return time >= TIME;
	}

	public boolean warm() {
		return level != null && DinoEggBlock.warm(level, worldPosition);
	}

	/** Speeds the egg along, for tests. */
	public void hurry() {
		time = TIME;
	}

	public void lay(Clutch clutch, UUID owner) {
		this.clutch = clutch;
		this.owner = owner;
		time = 0;
		show(true);
	}

	public void clear() {
		clutch = null;
		time = 0;
		show(false);
	}

	private void show(boolean egg) {
		setChanged();
		if (level != null && getBlockState().getValue(NestBlock.EGG) != egg) {
			level.setBlockAndUpdate(worldPosition, getBlockState().setValue(NestBlock.EGG, egg));
		}
	}

	static void tick(Level level, BlockPos pos, BlockState state, NestEntity nest) {
		if ((level.getGameTime() + pos.asLong()) % STEP != 0 || !(level instanceof ServerLevel server)) {
			return;
		}
		if (nest.clutch == null) {
			nest.court(server);
			return;
		}
		if (nest.time < TIME) {
			nest.time += nest.warm() ? STEP * 3 : STEP;
			nest.setChanged();
			if (nest.time * 3 / TIME != (nest.time - STEP) * 3 / TIME) {
				server.playSound(null, pos, SoundEvents.SNIFFER_EGG_CRACK, SoundSource.BLOCKS, 1, 0.9F);
				server.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 8, 0.4, 0.3, 0.4, 0);
			}
			return;
		}
		// It waits until the one it will follow is there.
		Player parent = nest.owner == null ? server.getNearestPlayer(pos.getX(), pos.getY(), pos.getZ(), 48, false) : server.getPlayerByUUID(nest.owner);
		if (parent != null && !parent.isSpectator() && parent.distanceToSqr(pos.getCenter()) < 48 * 48) {
			Clutch born = nest.clutch;
			nest.clear();
			server.playSound(null, pos, SoundEvents.SNIFFER_EGG_HATCH, SoundSource.BLOCKS, 1.2F, 0.9F);
			Dinosaur.hatch(server, pos.above(), parent, born);
		}
	}

	/** Two of a kind that have eaten and trust the same person come together at the nest. */
	private void court(ServerLevel level) {
		List<Dinosaur> all = level.getEntitiesOfClass(Dinosaur.class, new AABB(worldPosition).inflate(12, 6, 12), one -> one.isAlive() && one.bond().courts());
		for (Dinosaur one : all) {
			for (Dinosaur other : all) {
				if (one == other || one.getType() != other.getType() || !one.ownerId().equals(other.ownerId())) {
					continue;
				}
				one.getLookControl().setLookAt(other);
				other.getLookControl().setLookAt(one);
				for (Dinosaur each : new Dinosaur[] {one, other}) {
					level.sendParticles(ParticleTypes.HEART, each.getX(), each.getY() + each.getBbHeight(), each.getZ(), 2, 0.5, 0.3, 0.5, 0);
				}
				if (++courting >= 5) {
					courting = 0;
					one.bond().pair(other, this);
				}
				return;
			}
		}
		courting = 0;
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		if (clutch != null) {
			Clutch.CODEC.encodeStart(NbtOps.INSTANCE, clutch).ifSuccess(value -> tag.put("Clutch", value));
			tag.putInt("Time", time);
			if (owner != null) {
				tag.putUUID("Owner", owner);
			}
		}
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		clutch = tag.contains("Clutch") ? Clutch.CODEC.parse(NbtOps.INSTANCE, tag.get("Clutch")).result().orElse(null) : null;
		time = tag.getInt("Time");
		owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
	}
}
