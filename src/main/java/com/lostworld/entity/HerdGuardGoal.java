package com.lostworld.entity;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;

/** Strikes back together with its own species. Nobody interferes in a duel between two of a kind. */
class HerdGuardGoal extends HurtByTargetGoal {
	HerdGuardGoal(Dinosaur dino) {
		super(dino);
		setAlertOthers();
	}

	@Override
	protected void alertOthers() {
		LivingEntity attacker = mob.getLastHurtByMob();
		if (attacker != null && attacker.getType() != mob.getType()) {
			super.alertOthers();
		}
	}

	@Override
	protected void alertOther(Mob other, LivingEntity target) {
		if (other.getType() == mob.getType() && other != target) {
			super.alertOther(other, target);
		}
	}
}
