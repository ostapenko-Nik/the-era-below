package com.lostworld.entity;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.Iterator;
import java.util.List;

import com.lostworld.Sounds;
import com.lostworld.world.Cavern;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Lord of the scorched lands. Never leaves its ring of horns, under which its hoard lies buried. Charges, sweeps with its split tail and cracks the ground open with fire.
 * At half its health the fire in it goes out and an ash storm rises. Hidden in it, the beast hardly feels a blow; a line of embers on
 * the ground tells where it will burst out. Only a stone horn stops that run: the horn breaks, the flash drives the storm off and
 * leaves the beast dazed for a while.
 */
public class Ashfang extends Boss {
	/** A burning crack running along the ground: {x, y, z, dx, dz, steps left}. */
	private final List<double[]> fissures = new ArrayList<>();
	private Vec3 rush = Vec3.ZERO;
	private static final int BURNING = 0;
	private static final int STORM = 1;
	private static final int FLARE = 2;
	private static final EntityDataAccessor<Integer> STAGE = SynchedEntityData.defineId(Ashfang.class, EntityDataSerializers.INT);
	private static final int HORNS = 14;
	private static final int CLEAR = 260;
	private int stage;
	/** Counts the ambush in the storm: stalking, showing the way, running. */
	private int ambush;
	private int broken;
	private Vec3 line = Vec3.ZERO;

