package com.lostworld.entity;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The trap at the bottom of the chasm. It cannot move, so it brings its food to itself. */
public class Rootmaw extends Boss {
	/** Where roots are about to burst out of the ground, and when. */
	private Vec3 burst;
	private int burstAt;

	public Rootmaw(EntityType<? extends Rootmaw> type, Level level) {
		super(type, level, BossEvent.BossBarColor.PINK);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 24, 1));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, target -> target.distanceToSqr(this) < 22 * 22));
	}

	@Override
	protected Action special(double distance) {
		int roll = random.nextInt(10);
		if (distance < 6) {
			return roll < 7 ? Action.BITE : Action.TAIL;
		}
		return distance > 26 ? Action.NONE : roll < 4 ? Action.GRAB : roll < 7 ? Action.SPIT : Action.STOMP;
	}

	@Override
	protected void land(Action action) {
		LivingEntity target = getTarget();
		if (target == null) {
			return;
		}
		switch (action) {
			case SPIT -> {
				for (int i = enraged() ? -1 : 0; i <= (enraged() ? 1 : 0); i++) {
					SporeBomb bomb = new SporeBomb(level(), this);
					bomb.setPos(getX(), getY() + getBbHeight() * 0.9, getZ());
					Vec3 to = target.getEyePosition().subtract(bomb.position());
					bomb.shoot(to.x + i * to.z * 0.25, to.y + to.horizontalDistance() * 0.16, to.z - i * to.x * 0.25, 1.15F, 3);
					level().addFreshEntity(bomb);
				}
				playSound(SoundEvents.LLAMA_SPIT, 2F, 0.4F);
			}
			case STOMP -> {
				burst = target.position();
				burstAt = tickCount + 18;
				playSound(SoundEvents.ROOTED_DIRT_BREAK, 2F, 0.5F);
			}
			case GRAB -> target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 2));
			default -> super.land(action);
		}
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		ServerLevel server = (ServerLevel) level();
		BlockParticleOption soil = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MANGROVE_ROOTS.defaultBlockState());
		LivingEntity target = getTarget();
		int t = tickCount - actionStart;
		if (action() == Action.GRAB && target != null && t > Action.GRAB.hit && hasLineOfSight(target)) {
			Vec3 pull = position().add(0, 1, 0).subtract(target.position());
			if (pull.length() > 3) {
				Vec3 v = pull.normalize().scale(0.42);
				target.setDeltaMovement(v.x, Math.min(0.25, v.y + 0.08), v.z);
				target.hurtMarked = true;
			}
			for (double f = 0; f < 1; f += 0.08) {
				Vec3 p = target.position().add(pull.scale(f));
				server.sendParticles(soil, p.x, p.y + 0.6, p.z, 1, 0.1, 0.1, 0.1, 0);
			}
			if (t == Action.GRAB.length - 1 && isWithinMeleeAttackRange(target)) {
				doHurtTarget(target);
			}
		}
		if (burst != null) {
			server.sendParticles(soil, burst.x, burst.y + 0.1, burst.z, 12, 1, 0.1, 1, 0.1);
			if (tickCount >= burstAt) {
				for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(burst.add(0, 1, 0), 4, 4, 4), this::isPrey)) {
					victim.hurt(damageSources().mobAttack(this), 9);
					victim.setDeltaMovement(0, 0.8, 0);
					victim.hurtMarked = true;
				}
				server.sendParticles(soil, burst.x, burst.y + 1, burst.z, 120, 0.8, 1, 0.8, 0.3);
				playSound(SoundEvents.EVOKER_FANGS_ATTACK, 2F, 0.6F);
				burst = null;
			}
		}
	}

	@Override
	public void travel(Vec3 input) {
		super.travel(Vec3.ZERO);
		setDeltaMovement(0, getDeltaMovement().y, 0);
	}

	@Override
	protected boolean walks() {
		return false;
	}

	@Override
	protected boolean relocate(int from) {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public void push(Entity other) {
	}

	@Override
	public boolean canBeAffected(MobEffectInstance effect) {
		return !effect.is(MobEffects.POISON) && super.canBeAffected(effect);
	}
}
