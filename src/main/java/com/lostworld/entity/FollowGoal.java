package com.lostworld.entity;

import java.util.EnumSet;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;

/** Keeps a hatched animal near its owner, or on the spot when it was told to wait. */
class FollowGoal extends Goal {
	private final Dinosaur dino;
	private int again;

	FollowGoal(Dinosaur dino) {
		this.dino = dino;
		setFlags(EnumSet.of(Flag.MOVE));
	}

	private double near() {
		return 5 + dino.getBbWidth() * 1.5;
	}

	@Override
	public boolean canUse() {
		if (dino.ownerId() == null) {
			return false;
		}
		LivingEntity owner = dino.bond().owner();
		return dino.bond().stays() || owner != null && !owner.isSpectator() && dino.distanceTo(owner) > near() + 5;
	}

	@Override
	public boolean canContinueToUse() {
		LivingEntity owner = dino.bond().owner();
		return dino.bond().stays() || owner != null && dino.distanceTo(owner) > near();
	}

	@Override
	public void start() {
		again = 0;
	}

	@Override
	public void stop() {
		dino.getNavigation().stop();
	}

	@Override
	public void tick() {
		LivingEntity owner = dino.bond().owner();
		if (dino.bond().stays() || owner == null || --again > 0) {
			return;
		}
		again = 5;
		if (dino.distanceTo(owner) > 48 && owner.onGround()) {
			dino.joinAt(owner.position());
		} else {
			dino.getNavigation().moveTo(owner, 1.35);
		}
	}
}
