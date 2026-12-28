package com.lostworld.entity;

import java.util.List;

import com.lostworld.Sounds;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Blind lord of the spore thicket. It knows nothing but sound: whoever stands still or creeps is not there for it, and a thrown stone is worth a look. */
public class Harker extends Hunter {
	private int silence;
	private int clicks;

	public Harker(EntityType<? extends Harker> type, Level level) {
		super(type, level);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(1, new StrikeGoal(this, 1.5));
		goalSelector.addGoal(2, new RoutineGoal(this));
		goalSelector.addGoal(3, new RoamGoal(this, 0.7, 60));
		targetSelector.addGoal(1, new HerdGuardGoal(this));
	}

	/** A noise at a place: every harker within reach comes to find out what it was. */
	public static void hear(Level level, Vec3 at, double loudness) {
		for (Harker one : level.getEntitiesOfClass(Harker.class, new AABB(at, at).inflate(loudness), Harker::isAlive)) {
			if (one.getTarget() == null) {
				one.call(at, 160);
				one.answer();
			}
		}
	}

	private void answer() {
		if (clicks <= 0) {
			clicks = 60;
			playSound(Sounds.HARKER_CLICK, 1.6F, 0.9F + random.nextFloat() * 0.2F);
		}
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		clicks--;
		LivingEntity target = getTarget();
		if (target != null) {
			// Quiet for three seconds and out of arm's reach: lost.
			boolean loud = Stealth.noise(target) > 0 && target.distanceTo(this) < 30 || target.hurtTime > 0 || target.distanceTo(this) < getBbWidth() + 1.6;
			silence = loud ? 0 : silence + 1;
			if (silence > 60) {
				call(target.position(), 100);
				setTarget(null);
				setLastHurtByMob(null);
			}
			return;
		}
		if (tickCount % 10 != 0) {
			return;
		}
		for (Player player : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(26, 12, 26), this::canAttack)) {
			double distance = player.distanceTo(this);
			double noise = Stealth.seen(player) == 0 ? 0 : Stealth.noise(player);
			if (noise > 0 && distance < noise * 1.1 || distance < getBbWidth() * 0.5 + 0.9) {
				silence = 0;
				setTarget(player);
				playSound(Sounds.HARKER_SCREAM, 2.4F, 1);
				return;
			}
			if (noise > 0 && distance < noise * 2) {
				call(player.position(), 100);
				answer();
			}
		}
		if (called() == null) {
			List<ItemEntity> fallen = level().getEntitiesOfClass(ItemEntity.class, getBoundingBox().inflate(18, 8, 18), item -> item.tickCount < 40 && item.onGround());
			if (!fallen.isEmpty()) {
				call(fallen.getFirst().position(), 140);
				answer();
			}
		}
	}

	/** Feels for the air with its ears while it listens. */
	@Override
	public void aiStep() {
		super.aiStep();
		if (level() instanceof ServerLevel server && called() != null && tickCount % 15 == 0) {
			server.sendParticles(ParticleTypes.NOTE, getX(), getY() + getBbHeight() + 0.4, getZ(), 1, 0.3, 0.1, 0.3, 0);
		}
	}
}
