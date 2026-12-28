package com.lostworld.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A walking garden. Lets anyone pass who leaves her eggs alone. */
public class MossMatriarch extends Boss {
	public MossMatriarch(EntityType<? extends MossMatriarch> type, Level level) {
		super(type, level, BossEvent.BossBarColor.GREEN);
	}

	/** Called when a player breaks an egg. */
	public static void avenge(Level level, Vec3 egg, Player thief) {
		if (thief.isCreative() || thief.isSpectator()) {
			return;
		}
		for (MossMatriarch mother : level.getEntitiesOfClass(MossMatriarch.class, net.minecraft.world.phys.AABB.ofSize(egg, 128, 48, 128))) {
			mother.setTarget(thief);
			mother.act(Action.ROAR);
		}
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(1, new StrikeGoal(this, 1.5));
		goalSelector.addGoal(2, new RandomStrollGoal(this, 0.7, 240));
		goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 24));
		goalSelector.addGoal(4, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
	}

	@Override
	protected Action special(double distance) {
		int roll = random.nextInt(10);
		if (distance < 8) {
			return roll < 5 ? Action.STOMP : roll < 8 ? Action.TAIL : Action.SPIT;
		}
		return distance < 28 ? Action.SPIT : Action.NONE;
	}

	@Override
	protected void land(Action action) {
		super.land(action);
		LivingEntity target = getTarget();
		if (action == Action.SPIT && target != null) {
			int clouds = enraged() ? 4 : 2;
			for (int i = 0; i < clouds; i++) {
				cloud(target.position().add((random.nextDouble() - 0.5) * 3 * i, 0.1, (random.nextDouble() - 0.5) * 3 * i));
			}
			playSound(SoundEvents.PUFFER_FISH_BLOW_UP, 2F, 0.5F);
		}
	}

	private void cloud(Vec3 at) {
		AreaEffectCloud cloud = new AreaEffectCloud(level(), at.x, at.y, at.z);
		cloud.setOwner(this);
		cloud.setParticle(ParticleTypes.SPORE_BLOSSOM_AIR);
		cloud.setRadius(3);
		cloud.setWaitTime(15);
		cloud.setDuration(140);
		cloud.setRadiusPerTick(-0.01F);
		cloud.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 1));
		cloud.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
		level().addFreshEntity(cloud);
	}

	@Override
	public boolean canBeAffected(MobEffectInstance effect) {
		return !effect.is(MobEffects.POISON) && !effect.is(MobEffects.MOVEMENT_SLOWDOWN) && super.canBeAffected(effect);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (level().isClientSide && random.nextInt(3) == 0) {
			level().addParticle(ParticleTypes.SPORE_BLOSSOM_AIR, getRandomX(0.8), getY() + getBbHeight(), getRandomZ(0.8), 0, 0, 0);
		}
	}
}
