package com.lostworld.entity;

import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.phys.Vec3;

/** Strolls as far as the size of the animal asks for; ten blocks is a single stride for the big ones. */
class RoamGoal extends RandomStrollGoal {
	RoamGoal(PathfinderMob mob, double speed, int interval) {
		super(mob, speed, interval, false);
	}

	/** A tame one keeps to its owner and does not wander off while they are away. */
	@Override
	public boolean canUse() {
		return !(mob instanceof Dinosaur one && one.ownerId() != null) && super.canUse();
	}

	@Override
	protected Vec3 getPosition() {
		int reach = (int) (14 + mob.getBbWidth() * 4);
		if (mob instanceof Dinosaur one && one.nest() != null && !one.nest().closerToCenterThan(mob.position(), 20)) {
			// Back to the eggs.
			Vec3 home = LandRandomPos.getPosTowards(mob, reach, 9, one.nest().getCenter());
			if (home != null) {
				return home;
			}
		}
		Vec3 far = mob.isInWaterOrBubble() ? LandRandomPos.getPos(mob, 24, 10) : LandRandomPos.getPos(mob, reach, 9);
		return far != null ? far : LandRandomPos.getPos(mob, 10, 7);
	}
}
