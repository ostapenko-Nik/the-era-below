package com.lostworld.entity;

import com.lostworld.LostWorld;
import com.lostworld.Sounds;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Lives in the Abyss and comes up along its walls. Takes hold of swimmers and boats and goes down with them; enough blows make it let
 * go. Of everything in the sea it fears only the Deep Maw, and fights it on sight.
 */
public class GiantSquid extends SeaHunter {
	/** Damage that makes it let go. */
	private static final float GRIP = 14;
	private static final int HOLD = 110;
	private LivingEntity held;
	private int holding;
	private float wrung;
	private int pause = 60;
	/** Ticks of flight in a cloud of its own ink. */
	private int away;
	private boolean inked;

	public GiantSquid(EntityType<? extends GiantSquid> type, Level level) {
		super(type, level);
		xpReward = 60;
	}

	public LivingEntity held() {
		return held;
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		pause--;
		if (away > 0) {
			away--;
			release();
			Vec3 from = getTarget() == null ? position().add(getLookAngle()) : getTarget().position();
			steer(position().add(position().subtract(from).normalize().scale(20)).add(0, -9, 0), 0.75, 0.12);
			face(9);
			if (away == 0) {
				setTarget(null);
				pause = 400;
			}
			return;
		}
		if (held != null) {
			drag();
			return;
		}
		if (tickCount % 10 == 0) {
			choose();
		}
		LivingEntity target = getTarget();
		if (target == null) {
			cruise(0.16, surface() - 88, surface() - 22);
			face(4);
			return;
		}
		Vec3 prey = target.position().add(0, target.getBbHeight() * 0.4, 0);
		double distance = Math.sqrt(distanceToSqr(prey));
		double reach = 6.5 + target.getBbWidth() * 0.5;
		look(prey.subtract(position()), 9);
		if (pause > 0) {
			// Hangs below at arm's length and waits.
			Vec3 out = position().subtract(prey).multiply(1, 0, 1).normalize();
			steer(prey.add(out.scale(13)).add(out.z * 4, -7, -out.x * 4), 0.32, 0.07);
			return;
		}
		steer(prey, 0.8, 0.12);
		if (action() == Action.NONE && distance < reach + 5) {
			act(Action.GRAB);
			playSound(Sounds.SQUID_GRAB, 2, 1);
		}
		if (action() == Action.GRAB && tickCount - actionStart >= Action.GRAB.hit && distance < reach) {
			seize(target);
		}
	}

	private void choose() {
		LivingEntity target = getTarget();
		if (target != null && (!huntable(target, 60) || target instanceof Mosasaur maw && maw.enraged())) {
			setTarget(null);
			target = null;
		}
		if (target != null) {
			return;
		}
		Player player = swimmer(traits().sight());
		if (player != null) {
			setTarget(player);
			playSound(Sounds.SQUID_CALL, 4, 1);
			return;
		}
		for (Mosasaur maw : level().getEntitiesOfClass(Mosasaur.class, getBoundingBox().inflate(64, 60, 64), one -> one.isAlive() && !one.enraged())) {
			setTarget(maw);
			playSound(Sounds.SQUID_CALL, 5, 0.8F);
		}
	}

	private void seize(LivingEntity target) {
		if (target.getVehicle() instanceof Bathyscaphe craft) {
			// Iron does not give way so easily: it can only squeeze it.
			craft.struck(26);
			pause = 90;
			return;
		}
		if (target.getVehicle() instanceof Boat boat) {
			// The boat cracks like a nut.
			boat.ejectPassengers();
			boat.hurt(damageSources().mobAttack(this), 100);
		} else if (target.isPassenger()) {
			target.stopRiding();
		}
		held = target;
		holding = 0;
		wrung = 0;
	}

	/** Holds on, squeezes, and goes down. */
	private void drag() {
		holding++;
		boolean maw = held instanceof Mosasaur;
		if (!held.isAlive() || held.isSpectator() || distanceTo(held) > 16 || holding > HOLD || wrung >= GRIP || !held.isInWater() && holding > 20 || held instanceof Mosasaur lord && lord.enraged()) {
			release();
			pause = 90 + random.nextInt(60);
			return;
		}
		if (action() != Action.GRAB || tickCount - actionStart > Action.GRAB.length - 8) {
			actionStart = tickCount - Action.GRAB.hit;
			act(Action.GRAB);
		}
		boolean deep = level().getBlockState(blockPosition().below(3)).isSolid();
		setDeltaMovement(getDeltaMovement().lerp(new Vec3(0, deep ? 0 : maw ? -0.05 : -0.3, 0), 0.12));
		Vec3 mouth = position().add(0, getBbHeight() * 0.4, 0).add(Vec3.directionFromRotation(getXRot(), getYRot()).scale(getBbWidth() * 0.5 + 2.6));
		if (maw) {
			// Two giants in one knot.
			look(held.position().subtract(position()), 6);
			Vec3 pull = held.position().subtract(position()).normalize();
			setDeltaMovement(getDeltaMovement().add(pull.scale(0.05)));
		} else {
			Vec3 pull = mouth.subtract(held.position().add(0, held.getBbHeight() * 0.5, 0));
			held.setDeltaMovement(pull.scale(0.35).add(getDeltaMovement()));
			held.hurtMarked = true;
			held.resetFallDistance();
		}
		if (holding % 20 == 10) {
			held.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * (maw ? 1.6F : 0.4F));
			playSound(Sounds.SQUID_GRAB, 1, 0.7F);
			if (level() instanceof ServerLevel server) {
				server.sendParticles(ParticleTypes.BUBBLE, held.getX(), held.getY(0.5), held.getZ(), 30, 0.7, 0.7, 0.7, 0.2);
			}
		}
	}

	private void release() {
		held = null;
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		boolean hurt = super.hurt(source, amount);
		if (!hurt || !(level() instanceof ServerLevel server)) {
			return hurt;
		}
		wrung += amount;
		if (source.getEntity() instanceof LivingEntity attacker && away <= 0 && held == null && canAttack(attacker) && !(attacker instanceof Player player && player.isCreative())) {
			setTarget(attacker);
		}
		if (!inked && isAlive() && getHealth() < getMaxHealth() * 0.4F) {
			// Once in a fight it buys itself time.
			inked = true;
			away = 110;
			server.sendParticles(ParticleTypes.SQUID_INK, getX(), getY(0.5), getZ(), 260, 3.4, 2.4, 3.4, 0.12);
			playSound(SoundEvents.SQUID_SQUIRT, 3, 0.4F);
			for (Player player : server.getEntitiesOfClass(Player.class, getBoundingBox().inflate(9))) {
				player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 90));
			}
		}
		return hurt;
	}

	@Override
	public boolean canAttack(LivingEntity target) {
		return target.getType() != LostWorld.GIANT_SQUID && super.canAttack(target);
	}

	@Override
	public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putBoolean("Inked", inked);
	}

	@Override
	public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		inked = tag.getBoolean("Inked");
	}
}
