package com.lostworld.entity;

import java.util.ArrayList;
import java.util.List;

import com.lostworld.Homestead;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Lord of the air under the dome. Wheels around its island, dives through its foes, and calls lightning down with its crest. While the
 * crest is charging it glows: a good blow now and the charge goes into the beast itself, it drops like a stone and lies stunned.
 */
public class Stormcrest extends Boss implements Winged {
	public enum Mode { PERCH, CIRCLE, DIVE, CHARGE, BOLTS, GUST, FALLEN, HOME }

	private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(Stormcrest.class, EntityDataSerializers.INT);
	private static final double WAKES = 34;
	private static final int CHARGES = 62;
	/** Damage that breaks a charge. */
	private static final float BREAKS = 5;
	private final Wings wings = new Wings();
	private int time;
	private double angle;
	private double pace = 0.8;
	private float broken;
	private Mode before = Mode.DIVE;
	private final List<Bolt> bolts = new ArrayList<>();

	private static final class Bolt {
		final Vec3 at;
		int left;

		Bolt(Vec3 at, int left) {
			this.at = at;
			this.left = left;
		}
	}

	public Stormcrest(EntityType<? extends Stormcrest> type, Level level) {
		super(type, level, BossEvent.BossBarColor.PURPLE);
		setNoGravity(true);
	}

