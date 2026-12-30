package com.lostworld.entity;

import java.util.List;

import com.lostworld.Glacier;
import com.lostworld.LostWorld;
import com.lostworld.block.GlacierBrazierBlock;
import com.lostworld.world.HeartTemple;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Keeper of the Heart, asleep in the ice until somebody comes close. Blows glance off its armour of rime. Beside a burning brazier the
 * armour bursts, the fire goes out with it, and for a while the beast can be hurt. Its breath puts fires out from a distance.
 */
public class Rimecrest extends Boss {
	private static final EntityDataAccessor<Boolean> ARMORED = SynchedEntityData.defineId(Rimecrest.class, EntityDataSerializers.BOOLEAN);
	private static final double WAKES = 15;
	private static final double MELTS = 7.5;
	private static final int BARE = 360;
	/** Ticks until the armour has grown back. */
	private int bare;
	/** Ticks its breath still lasts. */
	private int breath;
	private Vec3 rush = Vec3.ZERO;

	public Rimecrest(EntityType<? extends Rimecrest> type, Level level) {
		super(type, level, BossEvent.BossBarColor.BLUE);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(1, new StrikeGoal(this, 1.3));
		goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 32));
		goalSelector.addGoal(4, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, target -> strayed(target.position()) < 30));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(ARMORED, true);
	}

	public boolean armored() {
		return entityData.get(ARMORED);
	}

	private void tell(String key) {
		for (Player player : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(48))) {
			player.displayClientMessage(Component.translatable("entity.lostworld.rimecrest." + key), true);
		}
	}

	@Override
	protected double leash() {
		return level().dimension() == Glacier.LEVEL ? HeartTemple.ARENA_RADIUS : 60;
	}

	@Override
	public void tick() {
		super.tick();
		if (level() instanceof ServerLevel server && frozen() && tickCount % 10 == 0) {
			Player near = server.getNearestPlayer(getX(), getY(), getZ(), WAKES, one -> one instanceof Player player && player.isAlive() && !player.isSpectator());
			if (near != null) {
				wake(server);
			}
		}
	}

	private void wake(ServerLevel server) {
		AABB block = getBoundingBox().inflate(5, 3, 16);
		BlockParticleOption shard = new BlockParticleOption(ParticleTypes.BLOCK, LostWorld.CLEAR_ICE.defaultBlockState());
		for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(block.getMinPosition()), BlockPos.containing(block.getMaxPosition()))) {
			if (server.getBlockState(pos).is(LostWorld.CLEAR_ICE) && pos.getY() < getY() + 14) {
				server.removeBlock(pos, false);
				server.sendParticles(shard, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 3, 0.4, 0.4, 0.4, 0.15);
			}
		}
		setFrozen(false);
		settle(position());
		playSound(SoundEvents.GLASS_BREAK, 4, 0.4F);
		act(Action.ROAR);
		tell("wakes");
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		// The falling ice is its own doing.
		if (source.is(DamageTypes.FALLING_BLOCK) || source.is(DamageTypeTags.IS_FREEZING)) {
			return false;
		}
		if (armored() && !frozen() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			amount *= source.is(DamageTypeTags.IS_FIRE) ? 0.4F : 0.15F;
			if (level() instanceof ServerLevel server) {
				server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BLUE_ICE.defaultBlockState()), getX(), getY() + getBbHeight() * 0.6, getZ(), 10, 1.4, 1.6, 1.4, 0.1);
				playSound(SoundEvents.GLASS_HIT, 1.6F, 0.6F);
				if (source.getEntity() instanceof Player && random.nextInt(5) == 0) {
					tell("armour");
				}
			}
		} else if (action() == Action.STUN) {
			amount *= 1.4F;
		}
		return super.hurt(source, amount);
	}

	/** Something hot close by, or null. A brazier comes first. */
	private BlockPos fire(ServerLevel server) {
		BlockPos other = null;
		int r = (int) MELTS;
		for (BlockPos pos : BlockPos.betweenClosed(blockPosition().offset(-r, -1, -r), blockPosition().offset(r, 2, r))) {
			if (pos.distToCenterSqr(getX(), pos.getY() + 0.5, getZ()) > MELTS * MELTS) {
				continue;
			}
			BlockState state = server.getBlockState(pos);
			if (state.is(Glacier.BRAZIER) && state.getValue(GlacierBrazierBlock.LIT)) {
				return pos.immutable();
			}
			if (state.is(BlockTags.FIRE) || state.is(BlockTags.CAMPFIRES) && state.getValue(BlockStateProperties.LIT) || state.getFluidState().is(FluidTags.LAVA)) {
				other = pos.immutable();
			}
		}
		return other;
	}

	private void armour(ServerLevel server) {
		if (armored()) {
			BlockPos hot = tickCount % 5 == 0 && action() != Action.ROAR ? fire(server) : null;
			if (hot == null) {
				return;
			}
			GlacierBrazierBlock.quench(server, hot);
			entityData.set(ARMORED, false);
			bare = enraged() ? BARE * 2 / 3 : BARE;
			breath = 0;
			act(Action.STUN);
			getNavigation().stop();
			server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BLUE_ICE.defaultBlockState()), getX(), getY() + getBbHeight() * 0.6, getZ(), 220, 2, 2.5, 3, 0.3);
			server.sendParticles(ParticleTypes.CLOUD, getX(), getY() + getBbHeight() * 0.5, getZ(), 60, 2, 2, 2, 0.08);
			playSound(SoundEvents.GLASS_BREAK, 4, 0.5F);
			playSound(SoundEvents.FIRE_EXTINGUISH, 3, 0.6F);
			tell("bare");
		} else if (--bare <= 0 && action() == Action.NONE) {
			entityData.set(ARMORED, true);
			act(Action.ROAR);
			server.sendParticles(ParticleTypes.SNOWFLAKE, getX(), getY() + getBbHeight() * 0.5, getZ(), 160, 2, 3, 3, 0.05);
			playSound(SoundEvents.PLAYER_HURT_FREEZE, 3, 0.4F);
			tell("frost");
		}
	}

	@Override
	protected Action special(double distance) {
		int roll = random.nextInt(10);
		if (distance < 8) {
			return roll < 4 ? Action.TAIL : roll < 7 ? Action.STOMP : Action.SPIT;
		}
		return distance > 34 ? Action.NONE : roll < 4 ? Action.SPIT : roll < 7 ? Action.CHARGE : Action.STOMP;
	}

	@Override
	protected void land(Action action) {
		super.land(action);
		LivingEntity target = getTarget();
		if (action == Action.SPIT) {
			breath = 34;
			playSound(SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 3, 0.4F);
		} else if (action == Action.STOMP) {
			icicles(enraged() ? 9 : 5);
		} else if (action == Action.CHARGE && target != null) {
			rush = target.position().subtract(position()).multiply(1, 0, 1).normalize();
			playSound(SoundEvents.RAVAGER_ATTACK, 2F, 0.5F);
		}
	}

	/** The stamp shakes ice from the dome: one piece over every player, the rest wherever. */
	private void icicles(int count) {
		if (!(level() instanceof ServerLevel server)) {
			return;
		}
		List<Player> players = server.getEntitiesOfClass(Player.class, getBoundingBox().inflate(40, 20, 40), one -> !one.isSpectator() && canAttack(one));
		for (int i = 0; i < count + players.size(); i++) {
			Vec3 spot = i < players.size() ? players.get(i).position() : home().add((random.nextDouble() - 0.5) * 34, 0, (random.nextDouble() - 0.5) * 34);
			if (strayed(spot) > leash() - 2) {
				continue;
			}
			BlockPos pos = BlockPos.containing(spot.x, home().y + 2, spot.z);
			int free = 0;
			while (free < 16 && server.getBlockState(pos.above()).isAir()) {
				pos = pos.above();
				free++;
			}
			if (free < 5) {
				continue;
			}
			FallingBlockEntity ice = FallingBlockEntity.fall(server, pos, Blocks.BLUE_ICE.defaultBlockState());
			ice.disableDrop();
			ice.dropItem = false;
			ice.setHurtsEntities(0.9F, 11);
			// A ring of frost shows where it comes down.
			for (int k = 0; k < 14; k++) {
				double a = k * Math.PI / 7;
				server.sendParticles(ParticleTypes.SNOWFLAKE, spot.x + Math.cos(a) * 1.1, home().y + 0.2, spot.z + Math.sin(a) * 1.1, 2, 0.05, 0.1, 0.05, 0.002);
			}
		}
		playSound(SoundEvents.GLASS_BREAK, 2.5F, 0.7F);
	}

	private void breathe(ServerLevel server) {
		breath--;
		LivingEntity target = getTarget();
		if (target != null) {
			// Turns after its prey, but slowly: running round it works.
			float want = (float) Math.toDegrees(Math.atan2(target.getZ() - getZ(), target.getX() - getX())) - 90;
			setYRot(net.minecraft.util.Mth.approachDegrees(getYRot(), want, 2.2F));
		}
		yBodyRot = yHeadRot = getYRot();
		getNavigation().stop();
		setDeltaMovement(0, getDeltaMovement().y, 0);
		Vec3 ahead = Vec3.directionFromRotation(0, getYRot());
		Vec3 mouth = position().add(ahead.scale(4.5)).add(0, getBbHeight() * 0.75, 0);
		for (int i = 0; i < 16; i++) {
			// A count of zero makes the spread a direction.
			Vec3 way = ahead.scale(11 + random.nextDouble() * 5).add((random.nextDouble() - 0.5) * 9, -getBbHeight() * 0.72 + random.nextDouble(), (random.nextDouble() - 0.5) * 9).scale(0.07);
			server.sendParticles(i % 3 == 0 ? ParticleTypes.CLOUD : ParticleTypes.SNOWFLAKE, mouth.x, mouth.y, mouth.z, 0, way.x, way.y, way.z, 1);
		}
		if (breath % 5 != 0) {
			return;
		}
		for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(17, 3, 17), this::isPrey)) {
			if (inBreath(victim.position(), ahead) && hasLineOfSight(victim) && victim.hurt(damageSources().mobAttack(this), 4)) {
				victim.setTicksFrozen(Math.min(victim.getTicksRequiredToFreeze() + 100, victim.getTicksFrozen() + 50));
				victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 1));
			}
		}
		for (BlockPos pos : BlockPos.betweenClosed(blockPosition().offset(-17, 0, -17), blockPosition().offset(17, 1, 17))) {
			if (server.getBlockState(pos).is(Glacier.BRAZIER) && inBreath(Vec3.atCenterOf(pos), ahead)) {
				GlacierBrazierBlock.quench(server, pos.immutable());
			}
		}
	}

	private boolean inBreath(Vec3 spot, Vec3 ahead) {
		Vec3 way = spot.subtract(position()).multiply(1, 0, 1);
		double far = way.length();
		return far < 17 && way.scale(1 / Math.max(0.1, far)).dot(ahead) > 0.86;
	}

	@Override
	public boolean isImmobile() {
		return super.isImmobile() || action() == Action.ROAR;
	}

	@Override
	public void aiStep() {
		// Not in customServerAiStep: dazed it is immobile, and the armour has to go on growing.
		if (level() instanceof ServerLevel server && isAlive() && !frozen() && !isNoAi()) {
			armour(server);
			if (breath > 0) {
				if (action() == Action.STUN) {
					breath = 0;
				} else {
					breathe(server);
				}
			}
			int t = tickCount - actionStart;
			if (action() == Action.CHARGE && t > Action.CHARGE.hit && t < 30 && strayed(position().add(rush.scale(2.5))) < leash() - 2) {
				setDeltaMovement(rush.x * 1.05, getDeltaMovement().y, rush.z * 1.05);
				setYRot((float) Math.toDegrees(Math.atan2(rush.z, rush.x)) - 90);
				for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(1), this::isPrey)) {
					if (victim.hurt(damageSources().mobAttack(this), 13)) {
						victim.setDeltaMovement(rush.x * 1.4, 0.6, rush.z * 1.4);
						victim.hurtMarked = true;
					}
				}
			}
			keepInside();
		}
		super.aiStep();
		if (level().isClientSide && !frozen() && random.nextInt(armored() ? 2 : 6) == 0) {
			level().addParticle(ParticleTypes.SNOWFLAKE, getRandomX(0.8), getRandomY(), getRandomZ(0.8), 0, -0.02, 0);
		}
	}

	/** Its hall has one door, and it does not use it. */
	private void keepInside() {
		if (level().dimension() != Glacier.LEVEL) {
			return;
		}
		if (strayed(position()) > leash() + 6 || getY() < home().y - 6) {
			getNavigation().stop();
			setTarget(null);
			teleportTo(home().x, home().y + 0.2, home().z);
			setDeltaMovement(Vec3.ZERO);
		}
	}

	@Override
	public void die(DamageSource source) {
		boolean first = !dead;
		super.die(source);
		if (first && level() instanceof ServerLevel server) {
			tell("falls");
			if (server.dimension() == Glacier.LEVEL) {
				HeartTemple.openHeart(server, position());
				for (net.minecraft.server.level.ServerPlayer near : server.getEntitiesOfClass(net.minecraft.server.level.ServerPlayer.class, getBoundingBox().inflate(60))) {
					com.lostworld.Homestead.award(near, "rimecrest", "done");
				}
			}
		}
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putBoolean("Armoured", armored());
		tag.putInt("Bare", bare);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		entityData.set(ARMORED, !tag.contains("Armoured") || tag.getBoolean("Armoured"));
		bare = tag.getInt("Bare");
	}
}
