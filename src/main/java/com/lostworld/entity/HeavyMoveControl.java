package com.lostworld.entity;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.MoveControl;

/** Turns at the rate the size of the body allows and slows down in sharp bends, instead of spinning on the spot. */
class HeavyMoveControl extends MoveControl {
	HeavyMoveControl(Mob mob) {
		super(mob);
	}

	@Override
	protected float rotlerp(float from, float to, float most) {
		return super.rotlerp(from, to, Math.min(most, Mth.clamp(24 / mob.getBbWidth(), 5, 24)));
	}

	@Override
	public void tick() {
		boolean moving = operation == Operation.MOVE_TO;
		double dx = wantedX - mob.getX();
		double dz = wantedZ - mob.getZ();
		super.tick();
		if (moving && dx * dx + dz * dz > 0.01) {
			float off = Math.abs(Mth.wrapDegrees((float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90 - mob.getYRot()));
			if (off > 35) {
				mob.setSpeed(mob.getSpeed() * (off > 90 ? 0.15F : 0.45F));
			}
		}
	}
}