	@Override
	protected void registerGoals() {
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, target -> mode() != Mode.PERCH || target.distanceToSqr(this) < WAKES * WAKES));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(MODE, 0);
	}

	public Mode mode() {
		return Mode.values()[entityData.get(MODE)];
	}

	private void mode(Mode next) {
		entityData.set(MODE, next.ordinal());
		time = 0;
	}

	/** Its crest is full of light. */
	public boolean charged() {
		return mode() == Mode.CHARGE || mode() == Mode.BOLTS;
	}

	@Override
	public Wings wings() {
		return wings;
	}

	@Override
	protected boolean walks() {
		return false;
	}

	@Override
	protected double leash() {
		return 130;
	}

	@Override
	protected double barRange() {
		return 120;
	}

	@Override
	protected Action special(double distance) {
		return Action.NONE;
	}

	private void tell(String key) {
		for (Player player : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(80))) {
			player.displayClientMessage(Component.translatable("entity.lostworld.stormcrest." + key), true);
		}
	}

	// ---- body --------------------------------------------------------------------------------------------------

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide) {
			Mode mode = mode();
			wings.tick(this, mode == Mode.CHARGE || mode == Mode.BOLTS || mode == Mode.GUST);
			if (charged() && isAlive()) {
				Vec3 crest = crest();
				for (int i = 0; i < 3; i++) {
					level().addParticle(ParticleTypes.ELECTRIC_SPARK, crest.x + random.nextGaussian() * 0.8, crest.y + random.nextGaussian() * 0.8, crest.z + random.nextGaussian() * 0.8, random.nextGaussian() * 0.3, random.nextGaussian() * 0.3, random.nextGaussian() * 0.3);
				}
			}
			return;
		}
		if (level() instanceof ServerLevel server && isAlive() && !frozen()) {
			strikes(server);
			if (mode() == Mode.FALLEN) {
				fallen(server);
			}
		}
	}

	private Vec3 crest() {
		return position().add(Pteranodon.heading(getYRot(), 0).scale(3.6)).add(0, getBbHeight() * 0.9, 0);
	}

	private void fallen(ServerLevel server) {
		time++;
		if (!onGround()) {
			act(Action.STUN);
			if (time % 3 == 0) {
				server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 2, getZ(), 4, 1.5, 1, 1.5, 0.02);
			}
		} else if (action() == Action.STUN) {
			if (tickCount % 6 == 0) {
				server.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1.5, getZ(), 8, 2, 1, 2, 0.2);
			}
		} else {
			// Up again, and angry.
			mode(Mode.CIRCLE);
			setDeltaMovement(0, 1.1, 0);
			act(Action.ROAR);
			playSound(SoundEvents.ENDER_DRAGON_FLAP, 3, 0.7F);
		}
	}

	@Override
	public void travel(Vec3 input) {
		if (frozen()) {
			return;
		}
		if (isControlledByLocalInstance()) {
			if (isDeadOrDying() || mode() == Mode.FALLEN) {
				boolean ground = onGround();
				Vec3 v = getDeltaMovement();
				setDeltaMovement(v.x * (ground ? 0.5 : 0.97), Math.max(-1.6, v.y - 0.07), v.z * (ground ? 0.5 : 0.97));
				setXRot(Mth.approach(getXRot(), ground ? 0 : 40, 4));
				move(MoverType.SELF, getDeltaMovement());
				if (!ground && onGround() && v.y < -0.5) {
					dust(5);
					sweep(3, 6, 0.8, 0.4);
					if (isAlive()) {
						act(Action.STUN);
					}
				}
			} else {
				move(MoverType.SELF, getDeltaMovement());
			}
		}
		calculateEntityAnimation(!onGround());
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (source.is(DamageTypeTags.IS_LIGHTNING) || source.is(DamageTypeTags.IS_FALL)) {
			return false;
		}
		Mode mode = mode();
		if (mode == Mode.FALLEN) {
			amount *= 1.6F;
		}
		boolean hurt = super.hurt(source, amount);
		if (hurt && !level().isClientSide && isAlive() && mode == Mode.CHARGE && source.getEntity() instanceof LivingEntity) {
			broken += amount;
			if (broken >= BREAKS) {
				bolts.clear();
				mode(Mode.FALLEN);
				act(Action.STUN);
				((ServerLevel) level()).sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 3, getZ(), 160, 2.5, 2, 2.5, 0.6);
				playSound(SoundEvents.TRIDENT_THUNDER.value(), 4, 1.3F);
				tell("falls");
				if (source.getEntity() instanceof ServerPlayer player) {
					Homestead.award(player, "short_circuit", "done");
				}
			}
		}
		return hurt;
	}

	@Override
	public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
	}

	// ---- the fight ---------------------------------------------------------------------------------------------

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (frozen() || !(level() instanceof ServerLevel server) || mode() == Mode.FALLEN) {
			return;
		}
		time++;
		LivingEntity target = getTarget();
		if (target == null) {
			rest();
			return;
		}
		switch (mode()) {
			case PERCH, HOME -> {
				act(Action.ROAR);
				playSound(SoundEvents.TRIDENT_THUNDER.value(), 4, 0.7F);
				tell("wakes");
				mode(Mode.CIRCLE);
				setDeltaMovement(0, 0.9, 0);
				pace = 0.4;
			}
			case CIRCLE -> circle(target);
			case DIVE -> dive(target);
			case CHARGE -> charge(server, target);
			case BOLTS -> bolts(server, target);
			case GUST -> gust(server, target);
			default -> {
			}
		}
	}

	/** Back to its island, down onto the nest, and asleep. */
	private void rest() {
		if (mode() == Mode.PERCH) {
			setDeltaMovement(0, onGround() ? -0.05 : -0.2, 0);
			setXRot(Mth.approach(getXRot(), 0, 3));
			if (tickCount % 20 == 0) {
				heal(2);
			}
			return;
		}
		if (mode() != Mode.HOME) {
			mode(Mode.HOME);
		}
		Vec3 way = home().subtract(position());
		double flat = way.horizontalDistance();
		if (flat < 2.5 && way.y > -14) {
			setDeltaMovement(way.x * 0.06, onGround() ? -0.05 : -0.18, way.z * 0.06);
			setXRot(Mth.approach(getXRot(), -12, 2));
			if (onGround() || time > 1200) {
				mode(Mode.PERCH);
			}
			return;
		}
		course(home().add(0, flat > 14 ? 12 : Math.max(0, flat * 0.5), 0), Mth.clamp(flat * 0.05, 0.3, 0.9), 5);
	}

	/** Around whoever it fights, high up; around its island if they are below it. */
	private void circle(LivingEntity target) {
		Vec3 middle = target.position().y > home().y + 6 || strayed(target.position()) > 40 ? target.position() : home();
		double round = 25;
		angle += 0.95 / round;
		Vec3 to = middle.add(Math.cos(angle) * round, 13 + Math.sin(time * 0.04) * 4, Math.sin(angle) * round);
		if (to.distanceToSqr(position()) > 45 * 45) {
			angle = Math.atan2(getZ() - middle.z, getX() - middle.x);
		}
		course(to, 1.0, 5.5F);
		if (time > (enraged() ? 60 : 100) && hasLineOfSight(target)) {
			int roll = random.nextInt(10);
			Mode next = roll < 4 ? Mode.DIVE : roll < 8 ? Mode.CHARGE : Mode.GUST;
			if (next == before) {
				next = next == Mode.CHARGE ? Mode.DIVE : Mode.CHARGE;
			}
			before = next;
			broken = 0;
			mode(next);
			if (next == Mode.DIVE) {
				playSound(SoundEvents.PHANTOM_SWOOP, 4, 0.4F);
			} else if (next == Mode.CHARGE) {
				playSound(SoundEvents.BEACON_POWER_SELECT, 4, 0.6F);
				tell("charges");
			}
		}
	}

	private void dive(LivingEntity target) {
		LivingEntity mount = target.getVehicle() instanceof LivingEntity one ? one : null;
		Vec3 aim = target.position().add(0, target.getBbHeight() * 0.5, 0);
		Vec3 way = aim.subtract(position().add(0, 1.5, 0));
		boolean past = time > 12 && way.dot(getDeltaMovement()) < 0;
		if (!past) {
			course(aim.add(0, -1.5, 0), enraged() ? 1.55 : 1.35, enraged() ? 6.5F : 5);
		}
		if (time > 6 && getBoundingBox().inflate(1.4).intersects(target.getBoundingBox())) {
			float damage = (float) getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
			act(Action.BITE);
			target.hurt(damageSources().mobAttack(this), mount == null ? damage : damage * 0.6F);
			if (mount != null) {
				mount.hurt(damageSources().mobAttack(this), damage * 0.6F);
			}
			Vec3 push = getDeltaMovement().normalize().scale(0.9);
			(mount == null ? target : mount).push(push.x, 0.45, push.z);
			target.hurtMarked = true;
			past = true;
		}
		if (past || time > 90 || horizontalCollision && time > 10) {
			mode(Mode.CIRCLE);
			angle = Math.toRadians(getYRot()) + Math.PI / 2;
		}
	}

	private void charge(ServerLevel server, LivingEntity target) {
		hover(target, 0.3);
		if (time % 8 == 0) {
			playSound(SoundEvents.AMETHYST_BLOCK_RESONATE, 3, 0.5F + time * 0.018F);
		}
		if (time >= CHARGES) {
			mode(Mode.BOLTS);
		}
	}

	private void bolts(ServerLevel server, LivingEntity target) {
		hover(target, 0.3);
		int count = enraged() ? 7 : 4;
		if (time % 13 == 1 && time / 13 < count) {
			// Where they will be if they fly straight on.
			LivingEntity body = target.getVehicle() instanceof LivingEntity mount ? mount : target;
			Vec3 pace = body.position().subtract(body.xOld, body.yOld, body.zOld);
			bolts.add(new Bolt(target.position().add(pace.scale(17)), 17));
		} else if (time > count * 13 + 10) {
			mode(Mode.CIRCLE);
		}
	}

	private void strikes(ServerLevel server) {
		for (Bolt bolt : List.copyOf(bolts)) {
			bolt.left--;
			if (bolt.left > 0) {
				for (int k = 0; k < 12; k++) {
					double a = k * Math.PI / 6 + tickCount * 0.2;
					server.sendParticles(ParticleTypes.ELECTRIC_SPARK, bolt.at.x + Math.cos(a) * 3, bolt.at.y + 0.6, bolt.at.z + Math.sin(a) * 3, 1, 0.05, 0.05, 0.05, 0.01);
				}
				server.sendParticles(ParticleTypes.END_ROD, bolt.at.x, bolt.at.y + 3, bolt.at.z, 2, 0.1, 3, 0.1, 0);
				continue;
			}
			bolts.remove(bolt);
			LightningBolt flash = EntityType.LIGHTNING_BOLT.create(server);
			if (flash != null) {
				flash.moveTo(bolt.at);
				flash.setVisualOnly(true);
				server.addFreshEntity(flash);
			}
			AABB reach = new AABB(bolt.at.x - 3.2, bolt.at.y - 5, bolt.at.z - 3.2, bolt.at.x + 3.2, bolt.at.y + 7, bolt.at.z + 3.2);
			for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, reach, one -> one != this && one.isAlive() && !(one instanceof Dinosaur dino && dino.ownerId() == null))) {
				victim.hurt(damageSources().lightningBolt(), 9);
			}
		}
	}

	/** Beats the air against its foe: gliders are blown away, and on an island one had better not stand at the edge. */
	private void gust(ServerLevel server, LivingEntity target) {
		hover(target, 0.2);
		if (time < 18) {
			return;
		}
		Vec3 mouth = position().add(0, 2.5, 0);
		Vec3 way = target.position().add(0, 1, 0).subtract(mouth);
		Vec3 ahead = way.normalize();
		for (int i = 0; i < 10; i++) {
			Vec3 to = ahead.scale(1.4).add(random.nextGaussian() * 0.25, random.nextGaussian() * 0.2, random.nextGaussian() * 0.25);
			server.sendParticles(ParticleTypes.CLOUD, mouth.x + random.nextGaussian() * 2.5, mouth.y + random.nextGaussian(), mouth.z + random.nextGaussian() * 2.5, 0, to.x, to.y, to.z, 1);
		}
		if (time % 5 == 0) {
			playSound(SoundEvents.ENDER_DRAGON_FLAP, 3, 0.6F);
			for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(28), one -> one != this && one.isAlive() && !one.isPassenger() && canAttack(one))) {
				Vec3 there = victim.position().subtract(position());
				if (there.normalize().dot(ahead) > 0.75) {
					victim.setDeltaMovement(victim.getDeltaMovement().add(ahead.x * 0.42, 0.12, ahead.z * 0.42));
					victim.hurtMarked = true;
				}
			}
		}
		if (time > 48) {
			mode(Mode.CIRCLE);
		}
	}

	/** Nearly on the spot, face to its foe, a little above them. */
	private void hover(LivingEntity target, double speed) {
		Vec3 way = target.position().subtract(position());
		setYRot(Mth.approachDegrees(getYRot(), (float) Math.toDegrees(Math.atan2(way.z, way.x)) - 90, 5));
		yBodyRot = yHeadRot = getYRot();
		setXRot(Mth.approach(getXRot(), -22, 3));
		double flat = way.horizontalDistance();
		Vec3 ahead = way.multiply(1, 0, 1).normalize().scale(flat > 24 ? speed : flat < 12 ? -speed : 0);
		double up = Mth.clamp((way.y + 7) * 0.05, -0.3, 0.3);
		setDeltaMovement(getDeltaMovement().lerp(new Vec3(ahead.x, up + Math.sin(tickCount * 0.3) * 0.05, ahead.z), 0.12));
		pace = 0.5;
	}

	/** Forward along its heading, turning towards a place no faster than its wings allow. */
	private void course(Vec3 to, double speed, float most) {
		Vec3 way = to.subtract(position());
		if (horizontalCollision) {
			way = way.add(0, 24, 0);
		}
		pace += (speed - pace) * 0.08;
		setYRot(Mth.approachDegrees(getYRot(), (float) Math.toDegrees(Math.atan2(way.z, way.x)) - 90, most));
		yBodyRot = yHeadRot = getYRot();
		setXRot(Mth.approach(getXRot(), Mth.clamp((float) -Math.toDegrees(Math.atan2(way.y, Math.max(2, way.horizontalDistance()))), -45, 60), 4));
		setDeltaMovement(getDeltaMovement().lerp(Pteranodon.heading(getYRot(), getXRot()).scale(pace), 0.3));
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		bolts.clear();
		if (!level().isClientSide) {
			tell("dead");
			for (Player player : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(100))) {
				if (player instanceof ServerPlayer one) {
					Homestead.award(one, "stormcrest", "done");
				}
			}
			level().playSound(null, blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.HOSTILE, 5, 0.5F);
		}
	}
}
