package com.lostworld.block;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

import com.lostworld.LostWorld;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The eye of the whirl over the way down. Knows how high the funnel reaches, so that it can be drawn and can pull. */
public class MaelstromBlockEntity extends BlockEntity {
	private static final Set<MaelstromBlockEntity> LOADED = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));
	/** Blocks from the eye up to the top layer of the water. */
	private int rise = 14;

	public MaelstromBlockEntity(BlockPos pos, BlockState state) {
		super(LostWorld.MAELSTROM_ENTITY, pos, state);
	}

	/** Half the width of the funnel, 0 at the eye and 1 at the surface. */
	public static double radius(double t) {
		return 2.6 + 6.6 * Math.pow(Math.clamp(t, 0.0, 1.0), 1.7);
	}

	public int rise() {
		return rise;
	}

	public void rise(int blocks) {
		rise = blocks;
		setChanged();
	}

	/** Middle of the funnel this place is in, or null. */
	public static Vec3 near(Level level, BlockPos pos) {
		synchronized (LOADED) {
			for (MaelstromBlockEntity one : LOADED) {
				BlockPos eye = one.getBlockPos();
				if (one.getLevel() == level && !one.isRemoved() && Math.abs(eye.getX() - pos.getX()) < 12 && Math.abs(eye.getZ() - pos.getZ()) < 12) {
					return Vec3.atCenterOf(eye);
				}
			}
		}
		return null;
	}

	@Override
	public void setLevel(Level level) {
		super.setLevel(level);
		LOADED.add(this);
	}

	@Override
	public void setRemoved() {
		super.setRemoved();
		LOADED.remove(this);
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		tag.putInt("Rise", rise);
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		rise = Math.clamp(tag.getInt("Rise"), 4, 60);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveCustomOnly(registries);
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}
}
