package com.lostworld.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Meat eaters. They roar at what they have spotted, then run it down. */
public class Hunter extends Dinosaur {
	public Hunter(EntityType<? extends Hunter> type, Level level) {
		super(type, level);
		xpReward = 15;
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(0, new FleeGoal(this));
		goalSelector.addGoal(1, new StrikeGoal(this, 1.45));
		goalSelector.addGoal(2, new FollowGoal(this));
		goalSelector.addGoal(2, new RoutineGoal(this));
		goalSelector.addGoal(3, new RoamGoal(this, 0.8, 75));
		goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 20));
		goalSelector.addGoal(4, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HerdGuardGoal(this));
		// Only hunts what comes close and can be seen, so sneaking through the ferns works.
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, target -> {
			double sight = traits().sight() * Stealth.seen(target);
			if (level() instanceof net.minecraft.server.level.ServerLevel server) {
				// Hunger makes bold, and the night belongs to some of them.
				sight *= (nocturnal() && server.isNight() ? 1.35 : 1) * (com.lostworld.world.Season.hungry(server, blockPosition()) ? 1.4 : 1);
			}
			return target.distanceToSqr(this) < sight * sight;
		}));
	}

	@Override
	public void setTarget(LivingEntity target) {
		boolean fresh = getTarget() == null && target != null;
		super.setTarget(target);
		if (fresh && target instanceof Player && !level().isClientSide && action() == Action.NONE && distanceToSqr(target) > 60) {
			act(Action.ROAR);
		}
	}

	@Override
	public boolean isImmobile() {
		return super.isImmobile() || action() == Action.ROAR || action() == Action.GRAZE;
	}
}
