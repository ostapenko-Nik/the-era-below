package com.lostworld.entity;

import com.lostworld.item.GliderItem;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A hoop of wind. Whoever flies through is carried on faster. Lasts only as long as the race it belongs to. */
public class WindRing extends Entity {
	public static final double RADIUS = 4.6;
	private static final EntityDataAccessor<Boolean> NEXT = SynchedEntityData.defineId(WindRing.class, EntityDataSerializers.BOOLEAN);
	/** Client side: the player at this machine has just been through. */
	private boolean used;

	public WindRing(EntityType<? extends WindRing> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(NEXT, false);
	}

	/** The one to fly through now, not the one after it. */
	public boolean next() {
		return entityData.get(NEXT);
	}

	void setNext(boolean next) {
		entityData.set(NEXT, next);
	}

	public Vec3 middle() {
		return position();
	}

	@Override
	public void tick() {
		super.tick();
		if (!level().isClientSide) {
			return;
		}
		if (next() && tickCount % 2 == 0) {
			double a = random.nextDouble() * Math.PI * 2;
			Vec3 side = Vec3.directionFromRotation(0, getYRot() + 90).scale(Math.cos(a) * RADIUS).add(0, Math.sin(a) * RADIUS, 0);
			Vec3 way = Vec3.directionFromRotation(0, getYRot()).scale(0.25);
			level().addParticle(ParticleTypes.CLOUD, getX() + side.x, getY() + side.y, getZ() + side.z, way.x, way.y, way.z);
		}
		for (Player player : level().players()) {
			if (!player.isLocalPlayer()) {
				continue;
			}
			double far = player.getRootVehicle().position().add(0, 1, 0).distanceTo(middle());
			if (!used && far < RADIUS + 0.6) {
				used = true;
				push(player);
			} else if (far > RADIUS * 2) {
				used = false;
			}
		}
	}

	private void push(Player player) {
		if (player.getVehicle() instanceof Pteranodon mount) {
			mount.gust(0.7);
		} else if (GliderItem.gliding(player)) {
			Vec3 way = Vec3.directionFromRotation(0, player.getYRot());
			// A glider only ever sinks: the wind gives back the height the way to the next ring will cost.
			player.setDeltaMovement(way.x * 1.5, 1.05, way.z * 1.5);
		} else {
			return;
		}
		player.playSound(SoundEvents.BREEZE_JUMP, 1, 1.2F);
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 220 * 220;
	}

	@Override
	public AABB getBoundingBoxForCulling() {
		return getBoundingBox().inflate(RADIUS + 1);
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
	}
}
