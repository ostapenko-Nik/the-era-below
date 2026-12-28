package com.lostworld.entity;

import com.lostworld.LostWorld;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Runs, leaps and flutters a few blocks, but does not truly fly. Shy of anyone who does not crouch. */
public class Archaeopteryx extends Grazer {
	/** Client side: how far the wings are spread, now and one tick ago. */
	public float spread;
	public float spreadBefore;

	public Archaeopteryx(EntityType<? extends Archaeopteryx> type, Level level) {
		super(type, level);
		xpReward = 2;
	}

	@Override
	protected void registerGoals() {
		super.registerGoals();
		goalSelector.addGoal(1, new AvoidEntityGoal<>(this, Player.class, one -> ownerId() == null, 8, 1.3, 1.7, one -> !one.isCrouching() && !one.isSpectator()));
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (level().isClientSide) {
			spreadBefore = spread;
			spread += ((onGround() || isInWater() ? 0 : 1) - spread) * 0.35F;
			return;
		}
		if (frozen()) {
			return;
		}
		Vec3 v = getDeltaMovement();
		if (!onGround() && v.y < -0.09) {
			setDeltaMovement(v.x * 1.05, v.y * 0.62, v.z * 1.05);
		} else if (onGround() && action() == Action.NONE && random.nextInt(getNavigation().isInProgress() ? 40 : 260) == 0) {
			Vec3 way = Vec3.directionFromRotation(0, getYRot()).scale(0.42);
			setDeltaMovement(way.x, 0.62, way.z);
			hasImpulse = true;
			playSound(net.minecraft.sounds.SoundEvents.PARROT_FLY, 0.6F, 1.1F);
		}
	}

	@Override
	public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	protected void playStepSound(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
		playSound(net.minecraft.sounds.SoundEvents.CHICKEN_STEP, 0.15F, 1);
	}

	@Override
	public boolean eats(net.minecraft.world.item.ItemStack stack) {
		return super.eats(stack) || stack.is(net.minecraft.tags.ItemTags.CHICKEN_FOOD) || stack.is(LostWorld.DINO_MEAT);
	}
}
