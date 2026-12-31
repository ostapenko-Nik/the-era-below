package com.lostworld.entity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

import com.lostworld.Deep;
import com.lostworld.Homestead;
import com.lostworld.Sounds;
import com.lostworld.world.DeepShape;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Longer than a ship, its back an island. Leeches the size of a man have driven it mad; whoever climbs up and tears them off sets it free
 * instead of killing it. What one stands on is worked out by the client of whoever stands there, from the same {@link LeviathanShape} that is drawn.
 */
public class Leviathan extends Entity {
	public enum Mode {
		ASLEEP(0), CIRCLE(130), SHAKE(100), SPOUT(80), DIVE(300), INHALE(130), FREE(0);

		public final int length;

		Mode(int length) {
			this.length = length;
		}
	}

	/** Where the leeches sit: aside and ahead of the middle. The last one, on the crown, is their queen. */
	public static final double[][] SPOTS = {{-3.4, 24}, {3.6, 13}, {-4.2, 1}, {3.2, -9}, {0, -18}, {0, 34}};
	public static final int QUEEN = SPOTS.length - 1;
	private static final float HEALTH = 60;
	private static final float QUEEN_HEALTH = 150;
	private static final double ROUND = 38;
	/** Height of the axis while its back is out of the water. */
	private static final double AFLOAT = DeepShape.LEVEL + 0.9 - 4.5;
	private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(Leviathan.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> ALIVE = SynchedEntityData.defineId(Leviathan.class, EntityDataSerializers.INT);
	/** Those the client knows, so that nobody has to look for them at each step. */
	public static final Set<Leviathan> SEEN = Collections.newSetFromMap(new WeakHashMap<>());

	private final ServerBossEvent bar = new ServerBossEvent(Component.translatable("entity.lostworld.leviathan"), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_6);
	private final float[] health = new float[SPOTS.length];
	private final Leech[] leeches = new Leech[SPOTS.length];
	private final List<Vec3> spouts = new ArrayList<>();
	private Vec3 home;
	private double angle;
	private double pace;
	private int time;
	private int alone;
	private int gift = 24000;
	/** Ticks since the mode began, on both sides. */
	public int since;
	private int steps;
	private Vec3 next = Vec3.ZERO;
	private float nextYaw;
	/** Where the ground under the feet of the local player is, set once a tick by the client after everything has moved. */
	public Vec3 deck;
	public float deckYaw;
	/** Opening of the mouth and strength of the tail, smoothed; for the client. */
	public float gape;
	public float gapeO;
	public float strength = 0.2F;
	/** Somebody walks on the tail: it keeps still, or its back would not be where it seems. */
	public boolean trodden;

	public Leviathan(EntityType<? extends Leviathan> type, Level level) {
		super(type, level);
		noPhysics = true;
		noCulling = true;
		for (int i = 0; i < health.length; i++) {
			health[i] = i == QUEEN ? QUEEN_HEALTH : HEALTH;
		}
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(MODE, 0);
		builder.define(ALIVE, (1 << SPOTS.length) - 1);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (MODE.equals(key)) {
			since = 0;
		}
	}

	public Mode mode() {
		return Mode.values()[entityData.get(MODE)];
	}

	public void mode(Mode mode) {
		entityData.set(MODE, mode.ordinal());
		since = 0;
		time = 0;
		spouts.clear();
	}

	public boolean leech(int i) {
		return (entityData.get(ALIVE) >> i & 1) != 0;
	}

	public boolean free() {
		return mode() == Mode.FREE;
	}

	/** The middle of the vault it lives in. */
	public void settle(Vec3 home, double angle) {
		this.home = home;
		this.angle = angle;
		moveTo(home.x + Math.cos(angle) * ROUND, AFLOAT, home.z + Math.sin(angle) * ROUND, (float) (angle * Mth.RAD_TO_DEG), 0);
	}

	// ---- places on it ------------------------------------------------------------------------------------------

	public static Vec3 out(Vec3 at, float yaw, double x, double y, double z) {
		return new Vec3(x, y, z).yRot(-yaw * Mth.DEG_TO_RAD).add(at);
	}

	public static Vec3 in(Vec3 at, float yaw, Vec3 point) {
		return point.subtract(at).yRot(yaw * Mth.DEG_TO_RAD);
	}

	public Vec3 out(double x, double y, double z) {
		return out(position(), getYRot(), x, y, z);
	}

	/** The spot a leech has bitten into. */
	public Vec3 spot(int i) {
		return out(SPOTS[i][0], LeviathanShape.deck(SPOTS[i][0], SPOTS[i][1]) - 0.3, SPOTS[i][1]);
	}

	/** Whether somebody stands on its back or floats right over it. */
	public boolean carries(Entity one) {
		Vec3 at = in(position(), getYRot(), one.position());
		double top = LeviathanShape.deck(at.x, at.z);
		return !Double.isNaN(top) && at.y > top - 2.4 && at.y < top + 2.4;
	}

	// ---- life --------------------------------------------------------------------------------------------------

	@Override
	public void tick() {
		super.tick();
		since++;
		if (level().isClientSide) {
			follow();
			return;
		}
		time++;
		if (home == null) {
			settle(position().add(-ROUND, 0, 0), 0);
		}
		ServerLevel level = (ServerLevel) level();
		List<ServerPlayer> crew = new ArrayList<>();
		List<ServerPlayer> near = new ArrayList<>();
		for (ServerPlayer player : level.players()) {
			boolean close = !player.isSpectator() && player.position().subtract(home).horizontalDistance() < DeepShape.VAULT_RADIUS + 12;
			if (close) {
				near.add(player);
				if (carries(player)) {
					crew.add(player);
					// What it stands on only its own game knows; without this the server would take it for flying.
					((com.lostworld.mixin.ServerGamePacketListenerAccessor) player.connection).lostworld$setAboveGroundTickCount(0);
				}
			}
			if (close && mode() != Mode.ASLEEP && !free()) {
				bar.addPlayer(player);
			} else {
				bar.removePlayer(player);
			}
		}
		swim();
		hold(level);
		if (tickCount % 20 == 0) {
			crew.forEach(player -> Homestead.award(player, "living_island", "done"));
		}
		if (tickCount % 5 == 0) {
			ward(level);
		}
		if (free()) {
			if (!crew.isEmpty() && --gift <= 0) {
				gift = 24000;
				for (ServerPlayer player : crew) {
					give(player, new ItemStack(Deep.AMBERGRIS, 1 + random.nextInt(2)));
					player.displayClientMessage(Component.translatable("gui.lostworld.leviathan.gift"), true);
				}
			}
			if (tickCount % 420 == 0) {
				call(SoundEvents.CONDUIT_AMBIENT, 6, 0.4F);
			}
			return;
		}
		if (mode() == Mode.ASLEEP) {
			return;
		}
		alone = near.isEmpty() ? alone + 1 : 0;
		if (alone > 600) {
			// Left in peace it sinks back into its fever, and what clings to it recovers.
			for (int i = 0; i < health.length; i++) {
				health[i] = health[i] > 0 ? i == QUEEN ? QUEEN_HEALTH : HEALTH : 0;
			}
			alone = 0;
			mode(Mode.ASLEEP);
			return;
		}
		act(level, near, crew);
		float left = 0;
		for (float one : health) {
			left += Math.max(0, one);
		}
		bar.setProgress(Mth.clamp(left / (HEALTH * QUEEN + QUEEN_HEALTH), 0, 1));
	}

	private void swim() {
		double wanted = switch (mode()) {
			case ASLEEP -> 0;
			case CIRCLE -> 0.15;
			case SHAKE, SPOUT, INHALE -> 0.07;
			case DIVE -> 0.24;
			case FREE -> 0.08;
		};
		pace += (wanted - pace) * 0.03;
		angle += pace / ROUND;
		double y = AFLOAT + (mode() == Mode.DIVE && time > 50 && time < 215 ? -26 : 0.3 * Math.sin(tickCount * 0.03));
		double rise = Mth.clamp((y - getY()) * 0.06, -0.34, 0.3);
		setYRot((float) Mth.wrapDegrees(angle * Mth.RAD_TO_DEG));
		setPos(home.x + Math.cos(angle) * ROUND, getY() + rise, home.z + Math.sin(angle) * ROUND);
	}

	/** Keeps the leeches in their places. */
	private void hold(ServerLevel level) {
		for (int i = 0; i < leeches.length; i++) {
			if (health[i] <= 0) {
				continue;
			}
			if (leeches[i] == null || leeches[i].isRemoved()) {
				leeches[i] = new Leech(Deep.LEECH, level);
				leeches[i].bind(this, i);
				level.addFreshEntity(leeches[i]);
			}
			Vec3 at = spot(i);
			leeches[i].setPos(at.x, at.y, at.z);
		}
	}

	/** Its hide turns every arrow. */
	private void ward(ServerLevel level) {
		for (Projectile shot : level.getEntitiesOfClass(Projectile.class, getBoundingBox().inflate(48, 12, 48), one -> one.getDeltaMovement().lengthSqr() > 0.01)) {
			Vec3 at = in(position(), getYRot(), shot.position());
			double top = LeviathanShape.deck(at.x, at.z);
			if (!Double.isNaN(top) && at.y < top - 0.2 && at.y > LeviathanShape.belly(at.x, at.z)) {
				shot.setDeltaMovement(shot.getDeltaMovement().scale(-0.05));
				shot.hurtMarked = true;
			}
		}
	}

	private void call(SoundEvent sound, float volume, float pitch) {
		Vec3 head = out(0, 4, 36);
		level().playSound(null, head.x, head.y, head.z, sound, SoundSource.HOSTILE, volume, pitch);
	}

	private void tell(List<ServerPlayer> players, String what) {
		players.forEach(player -> player.displayClientMessage(Component.translatable("gui.lostworld.leviathan." + what), true));
	}

	// ---- in its fever ------------------------------------------------------------------------------------------

	private void act(ServerLevel level, List<ServerPlayer> near, List<ServerPlayer> crew) {
		Mode mode = mode();
		switch (mode) {
			case SHAKE -> shake(level, crew);
			case SPOUT -> spout(level, crew);
			case DIVE -> {
				if (time == 1) {
					call(Sounds.MOSASAUR_CALL, 6, 0.4F);
					tell(crew, "dive");
				}
				if (time % 4 == 0 && time > 40) {
					Vec3 at = out((random.nextDouble() - 0.5) * 10, LeviathanShape.height(0), (random.nextDouble() - 0.5) * 50);
					level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, at.x, at.y, at.z, 20, 3, 0.5, 3, 0.3);
				}
			}
			case INHALE -> inhale(level, near);
			default -> {
			}
		}
		lash(level, near);
		if (time < mode.length) {
			return;
		}
		if (mode != Mode.CIRCLE) {
			mode(Mode.CIRCLE);
			return;
		}
		boolean swimmers = near.stream().anyMatch(player -> !crew.contains(player) && player.isInWater() && !player.isCreative());
		if (!crew.isEmpty()) {
			int roll = random.nextInt(8);
			mode(roll < 3 ? Mode.SHAKE : roll < 6 ? Mode.SPOUT : Mode.DIVE);
		} else {
			mode(swimmers ? Mode.INHALE : Mode.CIRCLE);
		}
	}

