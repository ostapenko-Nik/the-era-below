package com.lostworld.entity;

import java.util.EnumSet;

import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.phys.Vec3;

/** Runs from a stronger dinosaur until it is out of reach, or turns at bay when there is no way out. */
class FleeGoal extends Goal {
	private final Dinosaur dino;
	private int trapped;

	FleeGoal(Dinosaur dino) {
		this.dino = dino;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		return dino.rivalry().fleeing();
	}

	@Override
	public void start() {
		trapped = 0;
	}

	@Override
	public void stop() {
		dino.getNavigation().stop();
	}

	@Override
	public void tick() {
		Dinosaur foe = dino.rivalry().foe();
		if (foe == null) {
			return;
		}
		dino.getNavigation().setSpeedModifier(dino.rivalry().pace());
		if (!dino.getNavigation().isDone()) {
			return;
		}
		Vec3 away = LandRandomPos.getPosAway(dino, 26, 9, foe.position());
		if (away == null || !dino.getNavigation().moveTo(away.x, away.y, away.z, dino.rivalry().pace())) {
			if (++trapped > 14 && foe.distanceToSqr(dino) < 14 * 14) {
				dino.rivalry().corner();
			}
		} else {
			trapped = 0;
		}
	}
}
