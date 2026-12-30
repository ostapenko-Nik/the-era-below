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
	private static final int FIVE = 5;
	private int code;
	private long[] levers = {};
	private boolean open;
	/** How the levers stood last time; -1 before the first look. */
	private int stood = -1;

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
		if (lock.open || level.getGameTime() % 10 != 0 || !(level instanceof ServerLevel server)) {
			return;
		}
		if (lock.levers.length != FIVE) {
			// A lock that has lost its memory still knows where it hangs.
			lock.levers = new long[FIVE];
			for (int i = 0; i < FIVE; i++) {
				lock.levers[i] = pos.offset(-6 + 3 * i, -3, 6).asLong();
			}
		}
		int now = 0;
		int code = 0;
		boolean eyes = true;
		for (int i = 0; i < FIVE; i++) {
			BlockPos at = BlockPos.of(lock.levers[i]);
			BlockPos over = pos.offset(-6 + 3 * i, 0, 14);
			if (!level.isLoaded(at) || !level.isLoaded(over)) {
				return;
			}
			BlockState lever = level.getBlockState(at);
			now |= lever.getBlock() instanceof LeverBlock && lever.getValue(LeverBlock.POWERED) ? 1 << i : 0;
			BlockState eye = level.getBlockState(over);
			eyes &= eye.is(LostWorld.STONE_EYE);
			code |= eye.is(LostWorld.STONE_EYE) && eye.getValue(StoneEyeBlock.LIT) ? 1 << i : 0;
		}
		// What the eyes in the flooded hall show counts, as long as all of them are there.
		if (!eyes) {
			code = lock.code;
		}
		if (now != code) {
			if (lock.stood >= 0 && lock.stood != now) {
				lock.answer(server, pos, FIVE - Integer.bitCount(now ^ code));
			}
			lock.stood = now;
			return;
		}
		lock.open = true;
		lock.setChanged();
		SealStoneBlock.open(server, pos.below(2));
	}

	/** Tells those in the hall how many levers stand right, and where to look. */
	private void answer(ServerLevel level, BlockPos pos, int right) {
		level.playSound(null, pos, net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, net.minecraft.sounds.SoundSource.BLOCKS, 2, 0.6F + right * 0.18F);
		level.sendParticles(net.minecraft.core.particles.ParticleTypes.GLOW, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 1.2, 3 + right * 5, 0.4, 0.4, 0.2, 0.02);
		for (net.minecraft.server.level.ServerPlayer player : level.getEntitiesOfClass(net.minecraft.server.level.ServerPlayer.class, new net.minecraft.world.phys.AABB(pos).inflate(16))) {
			player.displayClientMessage(net.minecraft.network.chat.Component.translatable("gui.lostworld.tide_lock", right, FIVE), true);
		}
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
