package com.lostworld.entity;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.phys.Vec3;

/** Creeps over the bottom of the sea, a few steps at a time, and hurries off when somebody comes too close. */
public class Trilobite extends Dinosaur {
	private float heading;
	private int walk;
	private double pace;

	public Trilobite(EntityType<? extends Trilobite> type, Level level) {
		super(type, level);
		xpReward = 1;
	}

	@Override
	protected void registerGoals() {
	}

	@Override
	protected boolean walks() {
		return false;
	}

	@Override
	public boolean isPushedByFluid() {
		return false;
	}

	@Override
	public boolean checkSpawnObstruction(LevelReader level) {
		return level.isUnobstructed(this);
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (--walk <= 0 || horizontalCollision && random.nextInt(8) == 0) {
			walk = 30 + random.nextInt(90);
			heading = random.nextFloat() * 360;
			pace = random.nextInt(3) == 0 ? 0 : 0.035;
		}
		if (tickCount % 10 == 0) {
			Player near = level().getNearestPlayer(this, 5);
			if (near != null && !near.isSpectator()) {
				heading = (float) (Mth.atan2(getZ() - near.getZ(), getX() - near.getX()) * Mth.RAD_TO_DEG) - 90;
				walk = 25;
				pace = 0.11;
			}
		}
		setYRot(Mth.approachDegrees(getYRot(), heading, 9));
		yBodyRot = yHeadRot = getYRot();
	}

	@Override
	public void travel(Vec3 input) {
		if (!isControlledByLocalInstance() || frozen()) {
			return;
		}
		Vec3 way = Vec3.directionFromRotation(0, getYRot()).scale(pace);
		Vec3 v = getDeltaMovement();
		setDeltaMovement(Mth.lerp(0.3, v.x, way.x), Math.max(v.y - (isInWater() ? 0.02 : 0.07), isInWater() ? -0.12 : -1), Mth.lerp(0.3, v.z, way.z));
		move(MoverType.SELF, getDeltaMovement());
		if (onGround()) {
			setDeltaMovement(getDeltaMovement().multiply(1, 0, 1));
		}
		calculateEntityAnimation(false);
	}
}
