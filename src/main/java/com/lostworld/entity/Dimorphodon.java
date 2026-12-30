package com.lostworld.entity;

import com.lostworld.LostWorld;
import com.lostworld.item.GliderItem;
import com.lostworld.world.Cavern;
import com.lostworld.world.Season;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Small, big-headed, never alone. A flock wheels between the islands; whoever comes up into its air is mobbed: one after the other they
 * break from the circle, bite and are gone again. Those who stay on the ground of the cavern are left in peace.
 */
public class Dimorphodon extends Dinosaur implements Winged {
	private static final double PACE = 0.62;
	private final Wings wings = new Wings();
	/** The middle of the circle it flies. */
	private Vec3 hub;
	private int stay;
	private double angle;
	private int side = 1;
	/** Above 0: on its way to bite. Below 0: on its way back up. */
	private int dive;
	private int wait = 60;

	public Dimorphodon(EntityType<? extends Dimorphodon> type, Level level) {
		super(type, level);
		setNoGravity(true);
		xpReward = 4;
	}

	@Override
	protected void registerGoals() {
	}

	@Override
	public Wings wings() {
		return wings;
	}

	@Override
	public float rise() {
		return 0;
	}

	@Override
	protected boolean walks() {
		return false;
	}

	/** Fish in the hand turns a hunter into a guest. */
	@Override
	public boolean calm() {
		return true;
	}

	@Override
	public boolean eats(ItemStack stack) {
		return stack.is(ItemTags.FISHES) || stack.is(LostWorld.DINO_MEAT) || stack.is(LostWorld.COOKED_DINO_MEAT);
	}

