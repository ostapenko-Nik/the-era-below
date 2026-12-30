package com.lostworld.entity;

import java.util.List;

import com.lostworld.Homestead;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** As tall as a giraffe on the ground, with wings like those of a small plane. Flies like its smaller cousin and carries two. */
public class Quetzalcoatlus extends Pteranodon {
	public Quetzalcoatlus(EntityType<? extends Quetzalcoatlus> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 90).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.STEP_HEIGHT, 1.6).add(Attributes.ATTACK_DAMAGE, 12).add(Attributes.KNOCKBACK_RESISTANCE, 0.8);
	}

	@Override
	public float rise() {
		return 9.6F;
	}

	@Override
	protected int mealsNeeded() {
		return 5;
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		// The seat behind the owner is for a friend.
		if (hand == InteractionHand.MAIN_HAND && getControllingPassenger() != null && canAddPassenger(player) && !hasPassenger(player) && !player.isSecondaryUseActive()) {
			if (!level().isClientSide) {
				player.startRiding(this);
				for (Entity rider : List.copyOf(getPassengers())) {
					if (rider instanceof ServerPlayer one) {
						Homestead.award(one, "two_aloft", "done");
					}
				}
			}
			return InteractionResult.sidedSuccess(level().isClientSide);
		}
		return super.mobInteract(player, hand);
	}

	@Override
	protected boolean canAddPassenger(Entity passenger) {
		return getPassengers().size() < 2;
	}

	/** Only its owner steers it. */
	@Override
	public LivingEntity getControllingPassenger() {
		return getFirstPassenger() instanceof Player player && player.getUUID().equals(ownerId()) ? player : null;
	}

	@Override
	protected Vec3 getPassengerAttachmentPoint(Entity rider, EntityDimensions size, float scale) {
		double tip = Math.toRadians(getXRot()) * 0.85;
		double back = getPassengers().indexOf(rider) > 0 ? 1.55 : 0.1;
		double high = onGround() ? 3.6 : 1.5;
		return new Vec3(0, high + 0.95 * Math.cos(tip) + back * Math.sin(tip), -0.35 - back * Math.cos(tip) - 0.95 * Math.sin(tip)).yRot(-getYRot() * Mth.DEG_TO_RAD);
	}
}
