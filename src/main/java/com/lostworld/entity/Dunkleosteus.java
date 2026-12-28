package com.lostworld.entity;

import com.lostworld.LostWorld;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Armoured from the snout to the shoulders, with blades instead of teeth. Its bite goes through planks and plate alike. */
public class Dunkleosteus extends SeaHunter {
	private static final EquipmentSlot[] WORN = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
	private int time;
	private boolean charging;
	private boolean bitten;
	/** Ticks until it looks for something to eat again. */
	private int fed = 100;
	private int bites;

	public Dunkleosteus(EntityType<? extends Dunkleosteus> type, Level level) {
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
			cruise(0.2, surface() - 40, surface() - 5);
			face(5);
			return;
		}
		Vec3 prey = target.getVehicle() instanceof Boat boat ? boat.position() : target.position().add(0, target.getBbHeight() * 0.5, 0);
		if (!charging) {
			// Backs off a little way, turns, and comes again.
			Vec3 out = position().subtract(prey).multiply(1, 0.3, 1).normalize();
			steer(prey.add(out.scale(15)).add(out.z * 7, -2, -out.x * 7), 0.42, 0.08);
			face(8);
			if (time > 60 || horizontalCollision && time > 30) {
				charging = true;
				bitten = false;
				time = 0;
			}
			return;
		}
		steer(prey, 0.68, 0.14);
		face(12);
		double reach = getBbWidth() * 0.5 + 3.2;
		if (action() == Action.NONE && distanceToSqr(prey) < (reach + 2.5) * (reach + 2.5)) {
			act(Action.BITE);
			bites++;
		}
		if (action() == Action.BITE && tickCount - actionStart >= Action.BITE.hit && !bitten && distanceToSqr(prey) < reach * reach) {
			bitten = true;
			bite(target);
		}
		if (bitten && action() == Action.NONE || time > 90) {
			charging = false;
			time = 0;
		}
	}

	/** People first, then whatever is small enough. */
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
			for (Dinosaur one : level().getEntitiesOfClass(Dinosaur.class, getBoundingBox().inflate(26, 14, 26), one -> one.getType() == LostWorld.ICHTHYOSAUR || one.getType() == LostWorld.AMMONITE)) {
				if (huntable(one, 26) && (getTarget() == null || distanceToSqr(one) < distanceToSqr(getTarget()))) {
					setTarget(one);
				}
			}
			fed = 100;
		}
	}

	private void bite(LivingEntity target) {
		playSound(SoundEvents.TURTLE_EGG_CRACK, 2, 0.5F);
		playSound(SoundEvents.IRON_GOLEM_DAMAGE, 1.5F, 0.6F);
		if (target.getVehicle() instanceof Boat boat) {
			boolean breaks = !(boat instanceof BoneBoat strong) || strong.rammed();
			boat.setDeltaMovement(boat.getDeltaMovement().add(getDeltaMovement().multiply(0.7, 0, 0.7)).add(0, 0.2, 0));
			boat.hurtMarked = true;
			if (breaks) {
				boat.ejectPassengers();
				boat.hurt(damageSources().mobAttack(this), 100);
			}
			return;
		}
		float damage = (float) getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
		if (!target.hurt(damageSources().mobAttack(this), damage)) {
			return;
		}
		// What armour holds back, armour pays for.
		for (EquipmentSlot slot : WORN) {
			ItemStack piece = target.getItemBySlot(slot);
			if (piece.isDamageableItem()) {
				piece.hurtAndBreak(12 + piece.getMaxDamage() / 24, target, slot);
			}
		}
		Vec3 push = getDeltaMovement().scale(0.6);
		target.setDeltaMovement(target.getDeltaMovement().add(push.x, 0.1, push.z));
		target.hurtMarked = true;
		if (!target.isAlive()) {
			fed = 1600;
			setTarget(null);
		}
	}

	/** The plates in front turn half of everything; the bare tail does not. */
	@Override
	public boolean hurt(DamageSource source, float amount) {
		Entity by = source.getDirectEntity();
		if (by != null && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_ARMOR)) {
			Vec3 from = by.position().subtract(position()).multiply(1, 0, 1).normalize();
			if (from.dot(Vec3.directionFromRotation(0, getYRot())) > 0.35) {
				amount *= 0.5F;
				playSound(SoundEvents.SHIELD_BLOCK, 0.8F, 0.7F);
			}
		}
		boolean hurt = super.hurt(source, amount);
		if (hurt && source.getEntity() instanceof LivingEntity attacker && canAttack(attacker) && !(attacker instanceof Player player && player.isCreative())) {
			setTarget(attacker);
		}
		return hurt;
	}
}
