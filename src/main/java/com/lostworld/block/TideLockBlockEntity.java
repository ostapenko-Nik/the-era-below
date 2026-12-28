package com.lostworld.block;

import com.lostworld.LostWorld;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Knows where the levers are and which of them have to be thrown. */
public class TideLockBlockEntity extends BlockEntity {
	private int code;
	private long[] levers = {};
	private boolean open;

	public TideLockBlockEntity(BlockPos pos, BlockState state) {
		super(LostWorld.TIDE_LOCK_ENTITY, pos, state);
	}

	/** @param code one bit for each lever, the first one lowest */
	public void set(int code, BlockPos... levers) {
		this.code = code;
		this.levers = java.util.Arrays.stream(levers).mapToLong(BlockPos::asLong).toArray();
		setChanged();
	}

	static void tick(Level level, BlockPos pos, BlockState state, TideLockBlockEntity lock) {
		if (lock.open || lock.levers.length == 0 || level.getGameTime() % 10 != 0 || !(level instanceof ServerLevel server)) {
			return;
		}
		for (int i = 0; i < lock.levers.length; i++) {
			BlockPos at = BlockPos.of(lock.levers[i]);
			if (!level.isLoaded(at)) {
				return;
			}
			BlockState lever = level.getBlockState(at);
			boolean on = lever.getBlock() instanceof LeverBlock && lever.getValue(LeverBlock.POWERED);
			if (on != ((lock.code >> i & 1) == 1)) {
				return;
			}
		}
		lock.open = true;
		lock.setChanged();
		SealStoneBlock.open(server, pos.below(2));
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		tag.putInt("Code", code);
		tag.putLongArray("Levers", levers);
		tag.putBoolean("Open", open);
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		code = tag.getInt("Code");
		levers = tag.getLongArray("Levers");
		open = tag.getBoolean("Open");
	}
}
