package com.lostworld.entity;

import java.util.List;

import com.lostworld.LostWorld;

import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Plant eaters: peaceful, but whoever hurts one answers to the herd. */
public class Grazer extends Dinosaur {
	public Grazer(EntityType<? extends Grazer> type, Level level) {
		super(type, level);
		xpReward = 8;
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(0, new FleeGoal(this));
		goalSelector.addGoal(1, new StrikeGoal(this, 1.5));
		goalSelector.addGoal(2, new FollowGoal(this));
		goalSelector.addGoal(2, new RoutineGoal(this));
		goalSelector.addGoal(3, new RoamGoal(this, 1, 75));
		goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 14));
		goalSelector.addGoal(4, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HerdGuardGoal(this));
	}

	@Override
	public boolean eats(ItemStack stack) {
		return stack.is(ItemTags.COW_FOOD) || stack.is(ItemTags.LEAVES) || stack.is(ItemTags.HORSE_FOOD) || stack.is(LostWorld.HORSETAIL.asItem()) || stack.is(LostWorld.GIANT_FERN.asItem());
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (getTarget() != null || isVehicle() || snared() || action() != Action.NONE || tickCount % 40 != 0) {
			return;
		}
		if (random.nextInt(6) == 0 && getNavigation().isDone()) {
			act(Action.GRAZE);
		} else if (random.nextInt(5) == 0) {
			// Stragglers drift back to the herd.
			List<Grazer> herd = level().getEntitiesOfClass(Grazer.class, getBoundingBox().inflate(40, 12, 40), other -> other != this && other.getType() == getType());
			if (!herd.isEmpty() && herd.stream().noneMatch(other -> other.distanceToSqr(this) < 200)) {
				getNavigation().moveTo(herd.getFirst(), 1);
			}
		}
	}

	@Override
	public boolean isImmobile() {
		return super.isImmobile() || action() == Action.GRAZE;
	}

	@Override
	public int getMaxHeadYRot() {
		return 40;
	}
}