	private static boolean mortal(Player player) {
		return !player.isCreative() && !player.isSpectator();
	}

	/** Three jolts. Whoever ducks holds on. */
	private void shake(ServerLevel level, List<ServerPlayer> crew) {
		if (time == 1) {
			call(Sounds.MOSASAUR_ROAR, 6, 0.45F);
			tell(crew, "shake");
		}
		if (time != 40 && time != 62 && time != 84) {
			return;
		}
		call(SoundEvents.WARDEN_STEP, 4, 0.4F);
		for (ServerPlayer player : crew) {
			if (player.isPassenger() || !carries(player)) {
				continue;
			}
			if (player.isShiftKeyDown()) {
				if (time == 84) {
					Homestead.award(player, "hold_fast", "done");
				}
				continue;
			}
			double side = in(position(), getYRot(), player.position()).x >= 0 ? 1 : -1;
			Vec3 throwing = new Vec3(side * 0.85, 0.8, 0).yRot(-getYRot() * Mth.DEG_TO_RAD);
			player.setDeltaMovement(throwing);
			player.hurtMarked = true;
			if (mortal(player)) {
				player.hurt(damageSources().generic(), 3);
			}
		}
		for (int i = 0; i < 8; i++) {
			Vec3 at = out((i % 2 == 0 ? 11 : -11), AFLOAT - getY() + 4, -20 + i * 7);
			level.sendParticles(ParticleTypes.SPLASH, at.x, DeepShape.LEVEL + 1.2, at.z, 60, 2, 0.6, 2, 0.4);
		}
	}