	public Ashfang(EntityType<? extends Ashfang> type, Level level) {
		super(type, level, BossEvent.BossBarColor.YELLOW);
		setPathfindingMalus(PathType.LAVA, 0);
		setPathfindingMalus(PathType.DAMAGE_FIRE, 0);
		setPathfindingMalus(PathType.DANGER_FIRE, 0);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(1, new StrikeGoal(this, 1.3) {
			@Override
			public boolean canUse() {
				return !hidden() && super.canUse();
			}

			@Override
			public boolean canContinueToUse() {
				return !hidden() && super.canContinueToUse();
			}
		});
		goalSelector.addGoal(2, new PatrolGoal());
		goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 32));
		goalSelector.addGoal(4, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, target -> strayed(target.position()) < 34));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(STAGE, BURNING);
	}

	/** Out of sight in its own storm. */
	public boolean hidden() {
		return entityData.get(STAGE) == STORM;
	}

	/** Lit up by the flash of a broken horn. */
	public boolean flaring() {
		return entityData.get(STAGE) == FLARE;
	}

	private void turn(int next) {
		entityData.set(STAGE, next);
		stage = 0;
		ambush = 0;
	}

	private void tell(String key) {
		for (Player player : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(48))) {
			player.displayClientMessage(Component.translatable("entity.lostworld.ashfang." + key), true);
		}
	}

	/** One tick of the second stage. */
	private void storm(ServerLevel server) {
		stage++;
		LivingEntity target = getTarget();
		if (entityData.get(STAGE) == BURNING) {
			if (enraged() && target != null && action() == Action.NONE) {
				act(Action.ROAR);
				turn(STORM);
				tell("storm");
				server.playSound(null, blockPosition(), Sounds.STORM, SoundSource.HOSTILE, 5, 1);
			}
			return;
		}
		if (entityData.get(STAGE) == FLARE) {
			if (stage > CLEAR && action() == Action.NONE && target != null) {
				turn(STORM);
				server.playSound(null, blockPosition(), Sounds.STORM, SoundSource.HOSTILE, 5, 1);
			}
			return;
		}
		if (stage % 160 == 0) {
			server.playSound(null, blockPosition(), Sounds.STORM, SoundSource.HOSTILE, 5, 0.9F + random.nextFloat() * 0.2F);
		}
		if (target == null) {
			if (stage > 200) {
				turn(BURNING);
			}
			return;
		}
		if (action() == Action.ROAR) {
			return;
		}
		// Without a horn left the storm blows itself out in the end.
		if (stage > 620) {
			flare(server, false);
			return;
		}
		ambush++;
		if (ambush == 1) {
			// Somewhere else behind the ash, on the far side of the ring from where it was.
			getNavigation().stop();
			double from = Math.atan2(target.getZ() - home().z, target.getX() - home().x) + Math.PI + (random.nextDouble() - 0.5) * 2.2;
			Vec3 spot = home().add(Math.cos(from) * 17, 0, Math.sin(from) * 17);
			server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 4, getZ(), 60, 2, 3, 2, 0.03);
			teleportTo(spot.x, home().y + 0.2, spot.z);
			playSound(SoundEvents.RAVAGER_AMBIENT, 2.4F, 0.35F);
		}
		int look = enraged() && getHealth() < getMaxHealth() * 0.2F ? 26 : 38;
		if (ambush < 1) {
			return;
		}
		if (ambush < 30) {
			setYRot(yaw(target.position()));
			yBodyRot = yHeadRot = getYRot();
		} else if (ambush == 30) {
			line = target.position().subtract(position()).multiply(1, 0, 1).normalize();
			playSound(SoundEvents.FIRECHARGE_USE, 2, 0.5F);
		} else if (ambush < 30 + look) {
			// The way it will come, drawn in embers.
			if (ambush % 3 == 0) {
				for (double d = 3; d < 60; d += 1.1) {
					Vec3 at = position().add(line.scale(d));
					if (strayed(at) > leash() + 5) {
						break;
					}
					server.sendParticles(ParticleTypes.FLAME, at.x, home().y + 0.3, at.z, 2, 0.5, 0.05, 0.5, 0.005);
					server.sendParticles(ParticleTypes.LAVA, at.x, home().y + 0.2, at.z, random.nextInt(8) == 0 ? 1 : 0, 0.3, 0, 0.3, 0);
				}
			}
			setYRot(yaw(position().add(line)));
			yBodyRot = yHeadRot = getYRot();
		} else if (ambush == 30 + look) {
			act(Action.CHARGE);
			playSound(SoundEvents.RAVAGER_ATTACK, 3, 0.4F);
		} else if (ambush < 30 + look + 60) {
			setDeltaMovement(line.x * 1.5, getDeltaMovement().y, line.z * 1.5);
			setYRot(yaw(position().add(line)));
			yBodyRot = yHeadRot = getYRot();
			for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.8), this::isPrey)) {
				if (victim.hurt(damageSources().mobAttack(this), 16)) {
					victim.setDeltaMovement(line.x * 1.4, 0.7, line.z * 1.4);
					victim.hurtMarked = true;
				}
			}
			if (strayed(position()) > leash() + 0.5 || horizontalCollision && ambush > 34 + look) {
				int horn = horn();
				setDeltaMovement(Vec3.ZERO);
				act(Action.NONE);
				if (horn >= 0 || horizontalCollision && strayed(position()) < leash() - 4) {
					if (horn >= 0) {
						shatter(server, horn);
					}
					flare(server, true);
				} else {
					// Slides to a halt at the edge and turns back into the ash.
					dust(4);
					ambush = -25;
				}
			}
		} else {
			ambush = 0;
		}
	}

	private float yaw(Vec3 to) {
		return (float) Math.toDegrees(Math.atan2(to.z - getZ(), to.x - getX())) - 90;
	}

	/** The horn it is about to run into, or -1. They stand where CavernBuilder puts them around the ring. */
	private int horn() {
		double a = Math.atan2(getZ() - home().z, getX() - home().x);
		int near = Math.floorMod((int) Math.round(a / (Math.PI * 2 / HORNS)), HORNS);
		double off = Math.abs(net.minecraft.util.Mth.wrapDegrees(Math.toDegrees(a - near * Math.PI * 2 / HORNS)));
		boolean stands = near % 7 != 0 && (broken & 1 << near) == 0;
		return stands && off < 9.5 && !level().getBlockState(foot(near)).isAir() ? near : -1;
	}

	private BlockPos foot(int horn) {
		double a = horn * Math.PI * 2 / HORNS;
		double r = Cavern.ARENA_RADIUS + 5;
		return BlockPos.containing(home().x + Math.cos(a) * r, home().y + 1, home().z + Math.sin(a) * r);
	}

	/** Breaks the upper part of a horn off; its pieces rain down. */
	private void shatter(ServerLevel server, int horn) {
		broken |= 1 << horn;
		double a = horn * Math.PI * 2 / HORNS;
		for (double t = 0.12; t < 1; t += 0.03) {
			double r = Cavern.ARENA_RADIUS + 5 - 11 * t * t;
			double x = home().x + Math.cos(a) * r;
			double z = home().z + Math.sin(a) * r;
			for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(x - 3, home().y + t * 14, z - 3), BlockPos.containing(x + 3, home().y + t * 25, z + 3))) {
				var state = server.getBlockState(pos);
				if (!state.is(Blocks.MAGMA_BLOCK) && !state.is(Blocks.BLACKSTONE) && !state.is(Blocks.SMOOTH_BASALT)) {
					continue;
				}
				if (random.nextInt(14) == 0) {
					FallingBlockEntity piece = FallingBlockEntity.fall(server, pos.immutable(), state);
					piece.dropItem = false;
					piece.disableDrop();
					piece.setDeltaMovement(-Math.cos(a) * 0.3 * random.nextDouble(), 0.3, -Math.sin(a) * 0.3 * random.nextDouble());
				} else {
					server.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
				}
			}
			server.sendParticles(ParticleTypes.EXPLOSION, x, home().y + t * 18, z, 1, 1, 1, 1, 0);
		}
		server.playSound(null, blockPosition(), Sounds.HORN_CRACK, SoundSource.HOSTILE, 5, 1);
	}

	private void flare(ServerLevel server, boolean dazed) {
		turn(FLARE);
		server.sendParticles(ParticleTypes.FLASH, getX(), getY() + 5, getZ(), 3, 1, 1, 1, 0);
		server.sendParticles(ParticleTypes.FLAME, getX(), getY() + 5, getZ(), 200, 5, 4, 5, 0.25);
		if (dazed) {
			act(Action.STUN);
			tell("dazed");
		}
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putInt("BrokenHorns", broken);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		broken = tag.getInt("BrokenHorns");
	}

	@Override
	protected double leash() {
		return 27;
	}

	/** Neither shot at from outside the ring nor drawn out of it. */
	@Override
	public boolean canAttack(LivingEntity target) {
		return strayed(target.position()) < leash() + 9 && super.canAttack(target);
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (source.getEntity() instanceof LivingEntity attacker && !attacker.equals(this) && strayed(attacker.position()) > leash() + 14) {
			if (level() instanceof ServerLevel server) {
				server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + getBbHeight() * 0.6, getZ(), 12, 1.5, 1.5, 1.5, 0.02);
			}
			return false;
		}
		if (hidden() && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			if (level() instanceof ServerLevel server) {
				server.sendParticles(ParticleTypes.ASH, getX(), getY() + getBbHeight() * 0.5, getZ(), 30, 1.5, 2, 1.5, 0.02);
			}
			amount *= 0.2F;
		}
		return super.hurt(source, action() == Action.STUN ? amount * 1.5F : amount);
	}

	@Override
	public void die(DamageSource source) {
		boolean first = !dead;
		super.die(source);
		if (first && level() instanceof ServerLevel server) {
			RisingChest.open(server, home());
		}
	}

	/** The edge of the ring is a wall for it, whatever carries it there. */
	private void keepInside() {
		Vec3 out = position().subtract(home()).multiply(1, 0, 1);
		double r = out.length();
		if (r > leash() + 12) {
			getNavigation().stop();
			setTarget(null);
			teleportTo(home().x, home().y + 0.2, home().z);
			setDeltaMovement(Vec3.ZERO);
		} else if (r > leash()) {
			Vec3 way = out.scale(1 / r);
			Vec3 v = getDeltaMovement();
			setDeltaMovement(v.subtract(way.scale(Math.max(0, v.dot(way)) + 0.05)));
			if (getTarget() == null && getNavigation().isDone()) {
				getNavigation().moveTo(home().x, home().y, home().z, 1);
			}
		}
	}

	/** The lava carries it like firm ground, a hand deep. */
	@Override
	public boolean canStandOnFluid(FluidState fluid) {
		return fluid.is(FluidTags.LAVA);
	}

	/** Paces its ring from one side to the other, resting in between. */
	private class PatrolGoal extends Goal {
		private int rest = 40;

		PatrolGoal() {
			setFlags(EnumSet.of(Flag.MOVE));
		}

		@Override
		public boolean canUse() {
			return getTarget() == null && action() == Action.NONE && (rest -= 2) <= 0;
		}

		@Override
		public boolean canContinueToUse() {
			return getTarget() == null && !getNavigation().isDone();
		}

		@Override
		public void start() {
			for (int i = 0; i < 8 && getNavigation().isDone(); i++) {
				double a = random.nextDouble() * Math.PI * 2;
				double r = (leash() - 5) * Math.sqrt(random.nextDouble());
				getNavigation().moveTo(home().x + Math.cos(a) * r, home().y, home().z + Math.sin(a) * r, 0.75);
			}
		}

		@Override
		public void stop() {
			rest = 60 + random.nextInt(140);
			getNavigation().stop();
			if (getTarget() == null && random.nextInt(4) == 0) {
				act(Action.ROAR);
			}
		}
	}

	@Override
	protected Action special(double distance) {
		if (hidden()) {
			return Action.NONE;
		}
		int roll = random.nextInt(10);
		if (distance < 8) {
			return roll < 5 ? Action.TAIL : roll < 8 ? Action.STOMP : Action.ROAR;
		}
		return distance > 30 ? Action.NONE : roll < 5 ? Action.CHARGE : roll < 9 ? Action.STOMP : Action.ROAR;
	}

	@Override
	protected void land(Action action) {
		super.land(action);
		LivingEntity target = getTarget();
		if (action == Action.ROAR) {
			for (Player player : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(20))) {
				player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120));
				player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
			}
		} else if (action == Action.STOMP) {
			double aim = target == null ? Math.toRadians(getYRot() + 90) : Math.atan2(target.getZ() - getZ(), target.getX() - getX());
			int rays = enraged() ? 7 : 3;
			for (int i = 0; i < rays; i++) {
				double a = aim + (i - (rays - 1) / 2.0) * (enraged() ? 0.55 : 0.35);
				fissures.add(new double[] {getX() + Math.cos(a) * 3, getY(), getZ() + Math.sin(a) * 3, Math.cos(a), Math.sin(a), 22});
			}
		} else if (action == Action.CHARGE && target != null && !hidden()) {
			rush = target.position().subtract(position()).multiply(1, 0, 1).normalize();
			playSound(SoundEvents.RAVAGER_ATTACK, 2F, 0.5F);
		}
	}

	@Override
	public boolean doHurtTarget(Entity target) {
		if (enraged()) {
			target.igniteForSeconds(4);
		}
		return super.doHurtTarget(target);
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (ambush <= 68 || !hidden()) {
			keepInside();
		}
		storm((ServerLevel) level());
		int t = tickCount - actionStart;
		if (!hidden() && action() == Action.CHARGE && t > Action.CHARGE.hit && t < 28 && strayed(position().add(rush.scale(2))) < leash()) {
			setDeltaMovement(rush.x * 1.05, getDeltaMovement().y, rush.z * 1.05);
			setYRot((float) Math.toDegrees(Math.atan2(rush.z, rush.x)) - 90);
			for (LivingEntity victim : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(1), this::isPrey)) {
				if (victim.hurt(damageSources().mobAttack(this), 14)) {
					victim.setDeltaMovement(rush.x * 1.5, 0.6, rush.z * 1.5);
					victim.hurtMarked = true;
				}
			}
		}
		ServerLevel server = (ServerLevel) level();
		for (Iterator<double[]> all = fissures.iterator(); all.hasNext();) {
			double[] f = all.next();
			f[0] += f[3];
			f[2] += f[4];
			BlockPos pos = BlockPos.containing(f[0], f[1], f[2]);
			for (int k = 0; k < 2 && !server.getBlockState(pos).getCollisionShape(server, pos).isEmpty(); k++) {
				pos = pos.above();
			}
			f[1] = pos.getY();
			server.sendParticles(ParticleTypes.FLAME, f[0], f[1] + 0.3, f[2], 10, 0.3, 0.5, 0.3, 0.05);
			server.sendParticles(ParticleTypes.LAVA, f[0], f[1] + 0.2, f[2], 2, 0.2, 0.1, 0.2, 0);
			for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(0.7, 1.2, 0.7), this::isPrey)) {
				if (victim.hurt(damageSources().mobAttack(this), 8)) {
					victim.igniteForSeconds(4);
				}
			}
			if (--f[5] <= 0) {
				all.remove();
			}
		}
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (level().isClientSide && !hidden() && random.nextInt(enraged() ? 2 : 5) == 0) {
			level().addParticle(random.nextInt(3) == 0 ? ParticleTypes.LAVA : ParticleTypes.LARGE_SMOKE, getRandomX(0.7), getRandomY(), getRandomZ(0.7), 0, 0.03, 0);
		}
	}
}
