package com.lostworld.entity;

import com.lostworld.LostWorld;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A shark with a wheel of teeth in its lower jaw. It circles, comes in straight and saws; a hard blow on the snout while it saws shakes it off. */
public class Helicoprion extends SeaHunter {
	private int time;
	private boolean charging;
	/** Cuts left in this pass. */
	private int cuts;
	private int fed = 200;
	private int side = 1;

	public Helicoprion(EntityType<? extends Helicoprion> type, Level level) {
		super(type, level);
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		time++;
		fed--;
		if (tickCount % 10 == 0) {
			choose();
		}
		LivingEntity target = getTarget();
		if (target == null) {
			charging = false;
			cruise(0.22, surface() - 90, surface() - 8);
			face(5);
			return;
		}
		Vec3 prey = target.position().add(0, target.getBbHeight() * 0.5, 0);
		if (!charging) {
			Vec3 out = position().subtract(prey).multiply(1, 0.2, 1).normalize();
			steer(prey.add(out.scale(12)).add(out.z * 9 * side, 1, -out.x * 9 * side), 0.44, 0.09);
			face(9);
			if (time > 70 || horizontalCollision && time > 25) {
				charging = true;
				cuts = 3;
				time = 0;
			}
			return;
		}
		steer(prey, cuts < 3 ? 0.3 : 0.66, 0.16);
		face(14);
		double reach = getBbWidth() * 0.5 + 2.4;
		if (distanceToSqr(prey) < reach * reach && time % 7 == 0) {
			if (action() == Action.NONE) {
				act(Action.BITE);
			}
			saw(target);
		}
		if (cuts <= 0 || time > 100) {
			charging = false;
			side = -side;
			time = 0;
		}
	}

	private void saw(LivingEntity target) {
		cuts--;
		playSound(SoundEvents.UI_STONECUTTER_TAKE_RESULT, 1.4F, 0.6F);
		Vec3 at = target.position().add(0, target.getBbHeight() * 0.5, 0);
		((ServerLevel) level()).sendParticles(ParticleTypes.BUBBLE, at.x, at.y, at.z, 14, 0.4, 0.4, 0.4, 0.2);
		// Three quick cuts, each one felt.
		target.invulnerableTime = 0;
		target.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
		if (!target.isAlive()) {
			fed = 1600;
			setTarget(null);
		}
	}

	private void choose() {
		LivingEntity target = getTarget();
		if (target != null && !huntable(target, 44)) {
			setTarget(null);
			target = null;
		}
		if (target instanceof Player) {
			return;
		}
		Player player = swimmer(traits().sight());
		if (player != null) {
			setTarget(player);
			time = 20;
		} else if (target == null && fed <= 0) {
			for (Dinosaur one : level().getEntitiesOfClass(Dinosaur.class, getBoundingBox().inflate(28, 16, 28), one -> one.getType() == com.lostworld.Deep.ANOMALOCARIS || one.getType() == LostWorld.AMMONITE)) {
				if (huntable(one, 28) && (getTarget() == null || distanceToSqr(one) < distanceToSqr(getTarget()))) {
					setTarget(one);
				}
			}
			fed = 100;
		}
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		boolean hurt = super.hurt(source, amount);
		Entity by = source.getEntity();
		if (hurt && by instanceof LivingEntity attacker && canAttack(attacker) && !(attacker instanceof Player player && player.isCreative())) {
			setTarget(attacker);
			if (charging && cuts < 3 && amount >= 6) {
				cuts = 0;
				setDeltaMovement(position().subtract(attacker.position()).normalize().scale(0.8));
			}
		}
		return hurt;
	}
}