	@Override
	void settled() {
		hub = null;
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide) {
			wings.tick(this, dive != 0);
		}
	}

	/** Whether somebody is up here with them, on wings or on an island. */
	private boolean aloft(Player player) {
		if (player.isCreative() || player.isSpectator() || eats(player.getMainHandItem()) || eats(player.getOffhandItem())) {
			return false;
		}
		if (player.getVehicle() instanceof Winged || GliderItem.gliding(player)) {
			return true;
		}
		Cavern cavern = Season.cavern((ServerLevel) level(), player.getX(), player.getZ());
		return cavern != null && player.getY() > cavern.column(player.getBlockX(), player.getBlockZ()).floor + 30;
	}

	private void choose(ServerLevel server) {
		LivingEntity target = getTarget();
		if (target != null && (!target.isAlive() || target.distanceToSqr(this) > 70 * 70 || target instanceof Player player && ownerId() == null && !aloft(player))) {
			setTarget(null);
		}
		if (getTarget() == null && ownerId() == null && server.getDifficulty() != Difficulty.PEACEFUL) {
			Player near = server.getNearestPlayer(getX(), getY(), getZ(), 44, one -> one instanceof Player player && aloft(player) && hasLineOfSight(player));
			if (near != null) {
				setTarget(near);
			}
		}
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (frozen() || !(level() instanceof ServerLevel server)) {
			return;
		}
		if ((tickCount + getId()) % 20 == 0) {
			choose(server);
		}
		LivingEntity owner = ownerId() == null ? null : bond().owner();
		LivingEntity target = getTarget();
		if (dive > 0 && target != null) {
			strike(target);
			return;
		}
		if (target != null && dive == 0 && --wait <= 0 && hasLineOfSight(target)) {
			dive = 70;
			playSound(SoundEvents.PHANTOM_SWOOP, 0.8F, 1.6F);
		}
		dive = Math.min(0, dive + 1);
		if (hub == null || --stay <= 0) {
			move();
		}
		Vec3 middle = target != null ? target.position().add(0, 6, 0) : owner != null && !bond().stays() ? owner.position().add(0, 5, 0) : hub;
		double round = target != null ? 11 : owner != null ? 6 : 13 + getId() % 5;
		angle += side * PACE / round;
		Vec3 to = middle.add(Math.cos(angle) * round, (getId() % 7 - 3) * 0.8 + Math.sin(tickCount * 0.05 + getId()) * 1.5, Math.sin(angle) * round);
		if (to.distanceToSqr(position()) > 30 * 30) {
			angle = Math.atan2(getZ() - middle.z, getX() - middle.x);
		}
		fly(to, PACE, 11);
	}

	private void strike(LivingEntity target) {
		dive--;
		Vec3 to = target.position().add(0, target.getBbHeight() * 0.6, 0);
		fly(to, 1.05, 16);
		if (distanceToSqr(to.x, to.y, to.z) < 3.4) {
			LivingEntity bitten = target.getVehicle() instanceof LivingEntity mount && random.nextBoolean() ? mount : target;
			act(Action.BITE);
			doHurtTarget(bitten);
			playSound(SoundEvents.PHANTOM_BITE, 0.9F, 1.5F);
			away();
		} else if (dive == 0 || horizontalCollision) {
			away();
		}
	}

	private void away() {
		dive = -30;
		wait = 50 + random.nextInt(90);
		angle = Math.toRadians(getYRot()) + Math.PI / 2;
	}

	/** Turns towards a place and flies on: never on the spot, never backwards. */
	private void fly(Vec3 to, double pace, float most) {
		Vec3 way = to.subtract(position());
		if (horizontalCollision) {
			way = way.add(0, 6, 0);
			side = -side;
		}
		float yaw = (float) Math.toDegrees(Math.atan2(way.z, way.x)) - 90;
		setYRot(Mth.approachDegrees(getYRot(), yaw, most));
		setXRot(Mth.approach(getXRot(), Mth.clamp((float) -Math.toDegrees(Math.atan2(way.y, Math.max(1, way.horizontalDistance()))), -50, 60), 6));
		yBodyRot = yHeadRot = getYRot();
		Vec3 course = Pteranodon.heading(getYRot(), getXRot()).scale(pace);
		// Keeps out of the way of the others.
		if (tickCount % 3 == 0) {
			for (Dimorphodon other : level().getEntitiesOfClass(Dimorphodon.class, getBoundingBox().inflate(1.6), one -> one != this)) {
				course = course.add(position().subtract(other.position()).normalize().scale(0.35));
			}
		}
		setDeltaMovement(getDeltaMovement().lerp(course, 0.24));
	}

	/** The flock goes on to another part of the air. All of them pick the same place, for the moment decides it. */
	private void move() {
		Dimorphodon first = this;
		for (Dimorphodon other : level().getEntitiesOfClass(Dimorphodon.class, getBoundingBox().inflate(48), one -> one.ownerId() == null)) {
			if (other.getId() < first.getId()) {
				first = other;
			}
		}
		stay = 200 + random.nextInt(60);
		if (first != this && first.hub != null) {
			hub = first.hub;
			stay = 40;
			return;
		}
		Vec3 from = hub == null ? position() : hub;
		hub = from;
		Player near = level().getNearestPlayer(this, 300);
		for (int i = 0; i < 12; i++) {
			double a = random.nextDouble() * Math.PI * 2;
			double r = 20 + random.nextDouble() * 34;
			Vec3 to = from.add(Math.cos(a) * r, (random.nextDouble() - 0.5) * 14, Math.sin(a) * r);
			if (near != null && Math.hypot(to.x - near.getX(), to.z - near.getZ()) > 90 && i < 11) {
				to = new Vec3(near.getX() + Math.cos(a) * r, from.y, near.getZ() + Math.sin(a) * r);
			}
			if (level().clip(new ClipContext(position(), to, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, this)).getType() == HitResult.Type.MISS
				&& level().clip(new ClipContext(to, to.add(0, -12, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, this)).getType() == HitResult.Type.MISS) {
				hub = to;
				return;
			}
		}
	}

	@Override
	public void travel(Vec3 input) {
		if (!frozen()) {
			if (isControlledByLocalInstance()) {
				if (isDeadOrDying()) {
					setDeltaMovement(getDeltaMovement().multiply(0.97, 1, 0.97).add(0, -0.06, 0));
				}
				move(MoverType.SELF, getDeltaMovement());
			}
			calculateEntityAnimation(true);
		}
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		boolean hurt = super.hurt(source, amount);
		if (hurt && !level().isClientSide && source.getEntity() instanceof LivingEntity foe && canAttack(foe)) {
			// Hurt one and all of them come.
			for (Dimorphodon other : level().getEntitiesOfClass(Dimorphodon.class, getBoundingBox().inflate(40), one -> one.ownerId() == null)) {
				if (other.getTarget() == null && ownerId() == null) {
					other.setTarget(foe);
				}
			}
			dive = Math.min(dive, -12);
		}
		return hurt;
	}

	@Override
	public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	protected void checkFallDamage(double y, boolean onGround, BlockState state, net.minecraft.core.BlockPos pos) {
	}
}