	/** Its breath comes out where the foam rises. */
	private void spout(ServerLevel level, List<ServerPlayer> crew) {
		if (time == 1) {
			call(SoundEvents.CONDUIT_ACTIVATE, 5, 0.4F);
			for (ServerPlayer player : crew) {
				Vec3 at = in(position(), getYRot(), player.position());
				spouts.add(new Vec3(at.x, LeviathanShape.deck(at.x, at.z), at.z));
			}
			while (spouts.size() < 7) {
				double z = -20 + random.nextDouble() * 52;
				double x = (random.nextDouble() - 0.5) * 1.2 * LeviathanShape.width(z);
				spouts.add(new Vec3(x, LeviathanShape.deck(x, z), z));
			}
		}
		for (Vec3 spot : spouts) {
			if (Double.isNaN(spot.y)) {
				continue;
			}
			Vec3 at = out(spot.x, spot.y, spot.z);
			if (time < 36) {
				if (time % 2 == 0) {
					level.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 0.2, at.z, 2, 0.9, 0.05, 0.9, 0.02);
					level.sendParticles(ParticleTypes.SPLASH, at.x, at.y + 0.2, at.z, 6, 0.9, 0.1, 0.9, 0.1);
				}
			} else if (time < 52) {
				for (int k = 0; k < 5; k++) {
					level.sendParticles(k % 2 == 0 ? ParticleTypes.CLOUD : ParticleTypes.SPLASH, at.x, at.y + k * 2, at.z, 7, 0.5, 0.8, 0.5, 0.12);
				}
				if (time == 37) {
					level.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.HOSTILE, 1.6F, 0.6F);
				}
				for (ServerPlayer player : crew) {
					if (player.position().subtract(at).horizontalDistance() < 1.9 && Math.abs(player.getY() - at.y) < 3 && mortal(player) && player.hurt(damageSources().generic(), 8)) {
						player.setDeltaMovement(player.getDeltaMovement().x, 1.15, player.getDeltaMovement().z);
						player.hurtMarked = true;
					}
				}
			}
		}
	}

	/** Drinks in the sea with everything that swims in it. */
	private void inhale(ServerLevel level, List<ServerPlayer> near) {
		Vec3 mouth = out(0, -1.5, 44);
		if (time == 1) {
			call(Sounds.MOSASAUR_CALL, 6, 0.5F);
		}
		if (time < 25) {
			return;
		}
		if (time % 3 == 0) {
			Vec3 from = out((random.nextDouble() - 0.5) * 16, -2 + (random.nextDouble() - 0.5) * 8, 52 + random.nextDouble() * 14);
			Vec3 way = mouth.subtract(from).scale(0.06);
			for (int i = 0; i < 6; i++) {
				level.sendParticles(ParticleTypes.BUBBLE, from.x + random.nextGaussian() * 2, from.y + random.nextGaussian() * 2, from.z + random.nextGaussian() * 2, 0, way.x, way.y, way.z, 1);
			}
		}
		for (ServerPlayer player : near) {
			if (!mortal(player) || !player.isInWater() || carries(player)) {
				continue;
			}
			Vec3 way = mouth.subtract(player.getEyePosition());
			double far = way.length();
			Entity craft = player.getVehicle();
			if (far < 7 && time % 20 == 0) {
				call(SoundEvents.RAVAGER_ATTACK, 3, 0.4F);
				player.hurt(damageSources().generic(), craft == null ? 12 : 30);
				Vec3 away = way.normalize().scale(-1.5);
				if (craft == null) {
					player.setDeltaMovement(away.x, 0.3, away.z);
					player.hurtMarked = true;
				}
			} else if (far < 48 && craft == null && in(position(), getYRot(), player.position()).z > 30) {
				Vec3 pull = way.normalize().scale(0.035 + 0.05 * (1 - far / 48));
				player.setDeltaMovement(player.getDeltaMovement().scale(0.96).add(pull));
				player.hurtMarked = true;
			}
		}
	}

	/** A leech swells and strikes at whoever stands too close. */
	private void lash(ServerLevel level, List<ServerPlayer> near) {
		for (int i = 0; i < leeches.length; i++) {
			Leech leech = leeches[i];
			if (leech == null || health[i] <= 0 || i == QUEEN && shielded()) {
				continue;
			}
			leech.pause--;
			if (leech.pause == 0) {
				leech.swell(false);
				leech.playSound(SoundEvents.SLIME_ATTACK, 1.4F, 0.5F);
				for (ServerPlayer player : near) {
					if (mortal(player) && player.distanceToSqr(leech) < 3.6 * 3.6 && player.hurt(damageSources().generic(), i == QUEEN ? 7 : 5)) {
						Vec3 away = player.position().subtract(leech.position()).multiply(1, 0, 1).normalize().scale(0.55);
						player.setDeltaMovement(away.x, 0.32, away.z);
						player.hurtMarked = true;
					}
				}
			} else if (leech.pause < -34 && near.stream().anyMatch(player -> mortal(player) && player.distanceToSqr(leech) < 4 * 4)) {
				leech.swell(true);
				leech.pause = 16;
			}
		}
	}

	/** The queen cannot be reached while one of the others lives. */
	public boolean shielded() {
		return (entityData.get(ALIVE) & (1 << QUEEN) - 1) != 0;
	}

	/** Somebody has struck a leech. */
	boolean struck(int i, DamageSource source, float amount) {
		if (free() || health[i] <= 0 || !(level() instanceof ServerLevel level)) {
			return false;
		}
		if (mode() == Mode.ASLEEP) {
			mode(Mode.CIRCLE);
			call(Sounds.MOSASAUR_ROAR, 8, 0.4F);
			for (ServerPlayer player : level.players()) {
				if (player.distanceToSqr(this) < 130 * 130) {
					player.displayClientMessage(Component.translatable("gui.lostworld.leviathan.wakes"), true);
				}
			}
		}
		if (i == QUEEN && shielded()) {
			if (source.getEntity() instanceof ServerPlayer player) {
				player.displayClientMessage(Component.translatable("gui.lostworld.leviathan.queen"), true);
			}
			leeches[i].playSound(SoundEvents.SHIELD_BLOCK, 1, 0.6F);
			return false;
		}
		// Under water their grip loosens.
		health[i] -= getY() < AFLOAT - 6 ? amount * 1.8F : amount;
		if (health[i] > 0) {
			leeches[i].playSound(SoundEvents.SLIME_HURT, 1.2F, 0.6F);
			return true;
		}
		entityData.set(ALIVE, entityData.get(ALIVE) & ~(1 << i));
		Vec3 at = leeches[i].position();
		level.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y + 1, at.z, 50, 0.8, 0.8, 0.8, 0.15);
		leeches[i].playSound(SoundEvents.SLIME_DEATH, 2, 0.5F);
		leeches[i].discard();
		call(Sounds.MOSASAUR_CALL, 6, 0.6F);
		if (i == QUEEN) {
			release(level);
		} else {
			int left = Integer.bitCount(entityData.get(ALIVE)) - 1;
			for (ServerPlayer player : level.players()) {
				if (player.distanceToSqr(this) < 130 * 130) {
					player.displayClientMessage(left == 0 ? Component.translatable("gui.lostworld.leviathan.last") : Component.translatable("gui.lostworld.leviathan.left", left), true);
				}
			}
		}
		return true;
	}

	/** The fever is over. */
	private void release(ServerLevel level) {
		mode(Mode.FREE);
		bar.removeAllPlayers();
		call(SoundEvents.CONDUIT_ACTIVATE, 8, 0.5F);
		call(Sounds.PLESIOSAUR_SONG, 8, 0.4F);
		for (int i = 0; i < 40; i++) {
			double z = -30 + random.nextDouble() * 64;
			Vec3 at = out((random.nextDouble() - 0.5) * 14, LeviathanShape.height(z), z);
			level.sendParticles(ParticleTypes.GLOW, at.x, at.y + 1, at.z, 12, 1.5, 1.5, 1.5, 0.1);
		}
		for (ServerPlayer player : level.players()) {
			if (player.position().subtract(home).horizontalDistance() < DeepShape.VAULT_RADIUS + 12) {
				give(player, new ItemStack(Deep.SONG_SHELL));
				give(player, new ItemStack(Deep.AMBERGRIS, 4));
				give(player, new ItemStack(Deep.ORICHALCUM_INGOT, 8));
				player.giveExperiencePoints(600);
				player.displayClientMessage(Component.translatable("gui.lostworld.leviathan.free"), false);
				Homestead.award(player, "leviathan", "done");
			}
		}
	}

	private static void give(ServerPlayer player, ItemStack stack) {
		player.getInventory().placeItemBackInInventory(stack);
	}

	// ---- on the client -----------------------------------------------------------------------------------------

	private void follow() {
		SEEN.add(this);
		if (steps > 0) {
			lerpPositionAndRotationStep(steps--, next.x, next.y, next.z, nextYaw, 0);
		}
		gapeO = gape;
		gape += ((mode() == Mode.INHALE && since > 15 && since < 120 ? 1 : 0) - gape) * 0.08F;
		float wanted = switch (mode()) {
			case ASLEEP -> 0.15F;
			case DIVE -> 1.2F;
			case SHAKE -> 1.5F;
			case FREE -> 0.6F;
			default -> 0.8F;
		};
		strength += ((trodden ? 0 : wanted) - strength) * (trodden ? 0.15F : 0.03F);
	}

	@Override
	public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps) {
		next = new Vec3(x, y, z);
		nextYaw = yaw;
		this.steps = 3;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 260 * 260;
	}

	@Override
	public AABB getBoundingBoxForCulling() {
		return getBoundingBox().inflate(50, 14, 50);
	}

	// ---- what an entity has to answer --------------------------------------------------------------------------

	@Override
	public boolean hurt(DamageSource source, float amount) {
		return false;
	}

	@Override
	public boolean isPickable() {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean canUsePortal(boolean allowPassengers) {
		return false;
	}

	@Override
	public void stopSeenByPlayer(ServerPlayer player) {
		super.stopSeenByPlayer(player);
		bar.removePlayer(player);
	}

	@Override
	public void remove(RemovalReason reason) {
		for (Leech leech : leeches) {
			if (leech != null) {
				leech.discard();
			}
		}
		bar.removeAllPlayers();
		super.remove(reason);
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
		if (tag.contains("HomeX")) {
			home = new Vec3(tag.getDouble("HomeX"), tag.getDouble("HomeY"), tag.getDouble("HomeZ"));
			angle = tag.getDouble("Angle");
			gift = tag.getInt("Gift");
			int alive = 0;
			for (int i = 0; i < health.length; i++) {
				health[i] = tag.getFloat("Leech" + i);
				alive |= health[i] > 0 ? 1 << i : 0;
			}
			entityData.set(ALIVE, alive);
			mode(tag.getBoolean("Free") || alive == 0 ? Mode.FREE : Mode.ASLEEP);
		}
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
		if (home == null) {
			return;
		}
		tag.putDouble("HomeX", home.x);
		tag.putDouble("HomeY", home.y);
		tag.putDouble("HomeZ", home.z);
		tag.putDouble("Angle", angle);
		tag.putInt("Gift", gift);
		for (int i = 0; i < health.length; i++) {
			tag.putFloat("Leech" + i, health[i]);
		}
		tag.putBoolean("Free", free());
	}

	/** What a leech has left; for tests. */
	public float left(int i) {
		return health[i];
	}
}
