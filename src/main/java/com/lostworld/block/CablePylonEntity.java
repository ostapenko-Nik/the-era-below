package com.lostworld.block;

import java.util.ArrayList;
import java.util.List;

import com.lostworld.Expedition;
import com.lostworld.world.CableWays;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Tells the players which cables start here. What is true stands in {@link CableWays}. */
public class CablePylonEntity extends BlockEntity {
	/** Far ends of the cables. */
	public List<Vec3> ends = List.of();

	public CablePylonEntity(BlockPos pos, BlockState state) {
		super(Expedition.PYLON_ENTITY, pos, state);
	}

	static void tick(Level level, BlockPos pos, BlockState state, CablePylonEntity self) {
		if (level.getGameTime() % 20 == Math.floorMod(pos.hashCode(), 20)) {
			self.renew((ServerLevel) level);
		}
	}

	public void renew(ServerLevel level) {
		List<Vec3> now = CableWays.ends(level, worldPosition);
		if (!now.equals(ends)) {
			ends = now;
			setChanged();
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
		}
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		long[] all = new long[ends.size() * 3];
		for (int i = 0; i < ends.size(); i++) {
			all[i * 3] = Double.doubleToLongBits(ends.get(i).x);
			all[i * 3 + 1] = Double.doubleToLongBits(ends.get(i).y);
			all[i * 3 + 2] = Double.doubleToLongBits(ends.get(i).z);
		}
		tag.putLongArray("Ends", all);
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		long[] all = tag.getLongArray("Ends");
		List<Vec3> read = new ArrayList<>();
		for (int i = 0; i + 2 < all.length; i += 3) {
			read.add(new Vec3(Double.longBitsToDouble(all[i]), Double.longBitsToDouble(all[i + 1]), Double.longBitsToDouble(all[i + 2])));
		}
		ends = read;
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveWithoutMetadata(registries);
	}
}
