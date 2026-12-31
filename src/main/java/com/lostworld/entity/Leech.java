package com.lostworld.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Has bitten into the back of a {@link Leviathan} and moves with it. */
public class Leech extends Entity {
	private static final EntityDataAccessor<Integer> HOST = SynchedEntityData.defineId(Leech.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> INDEX = SynchedEntityData.defineId(Leech.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> SWOLLEN = SynchedEntityData.defineId(Leech.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Integer> HURT = SynchedEntityData.defineId(Leech.class, EntityDataSerializers.INT);
	/** Ticks to its next strike. */
	int pause;
	/** Red for a moment after a blow; for the client. */
	public int flash;
	public float bulge;
	public float bulgeO;

	public Leech(EntityType<? extends Leech> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	void bind(Leviathan host, int index) {
		entityData.set(HOST, host.getId());
		entityData.set(INDEX, index);
		setPos(host.spot(index));
	}

	void swell(boolean on) {
		entityData.set(SWOLLEN, on);
	}

	public int index() {
		return entityData.get(INDEX);
	}

	public boolean queen() {
		return index() == Leviathan.QUEEN;
	}

	public Leviathan host() {
		return level().getEntity(entityData.get(HOST)) instanceof Leviathan host ? host : null;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(HOST, 0);
		builder.define(INDEX, 0);
		builder.define(SWOLLEN, false);
		builder.define(HURT, 0);
	}

	@Override
	public net.minecraft.world.entity.EntityDimensions getDimensions(net.minecraft.world.entity.Pose pose) {
		return queen() ? super.getDimensions(pose).scale(1.6F) : super.getDimensions(pose);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (INDEX.equals(key)) {
			refreshDimensions();
		}
		if (HURT.equals(key) && entityData.get(HURT) > 0) {
			flash = 8;
		}
	}

	@Override
	public void tick() {
		super.tick();
		Leviathan host = host();
		if (level().isClientSide) {
			flash = Math.max(0, flash - 1);
			bulgeO = bulge;
			bulge += ((entityData.get(SWOLLEN) ? 1 : 0) - bulge) * 0.25F;
			if (host != null) {
				Vec3 at = host.spot(index());
				setPos(at.x, at.y, at.z);
				setYRot(host.getYRot());
			}
		} else if (host == null || host.isRemoved()) {
			discard();
		}
	}

	/** Its place follows from the beast it sits on. */
	@Override
	public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps) {
		if (host() == null) {
			setPos(x, y, z);
		}
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		Leviathan host = host();
		if (level().isClientSide || host == null || source.getEntity() == null) {
			return false;
		}
		boolean hit = host.struck(index(), source, amount);
		if (hit) {
			entityData.set(HURT, entityData.get(HURT) + 1);
		}
		return hit;
	}

	@Override
	public boolean isPickable() {
		return !isRemoved();
	}

	@Override
	public boolean canUsePortal(boolean allowPassengers) {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
	}
}
