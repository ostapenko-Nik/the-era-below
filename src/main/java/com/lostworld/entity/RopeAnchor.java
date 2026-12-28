package com.lostworld.entity;

import com.lostworld.LostWorld;
import com.lostworld.mixin.ServerGamePacketListenerAccessor;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The hook of a swinging rope, stuck in the rock. The swing itself is worked out on the owner's side, see RopeSwing. */
public class RopeAnchor extends Entity {
	public static final double RANGE = 48;
	private static final EntityDataAccessor<Integer> HOLDER = SynchedEntityData.defineId(RopeAnchor.class, EntityDataSerializers.INT);

	public RopeAnchor(EntityType<? extends RopeAnchor> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	public static RopeAnchor of(Player player) {
		return player.level().getEntitiesOfClass(RopeAnchor.class, player.getBoundingBox().inflate(RANGE + 24), one -> one.isAlive() && one.entityData.get(HOLDER) == player.getId()).stream().findFirst().orElse(null);
	}

	public static void cast(Player player, Vec3 at) {
		RopeAnchor anchor = new RopeAnchor(LostWorld.ROPE_ANCHOR, player.level());
		anchor.setPos(at.x, at.y, at.z);
		anchor.entityData.set(HOLDER, player.getId());
		player.level().addFreshEntity(anchor);
	}

	public Player holder() {
		return level().getEntity(entityData.get(HOLDER)) instanceof Player player ? player : null;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(HOLDER, 0);
	}

	private boolean rock() {
		AABB box = AABB.ofSize(position(), 0.5, 0.5, 0.5);
		for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
			if (!level().getBlockState(pos).getCollisionShape(level(), pos).isEmpty()) {
				return true;
			}
		}
		return false;
	}

	@Override
	public void tick() {
		if (level().isClientSide) {
			return;
		}
		Player player = holder();
		if (player == null || !player.isAlive() || player.isSpectator() || player.isPassenger() || !player.isHolding(LostWorld.ROPE_HOOK) || player.distanceToSqr(this) > (RANGE + 20) * (RANGE + 20)
			|| tickCount % 5 == 0 && !rock()) {
			playSound(SoundEvents.CHAIN_BREAK, 0.8F, 1.2F);
			discard();
			return;
		}
		player.resetFallDistance();
		if (player instanceof ServerPlayer server && server.connection != null) {
			// Hanging still in mid-air is not cheating.
			((ServerGamePacketListenerAccessor) server.connection).lostworld$setAboveGroundTickCount(0);
		}
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 128 * 128;
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
	}
}
