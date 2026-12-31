package com.lostworld.entity;


import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.control.LookControl;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;

/** Meat eaters of the open water. They steer by themselves, a direction at a time, and never leave the sea of their own will. */
public abstract class SeaHunter extends Dinosaur {
	private Vec3 course;
	private int cruise;
	/** Where it was last under water, and for how long it has been out of it. */
	private Vec3 wet;
	private int dry;
	private int soothed;

	protected SeaHunter(EntityType<? extends SeaHunter> type, Level level) {
		super(type, level);
		setPathfindingMalus(PathType.WATER, 0);
		xpReward = 20;
		lookControl = new LookControl(this) {
			@Override
			public void tick() {
			}
		};
	}

	@Override
	protected BodyRotationControl createBodyControl() {
		return new BodyRotationControl(this) {
			@Override
			public void clientTick() {
				yBodyRot = yHeadRot = getYRot();
			}
		};
	}

	@Override
	protected void registerGoals() {
	}

	@Override
	protected boolean walks() {
		return false;
	}

	@Override
	protected PathNavigation createNavigation(Level level) {
		return Swim.navigation(this, level);
	}

	@Override
	public boolean isPushedByFluid() {
		return false;
	}

	/** Does not climb ashore after anybody. */
	@Override
	public float maxUpStep() {
		return 0;
	}

	@Override
	public int getMaxHeadXRot() {
		return 1;
	}

	@Override
	public boolean checkSpawnObstruction(LevelReader level) {
		return level.isUnobstructed(this);
	}

	@Override
	public void travel(Vec3 input) {
		if (frozen() || !isControlledByLocalInstance()) {
			return;
		}
		if (!isInWater()) {
			setDeltaMovement(getDeltaMovement().add(0, -0.075, 0).multiply(0.96, 1, 0.96));
		}
		move(MoverType.SELF, getDeltaMovement());
		calculateEntityAnimation(true);
	}

	/** On or in the water. */
	protected static boolean wet(LivingEntity one) {
		return one.isInWater() || one.getVehicle() instanceof Boat;
	}

	/** A song that makes it forget people for a while. */
	public void soothe(int ticks) {
		soothed = tickCount + ticks;
		if (getTarget() instanceof Player) {
			setTarget(null);
		}
	}

	/** Pain wakes it from the song. */
	@Override
	public boolean hurt(net.minecraft.world.damagesource.DamageSource source, float amount) {
		if (source.getEntity() instanceof Player) {
			soothed = 0;
		}
		return super.hurt(source, amount);
	}

	protected boolean huntable(LivingEntity one, double reach) {
		if (one instanceof Player && tickCount < soothed) {
			return false;
		}
		return one.isAlive() && wet(one) && canAttack(one) && distanceToSqr(one) < reach * reach && !(one instanceof Player player && (player.isCreative() || player.isSpectator()));
	}

	/** The nearest swimmer within reach, seen more easily the closer it is. Null if there is none. */
	protected Player swimmer(double reach) {
		Player best = null;
		for (Player player : level().players()) {
			double sight = reach * Stealth.seen(player);
			if (huntable(player, sight) && (best == null || distanceToSqr(player) < distanceToSqr(best)) && hasLineOfSight(player)) {
				best = player;
			}
		}
		return best;
	}

	protected void steer(Vec3 to, double speed, double agility) {
		Vec3 way = to.subtract(position().add(0, getBbHeight() * 0.5, 0));
		if (way.lengthSqr() > 0.01 && isInWater()) {
			Vec3 v = getDeltaMovement().lerp(way.normalize().scale(speed), agility);
			// The back stays under.
			if (v.y > 0 && !level().getFluidState(BlockPos.containing(getX(), getY() + getBbHeight() + 0.6, getZ())).is(FluidTags.WATER)) {
				v = new Vec3(v.x, 0, v.z);
			}
			setDeltaMovement(v);
		}
	}

	/** Turns the body along its course. */
	protected void face(float rate) {
		Vec3 v = getDeltaMovement();
		if (v.lengthSqr() > 0.002) {
			look(v, rate);
		}
	}

	protected void look(Vec3 way, float rate) {
		float yaw = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90;
		float pitch = (float) -(Mth.atan2(way.y, way.horizontalDistance()) * Mth.RAD_TO_DEG);
		setYRot(Mth.approachDegrees(getYRot(), yaw, rate));
		setXRot(Mth.approachDegrees(getXRot(), Mth.clamp(pitch, -70, 70), rate));
		yBodyRot = yHeadRot = getYRot();
	}

	/** Swims about between these heights, always towards open water. */
	protected void cruise(double speed, double low, double high) {
		if (course == null || --cruise <= 0 || horizontalCollision || course.distanceToSqr(position()) < 16) {
			course = null;
			for (int i = 0; i < 10 && course == null; i++) {
				double a = i < 5 ? (getYRot() + 90 + (random.nextDouble() - 0.5) * 120) * Mth.DEG_TO_RAD : random.nextDouble() * Math.PI * 2;
				double r = 14 + random.nextDouble() * 26;
				Vec3 to = new Vec3(getX() + Math.cos(a) * r, Mth.clamp(getY() + (random.nextDouble() - 0.5) * 16, low, high), getZ() + Math.sin(a) * r);
				if (level().getFluidState(BlockPos.containing(to)).is(FluidTags.WATER) && level().getFluidState(BlockPos.containing(position().lerp(to, 0.5))).is(FluidTags.WATER)) {
					course = to;
				}
			}
			cruise = 120 + random.nextInt(120);
		}
		if (course != null) {
			steer(course, speed, 0.05);
		} else {
			setDeltaMovement(getDeltaMovement().scale(0.9));
		}
	}

	protected double surface() {
		return Swim.surface(level()) + 0.9;
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		Swim.stranded(this);
		if (isUnderWater()) {
			wet = position();
			dry = 0;
		} else if (!isInWater() && ++dry > 100 && wet != null) {
			moveTo(wet.x, wet.y, wet.z, getYRot(), 0);
			setDeltaMovement(Vec3.ZERO);
		}
	}
}
