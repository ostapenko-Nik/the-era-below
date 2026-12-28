package com.lostworld.entity;

import java.util.List;

import com.lostworld.LostWorld;
import com.lostworld.Sounds;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.control.LookControl;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;

/**
 * Lord of the hushed sea. Circles below its prey, rams boats from underneath, draws swimmers into its jaws and throws itself out of the
 * water. Badly hurt it puts out every light but its own and strikes from straight below.
 */
public class Mosasaur extends Boss {
	private enum Mode {
		ROAM, CIRCLE, RAM, MAW, LEAP, RETREAT
	}

	private Mode mode = Mode.ROAM;
	private int time;
	private int turns;
	private Vec3 goal;
	private double side = 1;
	private boolean struck;
	private boolean airborne;
	/** Ticks out of the water without having jumped. */
	private int dry;
	private Vec3 haven;
	private boolean housed;

	public Mosasaur(EntityType<? extends Mosasaur> type, Level level) {
		super(type, level, BossEvent.BossBarColor.BLUE);
		setPathfindingMalus(PathType.WATER, 0);
		// Steers itself; the usual controls would level it out.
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
	protected double leash() {
		return 110;
	}

	@Override
	protected Action special(double distance) {
		return Action.NONE;
	}

	@Override
	public boolean isPushedByFluid() {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public int getMaxHeadXRot() {
		return 1;
	}

	@Override
	public void travel(Vec3 input) {
		if (!isControlledByLocalInstance()) {
			return;
		}
		if (!isInWater()) {
			setDeltaMovement(getDeltaMovement().add(0, -0.075, 0));
		}
		move(MoverType.SELF, getDeltaMovement());
		if (onGround() && !isInWater()) {
			// Beached: slides back.
			Vec3 back = (haven == null ? home() : haven).subtract(position()).multiply(1, 0, 1).normalize().scale(0.5);
			setDeltaMovement(back.x, 0.35, back.z);
		}
		calculateEntityAnimation(true);
	}

	/** On or in the water, and near it. */
	private boolean wet(LivingEntity one) {
		return one.isInWater() || one.getVehicle() instanceof Boat || one.level().getFluidState(one.blockPosition().below()).is(FluidTags.WATER) || one.level().getFluidState(one.blockPosition().below(2)).is(FluidTags.WATER);
	}

	/** The closest place to this one with enough water to dive in, among the loaded chunks. Null if there is none. */
	private Vec3 water(Vec3 around) {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int r = 0; r <= 96; r += 6) {
			int steps = Math.max(1, r);
			for (int i = 0; i < steps; i++) {
				double a = i * Math.PI * 2 / steps;
				int x = Mth.floor(around.x + Math.cos(a) * r);
				int z = Mth.floor(around.z + Math.sin(a) * r);
				if (level().hasChunk(x >> 4, z >> 4) && deep(pos, x, z, 9) && deep(pos, x + 4, z, 6) && deep(pos, x - 4, z, 6) && deep(pos, x, z + 4, 6) && deep(pos, x, z - 4, 6)) {
					return new Vec3(x + 0.5, sea() - 7, z + 0.5);
				}
			}
		}
		return null;
	}

	private boolean deep(BlockPos.MutableBlockPos pos, int x, int z, int blocks) {
		if (!level().hasChunk(x >> 4, z >> 4)) {
			return false;
		}
		for (int k = 0; k < blocks; k++) {
			if (!level().getFluidState(pos.set(x, sea() - k, z)).is(FluidTags.WATER)) {
				return false;
			}
		}
		return true;
	}

	/** Topmost block of the water. */
	private int sea() {
		return level().dimension() == LostWorld.SEA_LEVEL ? com.lostworld.world.SeaShape.LEVEL : level().getSeaLevel() - 1;
	}

	/** Never stays on land: a lair without water is given up, and whoever cannot slide back is put back. */
	private void stayWet() {
		if (!housed && tickCount % 20 == 1) {
			housed = level().getFluidState(BlockPos.containing(home())).is(FluidTags.WATER);
			Vec3 better = housed ? null : water(home());
			if (better != null) {
				settle(better);
				housed = true;
				if (!isInWater()) {
					moveTo(better.x, better.y, better.z, getYRot(), 0);
				}
			}
		}
		if (isInWater() || mode == Mode.LEAP) {
			dry = 0;
			haven = null;
			return;
		}
		dry++;
		if (haven == null && dry % 20 == 5) {
			haven = water(position());
		}
		if (dry > 160 && haven != null) {
			moveTo(haven.x, haven.y, haven.z, getYRot(), 0);
			setDeltaMovement(Vec3.ZERO);
		}
	}

	private double surface() {
		BlockPos.MutableBlockPos pos = blockPosition().mutable();
		while (level().getFluidState(pos).is(FluidTags.WATER) && pos.getY() < getY() + 60) {
			pos.move(0, 1, 0);
		}
		return pos.getY();
	}

	private void steer(Vec3 to, double speed, double agility) {
		Vec3 way = to.subtract(position().add(0, getBbHeight() * 0.5, 0));
		if (way.lengthSqr() > 0.01) {
			setDeltaMovement(getDeltaMovement().lerp(way.normalize().scale(speed), agility));
		}
	}

	private void face() {
		Vec3 v = getDeltaMovement();
		if (v.lengthSqr() < 0.002) {
			return;
		}
		float yaw = (float) (Mth.atan2(v.z, v.x) * Mth.RAD_TO_DEG) - 90;
		float pitch = (float) -(Mth.atan2(v.y, v.horizontalDistance()) * Mth.RAD_TO_DEG);
		setYRot(Mth.approachDegrees(getYRot(), yaw, 7));
		setXRot(Mth.approachDegrees(getXRot(), Mth.clamp(pitch, -80, 70), 7));
		yBodyRot = yHeadRot = getYRot();
	}

	private void go(Mode next) {
		mode = next;
		time = 0;
		struck = false;
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		stayWet();
		time++;
		LivingEntity target = getTarget();
		if (tickCount % 10 == 0 && (target == null || !target.isAlive() || !wet(target))) {
			target = level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(70, 50, 70), one -> !one.isCreative() && !one.isSpectator() && wet(one) && canAttack(one) && strayed(one.position()) < leash())
				.stream().min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
			if (target == null && !enraged()) {
				// Nobody to eat: then the old enemy.
				target = level().getEntitiesOfClass(GiantSquid.class, getBoundingBox().inflate(48, 50, 48), one -> one.isAlive() && one.isInWater() && strayed(one.position()) < leash())
					.stream().min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
			}
			if (target != null && mode == Mode.ROAM) {
				playSound(Sounds.MOSASAUR_CALL, 6, 1);
				go(Mode.CIRCLE);
			}
			setTarget(target);
		}
		if (target == null && mode != Mode.LEAP) {
			mode = Mode.ROAM;
		}
		Vec3 prey = target == null ? home() : target.position();
		switch (mode) {
			case ROAM -> {
				if (goal == null || goal.distanceToSqr(position()) < 36 || time > 400 || horizontalCollision) {
					for (int i = 0; i < 8; i++) {
						double a = random.nextDouble() * Math.PI * 2;
						double r = 20 + random.nextDouble() * 50;
						goal = home().add(Math.cos(a) * r, -4 + random.nextDouble() * 8, Math.sin(a) * r);
						if (level().getFluidState(BlockPos.containing(goal)).is(FluidTags.WATER)) {
							break;
						}
						goal = home();
					}
					time = 0;
				}
				steer(goal, 0.32, 0.05);
			}
			case CIRCLE -> {
				Vec3 out = position().subtract(prey).multiply(1, 0, 1);
				double a = Math.atan2(out.z, out.x) + side * 0.35;
				double deep = enraged() ? 14 : 8;
				steer(new Vec3(prey.x + Math.cos(a) * 19, Math.min(prey.y, surface()) - deep, prey.z + Math.sin(a) * 19), 0.72, 0.09);
				if (horizontalCollision) {
					side = -side;
				}
				if (time > (enraged() ? 55 : 85)) {
					boolean boat = target.getVehicle() instanceof Boat;
					turns++;
					go(boat || turns % 3 == 0 ? Mode.RAM : turns % 3 == 1 && target.isInWater() ? Mode.MAW : enraged() || turns % 4 == 2 ? Mode.LEAP : Mode.RAM);
					playSound(mode == Mode.MAW ? Sounds.MOSASAUR_CALL : Sounds.MOSASAUR_ROAR, 5, mode == Mode.MAW ? 0.7F : 1);
					if (mode == Mode.LEAP) {
						goal = prey;
						airborne = false;
					}
				}
			}
			case RAM -> {
				// A breath to back off, then straight at the target.
				if (time < 18) {
					steer(position().add(position().subtract(prey).normalize().scale(10)).add(0, -4, 0), 0.4, 0.1);
				} else {
					steer(prey.add(getX() == prey.x ? 0.1 : 0, 0, 0), enraged() ? 1.25 : 1.05, 0.16);
					if (time == 20) {
						act(Action.CHARGE);
					}
					strike(17, 1.4);
				}
				if (struck && time > 24 || time > 85) {
					go(Mode.RETREAT);
				}
			}
			case MAW -> {
				steer(prey, 0.12, 0.2);
				if (time % 30 == 1) {
					act(Action.SPIT);
				}
				for (Player player : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(20), one -> one.isInWater() && canAttack(one))) {
					Vec3 pull = position().add(0, getBbHeight() / 2, 0).subtract(player.position());
					double far = pull.length();
					player.setDeltaMovement(player.getDeltaMovement().add(pull.scale((0.085 + 0.05 * Math.max(0, 1 - far / 20)) / Math.max(1, far))));
					player.hurtMarked = true;
				}
				if (level() instanceof ServerLevel server) {
					for (int i = 0; i < 14; i++) {
						Vec3 at = position().add((random.nextDouble() - 0.5) * 26, (random.nextDouble() - 0.3) * 12, (random.nextDouble() - 0.5) * 26);
						Vec3 way = position().subtract(at).scale(0.09);
						server.sendParticles(ParticleTypes.BUBBLE, at.x, at.y, at.z, 0, way.x, way.y, way.z, 1);
					}
				}
				if (time > 34 && distanceTo(target) < getBbWidth() + 3.2 && action() != Action.BITE) {
					act(Action.BITE);
				}
				if (action() == Action.BITE && tickCount - actionStart == Action.BITE.hit) {
					strike(20, 0.8);
				}
				if (time > 100) {
					go(Mode.RETREAT);
				}
			}
			case LEAP -> {
				if (!airborne) {
					double top = surface();
					Vec3 under = new Vec3(goal.x, top - 16, goal.z);
					if (time < 45 && position().distanceToSqr(under) > 30) {
						steer(under, 1, 0.14);
						if (level() instanceof ServerLevel server && time > 15) {
							// The water boils where it will come up.
							server.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, goal.x, top - 1, goal.z, 14, 2.2, 0.6, 2.2, 0.1);
							server.sendParticles(ParticleTypes.SPLASH, goal.x, top + 0.2, goal.z, 24, 2.4, 0.1, 2.4, 0.2);
						}
					} else {
						airborne = true;
						time = 0;
						act(Action.CHARGE);
						setDeltaMovement(0, 1.45, 0);
					}
				} else {
					if (isInWater() && time < 14) {
						setDeltaMovement(getDeltaMovement().x, 1.4, getDeltaMovement().z);
					}
					strike(19, 1.8);
					boolean falling = getDeltaMovement().y < -0.2;
					if (falling && isInWater() || time > 90) {
						splash();
						go(Mode.RETREAT);
					} else if (!isInWater()) {
						Vec3 ahead = Vec3.directionFromRotation(0, getYRot()).scale(0.02);
						setDeltaMovement(getDeltaMovement().add(ahead.x, 0, ahead.z));
					}
				}
			}
			case RETREAT -> {
				Vec3 away = position().subtract(prey).multiply(1, 0, 1).normalize().scale(22);
				steer(new Vec3(prey.x + away.x, surface() - 12, prey.z + away.z), 0.8, 0.1);
				if (time > (enraged() ? 25 : 45)) {
					side = random.nextBoolean() ? 1 : -1;
					go(Mode.CIRCLE);
				}
			}
		}
		if (enraged() && tickCount % 40 == 0) {
			for (Player player : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(44), one -> !one.isCreative())) {
				player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 90, 0, true, false));
			}
			darken();
		}
		if (strayed(position()) > leash() + 6) {
			steer(home(), 1, 0.2);
		}
		if (!isInWater() && mode != Mode.LEAP && getDeltaMovement().y > 0) {
			setDeltaMovement(getDeltaMovement().multiply(1, 0.6, 1));
		}
		face();
	}

	/** Lanterns and torches around the players go out. */
	private void darken() {
		if (!level().getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING)) {
			return;
		}
		for (Player player : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(40))) {
			for (BlockPos pos : BlockPos.betweenClosed(player.blockPosition().offset(-7, -4, -7), player.blockPosition().offset(7, 5, 7))) {
				var state = level().getBlockState(pos);
				if (state.is(net.minecraft.world.level.block.Blocks.TORCH) || state.is(net.minecraft.world.level.block.Blocks.WALL_TORCH)) {
					level().destroyBlock(pos, true);
				} else if (state.is(net.minecraft.tags.BlockTags.CAMPFIRES) && state.getValue(net.minecraft.world.level.block.CampfireBlock.LIT)) {
					level().setBlockAndUpdate(pos, state.setValue(net.minecraft.world.level.block.CampfireBlock.LIT, false));
				}
			}
		}
	}

	/** Everything the jaws meet, boats included. */
	private void strike(float damage, double push) {
		Vec3 ahead = getDeltaMovement().lengthSqr() < 0.01 ? getLookAngle() : getDeltaMovement().normalize();
		List<Entity> met = level().getEntities(this, getBoundingBox().move(ahead.scale(2.5)).inflate(0.8), one -> one instanceof Boat || one instanceof LivingEntity living && canAttack(living) && !(one instanceof Mosasaur));
		for (Entity one : met) {
			if (one instanceof Boat boat) {
				if (!struck) {
					boolean breaks = !(boat instanceof BoneBoat strong) || strong.rammed();
					boat.setDeltaMovement(boat.getDeltaMovement().add(ahead.x * 0.8, 0.55, ahead.z * 0.8));
					boat.hurtMarked = true;
					playSound(SoundEvents.WARDEN_ATTACK_IMPACT, 3, 0.6F);
					if (breaks) {
						boat.ejectPassengers();
						boat.hurt(damageSources().mobAttack(this), 100);
					}
				}
				struck = true;
			} else if (one.hurt(damageSources().mobAttack(this), damage)) {
				one.setDeltaMovement(ahead.x * push, 0.5 + Math.max(0, ahead.y) * push * 0.5, ahead.z * push);
				one.hurtMarked = true;
				struck = true;
			}
		}
	}

	private void splash() {
		if (level() instanceof ServerLevel server) {
			double top = surface();
			server.sendParticles(ParticleTypes.SPLASH, getX(), top + 0.5, getZ(), 400, 5, 1, 5, 0.6);
			server.sendParticles(ParticleTypes.CLOUD, getX(), top + 1, getZ(), 60, 4, 0.8, 4, 0.12);
			playSound(SoundEvents.GENERIC_SPLASH, 5, 0.5F);
			for (Entity one : server.getEntities(this, getBoundingBox().inflate(9, 6, 9), e -> e instanceof LivingEntity || e instanceof Boat)) {
				Vec3 away = one.position().subtract(position()).multiply(1, 0, 1).normalize();
				one.setDeltaMovement(one.getDeltaMovement().add(away.x, 0.45, away.z));
				one.hurtMarked = true;
			}
		}
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		// Arrows and tridents bite less through the water than a blade up close.
		boolean hurt = super.hurt(source, source.is(net.minecraft.tags.DamageTypeTags.IS_PROJECTILE) ? amount * 0.7F : amount);
		if (hurt && mode == Mode.ROAM && source.getEntity() instanceof Player player) {
			setTarget(player);
			go(Mode.CIRCLE);
		}
		return hurt;
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean byPlayer) {
		super.dropCustomDeathLoot(level, source, byPlayer);
		spawnAtLocation(com.lostworld.item.SpeciesItem.of(LostWorld.TROPHY, getType()));
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 160 * 160;
	}
}
