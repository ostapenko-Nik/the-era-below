package com.lostworld.entity;

import java.util.EnumSet;
import java.util.function.BooleanSupplier;

import com.lostworld.LostWorld;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.control.LookControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Flies like a glider with an engine: always forward along its heading, trading height for speed and back. It banks into turns,
 * rides thermals in circles, crosses the cavern in long straights and now and then drops into a dive. When it gets tired it glides
 * down to open ground, walks about on folded wings, looks for food and leaps into the air again. The grappling hook hauls it down,
 * three meals make it tame, and from then on its owner can fly it.
 */
public class Pteranodon extends Dinosaur implements Winged {
	/** Blocks per tick. Its wings span some 17 blocks, so anything slower looks as if it hung in the air. */
	private static final double CRUISE = 1.05;
	private static final double SLOWEST = 0.75;
	private static final double FASTEST = 1.9;
	private static final int PATIENCE = 700;
	private static final EntityDataAccessor<Integer> HOOKER = SynchedEntityData.defineId(Pteranodon.class, EntityDataSerializers.INT);
	/** Whether the player at this machine holds the jump key; set by the client. */
	public static BooleanSupplier climbing = () -> false;
	private double speed = CRUISE;
	private double glide;
	private int meals;
	private int hookTicks;
	/** Where a tame one lives: the place its owner last left it. */
	private Vec3 home;
	private boolean startled;
	private float turning;

	private final Wings wings = new Wings();

	public Pteranodon(EntityType<? extends Pteranodon> type, Level level) {
		super(type, level);
		setNoGravity(true);
		// The goal below steers head and body itself; the usual control would level the body out every tick.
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
				yBodyRot = getYRot();
			}
		};
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 30).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.STEP_HEIGHT, 1.1).add(Attributes.ATTACK_DAMAGE, 7);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FlyGoal());
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(HOOKER, -1);
	}

	/** Meals until it is tame. */
	protected int mealsNeeded() {
		return 3;
	}

	// ---- on the hook -------------------------------------------------------------------------------------------

	public boolean hooked() {
		return entityData.get(HOOKER) >= 0;
	}

	public Player hooker() {
		return hooked() && level().getEntity(entityData.get(HOOKER)) instanceof Player player ? player : null;
	}

	public static Pteranodon heldBy(Player player) {
		return player.level().getEntitiesOfClass(Pteranodon.class, player.getBoundingBox().inflate(72), one -> one.isAlive() && one.entityData.get(HOOKER) == player.getId()).stream().findFirst().orElse(null);
	}

	public boolean canBeHooked(Player player) {
		return isAlive() && !hooked() && !isVehicle() && !frozen() && (ownerId() == null || ownerId().equals(player.getUUID()));
	}

	public void hook(Player player) {
		if (!level().isClientSide) {
			entityData.set(HOOKER, player.getId());
			hookTicks = PATIENCE;
			meals = 0;
			playSound(SoundEvents.PHANTOM_HURT, 2, 0.7F);
			if (ownerId() == null) {
				player.displayClientMessage(Component.translatable("entity.lostworld.pteranodon.hooked"), true);
			}
		}
	}

	public void letGo() {
		if (!level().isClientSide) {
			entityData.set(HOOKER, -1);
			glide = 0;
			home = position();
		}
	}

	/** Hauled towards the player, fighting the rope all the way, and held a few blocks in front of them. */
	private void struggle() {
		Player player = hooker();
		if (player == null || !player.isAlive() || player.distanceToSqr(this) > 70 * 70 || --hookTicks <= 0) {
			letGo();
			playSound(SoundEvents.CHAIN_BREAK, 1, 1);
			return;
		}
		Vec3 out = position().subtract(player.position()).multiply(1, 0, 1);
		out = out.lengthSqr() < 0.01 ? Vec3.directionFromRotation(0, player.getYRot()) : out.normalize();
		Vec3 way = player.position().add(out.scale(6)).subtract(position());
		double left = distanceTo(player) < 6 ? Math.abs(way.y) : way.length();
		if (left > 2.5) {
			Vec3 tug = way.normalize().scale(Math.min(1.5, 0.3 + left * 0.05));
			double fight = Math.sin(tickCount * 0.5) * Math.min(0.35, left * 0.03);
			setDeltaMovement(getDeltaMovement().lerp(tug.add(-tug.z * fight, horizontalCollision ? 0.5 : 0, tug.x * fight), 0.3));
		} else {
			// Leaves room to walk up to it with food.
			double give = onGround() && distanceTo(player) < 8 ? 0 : 0.1;
			setDeltaMovement(way.x * give, -0.16, way.z * give);
			if (ownerId() != null) {
				// Its own animal has been called back.
				letGo();
			}
		}
		face(player.position(), 9);
		setXRot(Mth.approach(getXRot(), 0, 3));
	}

	private void face(Vec3 spot, float most) {
		Vec3 way = spot.subtract(position());
		if (way.horizontalDistanceSqr() > 1) {
			setYRot(Mth.approachDegrees(getYRot(), (float) Math.toDegrees(Math.atan2(way.z, way.x)) - 90, most));
			yBodyRot = yHeadRot = getYRot();
		}
	}

	// ---- tame --------------------------------------------------------------------------------------------------

	@Override
	public boolean eats(ItemStack stack) {
		return stack.is(ItemTags.FISHES) || stack.is(LostWorld.DINO_MEAT) || stack.is(LostWorld.COOKED_DINO_MEAT);
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (ownerId() == null) {
			if (!eats(stack)) {
				return InteractionResult.PASS;
			}
			if (hooker() != player) {
				if (!level().isClientSide) {
					player.displayClientMessage(Component.translatable("entity.lostworld.pteranodon.wild"), true);
				}
				return InteractionResult.sidedSuccess(level().isClientSide);
			}
			if (level() instanceof ServerLevel server) {
				stack.consume(1, player);
				hookTicks = PATIENCE;
				meals++;
				playSound(SoundEvents.GENERIC_EAT, 1.2F, 0.7F);
				server.sendParticles(meals >= mealsNeeded() ? ParticleTypes.HEART : ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 2.6, getZ(), 10, 0.8, 0.5, 0.8, 0);
				if (meals >= mealsNeeded()) {
					bond().adopt(player, 30);
					setPersistenceRequired();
					letGo();
					player.displayClientMessage(Component.translatable("entity.lostworld.pteranodon.tame"), true);
				} else {
					player.displayClientMessage(Component.translatable("entity.lostworld.pteranodon.meals", meals, mealsNeeded()), true);
				}
			}
			return InteractionResult.sidedSuccess(level().isClientSide);
		}
		InteractionResult result = super.mobInteract(player, hand);
		if (result.consumesAction() || !player.getUUID().equals(ownerId()) || isVehicle() || hand != InteractionHand.MAIN_HAND) {
			return result;
		}
		if (!level().isClientSide) {
			letGo();
			getNavigation().stop();
			player.setYRot(getYRot());
			player.startRiding(this);
		}
		return InteractionResult.sidedSuccess(level().isClientSide);
	}

	/** Lives around the place where it was told to wait or let go. */
	@Override
	void settled() {
		home = position();
	}

	@Override
	public boolean canJump() {
		return false;
	}

	@Override
	public LivingEntity getControllingPassenger() {
		return ownerId() != null && getFirstPassenger() instanceof Player player ? player : null;
	}

	/** On the back just behind the shoulders, in step with the body as it tips up and down. */
	@Override
	protected Vec3 getPassengerAttachmentPoint(Entity rider, EntityDimensions size, float scale) {
		double tip = Math.toRadians(getXRot()) * 0.85;
		return new Vec3(0, (onGround() ? 2.7 : 1.85) + 0.72 * Math.cos(tip), -0.25 - 0.72 * Math.sin(tip)).yRot(-getYRot() * Mth.DEG_TO_RAD);
	}

	@Override
	protected void removePassenger(Entity rider) {
		super.removePassenger(rider);
		// From here on it looks after itself, around the place where it was left.
		home = position();
	}

	/** Flown by the rider's own machine: it goes where they look. Jump climbs, forward speeds up, back brakes. */
	@Override
	protected void tickRidden(Player player, Vec3 input) {
		super.tickRidden(player, input);
		if (!isControlledByLocalInstance()) {
			return;
		}
		boolean up = climbing.getAsBoolean();
		float error = Mth.wrapDegrees(player.getYRot() - getYRot());
		if (onGround() && !up) {
			turning = 0;
			glide = 0;
			setYRot(getYRot() + Mth.clamp(error, -5, 5) * (player.zza != 0 ? 1 : 0));
			setXRot(Mth.approach(getXRot(), 0, 4));
			Vec3 walk = player.zza > 0 ? heading(getYRot(), 0).scale(0.14) : Vec3.ZERO;
			setDeltaMovement(walk.x, -0.12, walk.z);
			return;
		}
		turning += (Mth.clamp(error * 0.13F, -5.5F, 5.5F) - turning) * 0.25F;
		setYRot(getYRot() + turning);
		double wanted = player.zza > 0 ? 1.3 : player.zza < 0 ? 0.12 : 0.75;
		float pitch = Mth.clamp(player.getXRot(), -48, 62) * (float) Math.min(1, glide / 0.6);
		setXRot(Mth.approach(getXRot(), up ? Math.min(pitch, -14) : pitch, 3));
		// Height becomes speed and speed becomes height, as with the wild ones.
		glide = Mth.clamp(glide + (wanted - glide) * 0.045 + Math.sin(Math.toRadians(getXRot())) * 0.028, 0.08, 2.1);
		Vec3 course = heading(getYRot(), getXRot()).scale(glide);
		double lift = (com.lostworld.item.GliderItem.spring(level(), position()) ? 0.38 : 0) + (up ? 0.34 : 0) - 0.13 * Math.max(0, 1 - glide / 0.6);
		setDeltaMovement(getDeltaMovement().lerp(course.add(0, lift, 0), 0.3));
		if (horizontalCollision) {
			glide *= 0.8;
		}
		yBodyRot = yHeadRot = getYRot();
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (getControllingPassenger() != null || frozen()) {
			return;
		}
		if (hooked()) {
			struggle();
		}
	}

	@Override
	public float getPickRadius() {
		return 0.8F;
	}

	@Override
	public void travel(Vec3 input) {
		if (isControlledByLocalInstance() && !frozen()) {
			move(MoverType.SELF, getDeltaMovement());
		}
		calculateEntityAnimation(!onGround());
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide) {
			wings.tick(this, hooked() || isVehicle() && climbing.getAsBoolean() && getControllingPassenger() != null && isControlledByLocalInstance());
		}
	}

	@Override
	public Wings wings() {
		return wings;
	}

	/** A shove from a ring of wind or from below. */
	public void gust(double push) {
		glide = Math.min(2.4, glide + push);
	}

	/** Ridden, it strikes at whatever is in front of its beak, and the harder the faster it flies. */
	@Override
	protected void land(Action action) {
		if (action != Action.BITE || getControllingPassenger() == null) {
			super.land(action);
			return;
		}
		Vec3 ahead = heading(getYRot(), getXRot());
		double pace = position().subtract(xOld, yOld, zOld).length();
		float damage = (float) (getAttributeValue(Attributes.ATTACK_DAMAGE) * bond().rider() * (0.8 + 0.6 * Math.min(1.8, pace)));
		boolean any = false;
		for (LivingEntity victim : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().move(ahead.scale(getBbWidth() * 0.7 + 1)).inflate(1.6), this::isPrey)) {
			if (!hasPassenger(victim) && victim.hurt(damageSources().mobAttack(this), damage)) {
				victim.knockback(1, -ahead.x, -ahead.z);
				any = true;
			}
		}
		playSound(any ? SoundEvents.PLAYER_ATTACK_STRONG : SoundEvents.PHANTOM_BITE, 1.2F, 0.7F);
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		boolean hurt = super.hurt(source, amount);
		startled |= hurt && !level().isClientSide;
		return hurt;
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		if (home != null) {
			tag.putDouble("HomeX", home.x);
			tag.putDouble("HomeY", home.y);
			tag.putDouble("HomeZ", home.z);
		}
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		if (tag.contains("HomeX")) {
			home = new Vec3(tag.getDouble("HomeX"), tag.getDouble("HomeY"), tag.getDouble("HomeZ"));
		}
	}

	@Override
	public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
	}

	@Override
	protected boolean walks() {
		return false;
	}

	@Override
	public int getMaxHeadYRot() {
		return 25;
	}

	private enum Mode { CROSS, SOAR, DIVE, CLIMB, LAND, GROUND }

	private class FlyGoal extends Goal {
		private Mode mode = Mode.CROSS;
		private Vec3 target;
		private int ticks;
		private int side = 1;
		private double wantedYaw;
		private double wantedPitch;
		private int trapped;
		private boolean homesick;
		/** Ticks until it has had enough of flying. */
		private int fresh;
		private Vec3 landing;
		private int bumps;
		private int launching;
		private int refused;
		private double launchYaw;
		private int falling;
		private Vec3 stroll;
		private int pause;
		private float gaze;

		FlyGoal() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			return !hooked() && getControllingPassenger() == null && !frozen();
		}

		@Override
		public void start() {
			if (home == null) {
				home = position();
			}
			launching = 0;
			startled = false;
			speed = Math.max(0.3, getDeltaMovement().horizontalDistance());
			if (onGround() || below(position(), 3) != null) {
				settle();
			} else {
				// Left in mid-air by its rider, a tame one comes down soon.
				fresh = tame() ? 0 : 500 + random.nextInt(1800);
				decide();
			}
		}

		private boolean tame() {
			return ownerId() != null;
		}

		private boolean waits() {
			return tame() && bond().stays();
		}

		/** The solid ground under a spot, or null if there is none within reach, or lava, water or a tree top. */
		private Vec3 below(Vec3 from, double reach) {
			BlockHitResult hit = level().clip(new ClipContext(from, from.add(0, -reach, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, Pteranodon.this));
			if (hit.getType() == HitResult.Type.MISS || hit.isInside() || hit.getDirection() != Direction.UP) {
				return null;
			}
			BlockState state = level().getBlockState(hit.getBlockPos());
			return !level().getFluidState(hit.getBlockPos()).isEmpty() || state.is(LostWorld.FOLIAGE) || state.is(Blocks.MAGMA_BLOCK) || state.is(Blocks.CAMPFIRE) ? null : hit.getLocation();
		}

		/** An open, fairly level spot to come down on: ahead of a wild one, around its home for a tame one. */
		private Vec3 landingSpot() {
			for (int i = 0; i < 20; i++) {
				Vec3 from = tame() ? new Vec3(home.x, Math.max(getY(), home.y + 10), home.z).add(heading(random.nextDouble() * 360, 0).scale(i * 1.4 + random.nextDouble() * 8))
					: position().add(heading(getYRot() + (random.nextDouble() - 0.5) * 220, 0).scale(22 + random.nextDouble() * 50));
				if (!level().isLoaded(BlockPos.containing(from))) {
					continue;
				}
				Vec3 spot = below(from, 90);
				if (spot == null || !tame() && level().getNearestPlayer(spot.x, spot.y, spot.z, 14, false) != null) {
					continue;
				}
				double half = getBbWidth() / 2 + 0.8;
				if (!level().noCollision(Pteranodon.this, new AABB(spot.x - half, spot.y + 1.1, spot.z - half, spot.x + half, spot.y + 8, spot.z + half))) {
					continue;
				}
				boolean level = true;
				for (int k = 0; k < 4 && level; k++) {
					level = below(spot.add(k < 2 ? 2 : -2, 1.6, k % 2 == 0 ? 2 : -2), 3.3) != null;
				}
				if (level) {
					return spot;
				}
			}
			return null;
		}

		private void settle() {
			mode = Mode.GROUND;
			ticks = tame() ? 900 + random.nextInt(1800) : 500 + random.nextInt(1100);
			landing = null;
			stroll = null;
			pause = 30 + random.nextInt(40);
			speed = 0;
			turning = 0;
			refused = 0;
			falling = 0;
		}

		/** Leaps up towards the most open side. */
		private void launch() {
			launchYaw = getYRot();
			boolean free = false;
			for (int i = 0; i < 14 && !free; i++) {
				double yaw = getYRot() + (i % 2 == 0 ? 1 : -1) * (i + 1) / 2 * 26;
				if (clear(yaw, -26, 26) && clear(yaw, -8, 9) && clear(yaw, -80, 7)) {
					launchYaw = yaw;
					free = true;
				}
			}
			if (!free && ++refused < 5) {
				ticks = 50;
				startled = false;
				return;
			}
			act(Action.NONE);
			startled = false;
			mode = Mode.CLIMB;
			ticks = 80;
			target = null;
			launching = 34;
			fresh = tame() ? 700 + random.nextInt(1300) : 1300 + random.nextInt(2600);
			speed = 0.25;
			setDeltaMovement(heading(getYRot(), 0).scale(0.25).add(0, 0.55, 0));
			playSound(SoundEvents.PHANTOM_FLAP, 1.6F, 0.7F);
		}

		private void leap() {
			launching--;
			setYRot(Mth.approachDegrees(getYRot(), (float) launchYaw, 6));
			yBodyRot = yHeadRot = getYRot();
			setXRot(Mth.approach(getXRot(), -30, 3));
			speed += (0.85 - speed) * 0.06;
			if (launching % 9 == 0) {
				playSound(SoundEvents.PHANTOM_FLAP, 1.2F, 0.8F);
			}
			setDeltaMovement(heading(getYRot(), -24).scale(speed).add(0, 0.42 * launching / 34, 0));
			turning = 0;
		}

		/** Glides down a slope to the chosen spot, brakes with raised body and hurried wings, and puts its feet down. */
		private void land() {
			if (onGround()) {
				settle();
				playSound(SoundEvents.PHANTOM_FLAP, 1, 0.6F);
				return;
			}
			Vec3 way = landing.subtract(position());
			double flat = way.horizontalDistance();
			double above = -way.y;
			if (horizontalCollision) {
				bumps++;
			}
			if (bumps > 12 || --ticks <= 0 || startled) {
				startled = false;
				fresh = 160;
				mode = Mode.CLIMB;
				ticks = 60;
				speed = Math.max(speed, 0.4);
				return;
			}
			double pace = Mth.clamp(0.16 + flat * 0.034, 0.16, CRUISE);
			speed += (pace - speed) * 0.12;
			double sink = flat < 3 ? -Mth.clamp(above * 0.08, 0.1, 0.4) : Mth.clamp((1.6 + flat * 0.42 - above) * 0.06, -0.6, 0.3);
			wantedYaw = flat < 1.5 ? getYRot() : Math.toDegrees(Math.atan2(way.z, way.x)) - 90;
			if (flat > 18) {
				double before = wantedYaw;
				wantedPitch = -Math.toDegrees(Math.asin(Mth.clamp(sink / Math.max(0.3, speed), -0.8, 0.8)));
				double pitch = wantedPitch;
				avoid();
				if (wantedYaw != before || wantedPitch != pitch) {
					sink = -Math.sin(Math.toRadians(wantedPitch)) * speed;
				}
			}
			float error = (float) Mth.wrapDegrees(wantedYaw - getYRot());
			float most = (float) Mth.clamp(4.2 / Math.max(0.3, speed), 4, 10);
			turning += (Mth.clamp(error * 0.14F, -most, most) - turning) * 0.22F;
			setYRot(getYRot() + turning);
			yBodyRot = getYRot();
			yHeadRot = getYRot() + Mth.clamp(error * 0.4F, -25, 25);
			float flare = (float) Mth.clamp(1 - flat / 16, 0, 1);
			setXRot(Mth.approach(getXRot(), Mth.lerp(flare, (float) Mth.clamp(-sink * 45, -20, 28), -30), 2));
			Vec3 course = flat < 4 ? way.multiply(1, 0, 1).scale(Math.min(0.12, 0.2 / Math.max(0.1, flat)))
				: heading(getYRot(), 0).scale(speed * Math.max(0.3, Math.cos(Math.toRadians(error))));
			setDeltaMovement(getDeltaMovement().lerp(new Vec3(course.x, sink, course.z), 0.25));
		}

		/** Nothing in the way ahead, no ledge, no water and no lava. */
		private boolean footing(double yaw) {
			Vec3 knee = position().add(0, 2.2, 0);
			Vec3 ahead = knee.add(heading(yaw, 0).scale(2.8));
			return level().clip(new ClipContext(knee, ahead, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, Pteranodon.this)).getType() == HitResult.Type.MISS && below(ahead, 4.2) != null;
		}

		private boolean danger() {
			if (tame()) {
				return false;
			}
			Player near = level().getNearestPlayer(Pteranodon.this, 8);
			if (near != null && !near.isCrouching() && !near.isSpectator()) {
				return true;
			}
			return !level().getEntitiesOfClass(Dinosaur.class, getBoundingBox().inflate(12, 5, 12), one -> one instanceof Boss || one instanceof Hunter && one.getBbWidth() > 1.5F && one.isAlive() && !one.frozen()).isEmpty();
		}

		private void ground() {
			Vec3 v = getDeltaMovement();
			falling = onGround() ? 0 : falling + 1;
			setDeltaMovement(v.x * 0.6, onGround() ? -0.1 : Math.max(-0.5, v.y - 0.06), v.z * 0.6);
			setXRot(Mth.approach(getXRot(), 0, 3));
			turning = 0;
			if (isInWater() || isInLava() || falling > 24) {
				refused = 9;
				launch();
				return;
			}
			if (onGround() && (startled && !waits() || --ticks <= 0 && !waits() || tickCount % 10 == 0 && danger())) {
				launch();
				return;
			}
			if (waits()) {
				stroll = null;
			}
			if (stroll != null) {
				walk();
			} else if (--pause <= 0 && !waits()) {
				if (random.nextInt(3) == 0) {
					// Pokes about in the ground with its beak.
					act(Action.GRAZE);
					pause = Action.GRAZE.length + 20;
				} else {
					choose();
				}
			}
			if (stroll == null && action() == Action.NONE && tickCount % 45 == 0) {
				Player near = level().getNearestPlayer(Pteranodon.this, 14);
				gaze = near != null && random.nextBoolean() ? Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(near.getZ() - getZ(), near.getX() - getX())) - 90 - getYRot()) : (random.nextFloat() - 0.5F) * 90;
			}
			yBodyRot = getYRot();
			yHeadRot = Mth.approachDegrees(yHeadRot, getYRot() + (stroll != null || action() != Action.NONE ? 0 : Mth.clamp(gaze, -45, 45)), 3);
		}

		private void choose() {
			for (int i = 0; i < 10; i++) {
				boolean astray = tame() && home.distanceToSqr(position()) > 26 * 26;
				double yaw = astray ? Math.toDegrees(Math.atan2(home.z - getZ(), home.x - getX())) - 90 + (random.nextDouble() - 0.5) * 40 : getYRot() + (random.nextDouble() - 0.5) * (i < 5 ? 150 : 360);
				if (footing(yaw)) {
					stroll = position().add(heading(yaw, 0).scale(6 + random.nextDouble() * 10));
					pause = 200;
					return;
				}
			}
			pause = 40;
		}

		private void walk() {
			Vec3 way = stroll.subtract(position());
			float error = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(way.z, way.x)) - 90 - getYRot());
			if (way.horizontalDistanceSqr() < 1.5 || --pause <= 0 || horizontalCollision && random.nextInt(6) == 0 || Math.abs(error) < 30 && tickCount % 4 == 0 && !footing(getYRot())) {
				stroll = null;
				// Stopped by something in the way: turns elsewhere soon.
				pause = way.horizontalDistanceSqr() < 1.5 ? 40 + random.nextInt(120) : 12;
				return;
			}
			setYRot(getYRot() + Mth.clamp(error * 0.2F, -4, 4));
			// Turns on the spot first, with small steps.
			Vec3 step = heading(getYRot(), 0).scale(Math.abs(error) < 50 ? 0.12 : 0.03);
			setDeltaMovement(step.x, getDeltaMovement().y, step.z);
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		private boolean clear(double yaw, double pitch, double reach) {
			Vec3 way = heading(yaw, pitch).scale(reach);
			Vec3 from = position().add(0, getBbHeight() / 2, 0);
			return level().clip(new ClipContext(from, from.add(way), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, Pteranodon.this)).getType() == HitResult.Type.MISS;
		}

		private boolean open(Vec3 spot) {
			BlockPos pos = BlockPos.containing(spot);
			return level().isLoaded(pos) && (tame() || level().getBiome(pos).is(LostWorld.CAVERN)) && level().getBlockState(pos).getCollisionShape(level(), pos).isEmpty()
				&& level().getBlockState(pos.below(9)).getCollisionShape(level(), pos.below(9)).isEmpty();
		}

		private double roam() {
			if (tame()) {
				return 48;
			}
			int simulated = level().getServer() == null ? 10 : level().getServer().getPlayerList().getSimulationDistance();
			return Math.clamp(simulated * 16 - 44, 36, 120);
		}

		/** What it keeps close to: a tame one to its home, a wild one to the nearest player, since the world is only alive around them. */
		private Vec3 centre() {
			if (tame()) {
				return home;
			}
			Player near = level().getNearestPlayer(Pteranodon.this, 400);
			return near == null ? null : near.position();
		}

		private void decide() {
			if (fresh <= 0 || waits()) {
				landing = landingSpot();
				if (landing != null) {
					mode = Mode.LAND;
					ticks = 600;
					bumps = 0;
					return;
				}
				fresh = 120;
			}
			int roll = random.nextInt(10);
			side = random.nextBoolean() ? 1 : -1;
			boolean high = clear(getYRot(), 85, 34);
			mode = mode == Mode.DIVE ? Mode.CLIMB : roll < 5 ? Mode.CROSS : roll < 8 ? Mode.SOAR : high ? Mode.DIVE : Mode.CROSS;
			ticks = switch (mode) {
				case CROSS -> 160;
				case SOAR -> 140 + random.nextInt(160);
				case DIVE -> 45;
				default -> 60;
			};
			target = null;
			Vec3 near = centre();
			// Beyond the simulated area it would freeze in mid-air, so it turns back in time.
			homesick = near != null && Math.hypot(near.x - getX(), near.z - getZ()) > roam();
			if (homesick) {
				mode = Mode.CROSS;
				ticks = 100;
			}
			for (int i = 0; i < 16 && target == null; i++) {
				// Ahead rather than behind: big wings do not turn on the spot.
				double yaw = getYRot() + (random.nextDouble() - 0.5) * (i < 10 ? 150 : 360);
				double far = (tame() ? 24 : 45) + random.nextDouble() * (tame() ? 24 : 60);
				double up = (random.nextDouble() - 0.45) * 34;
				Vec3 spot = homesick ? new Vec3(near.x + (random.nextDouble() - 0.5) * 70, tame() ? near.y + 14 + random.nextDouble() * 20 : getY() + up, near.z + (random.nextDouble() - 0.5) * 70)
					: position().add(heading(yaw, 0).scale(far)).add(0, up, 0);
				if (open(spot)) {
					target = spot;
				}
			}
			if (target == null) {
				mode = Mode.SOAR;
			}
		}

		/** Looks along the wanted course; if rock is in the way, takes the closest free one. */
		private void avoid() {
			double reach = 12 + speed * 16;
			if (clear(wantedYaw, wantedPitch, reach) && clear(getYRot(), getXRot(), reach * 0.6)) {
				return;
			}
			for (int step = 1; step <= 7; step++) {
				for (int sign : new int[] {side, -side}) {
					for (double pitch : new double[] {wantedPitch, -28, 24}) {
						double yaw = getYRot() + sign * step * 24;
						if (clear(yaw, pitch, reach * 0.8)) {
							side = sign;
							wantedYaw = yaw;
							wantedPitch = pitch;
							return;
						}
					}
				}
			}
			wantedYaw = getYRot() + side * 160;
			wantedPitch = -30;
		}

		@Override
		public void tick() {
			if (mode == Mode.GROUND) {
				ground();
				return;
			}
			if (launching > 0) {
				leap();
				return;
			}
			if (mode == Mode.LAND) {
				land();
				return;
			}
			startled = false;
			if (--fresh <= 0 || waits() && tickCount % 40 == 0) {
				decide();
				if (mode == Mode.LAND) {
					return;
				}
			}
			if (!homesick && tickCount % 20 == 0) {
				Vec3 near = centre();
				if (near != null && Math.hypot(near.x - getX(), near.z - getZ()) > roam()) {
					decide();
				}
			}
			if (--ticks <= 0 || target != null && target.distanceToSqr(position()) < 14 * 14) {
				decide();
			}
			// Course for the current mood. Positive pitch points down, as everywhere in the game.
			switch (mode) {
				case SOAR -> {
					wantedYaw = getYRot() + side * 19;
					wantedPitch = -7;
				}
				case DIVE -> {
					wantedYaw = getYRot() + side * 6;
					wantedPitch = 42;
				}
				case CLIMB -> {
					wantedYaw = getYRot() + side * 10;
					wantedPitch = -24;
				}
				default -> {
					Vec3 way = target == null ? heading(getYRot(), 0) : target.subtract(position());
					wantedYaw = Math.toDegrees(Math.atan2(way.z, way.x)) - 90;
					wantedPitch = Mth.clamp(-Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())), -26, 30);
				}
			}
			if (mode == Mode.DIVE && !clear(getYRot(), 60, 22)) {
				mode = Mode.CLIMB;
				ticks = 60;
			}
			if (!tame() && !level().getBiome(BlockPos.containing(position().add(heading(getYRot(), 0).scale(24)))).is(LostWorld.CAVERN)) {
				wantedYaw = getYRot() + side * 90;
			}
			avoid();

			// Turns build up and die down, which gives the smooth S-curves of a real wing.
			float error = (float) Mth.wrapDegrees(wantedYaw - getYRot());
			float most = (float) (4.4 / Math.max(0.8, speed));
			turning += (Mth.clamp(error * 0.12F, -most, most) - turning) * 0.16F;
			setYRot(getYRot() + turning);
			setXRot((float) (getXRot() + Mth.clamp(wantedPitch - getXRot(), -2.4, 2.4)));
			yBodyRot = getYRot();
			yHeadRot = getYRot() + Mth.clamp(error * 0.4F, -25, 25);

			// Height becomes speed and speed becomes height; drag and wing beats pull it back to cruising speed.
			speed += Math.sin(Math.toRadians(getXRot())) * 0.035 + (CRUISE - speed) * 0.025;
			speed = Mth.clamp(speed, SLOWEST, FASTEST);
			if (onGround()) {
				settle();
				return;
			}
			if (horizontalCollision || verticalCollision) {
				trapped++;
				speed = SLOWEST;
				setDeltaMovement(heading(getYRot() + side * 120, -30).scale(0.6));
				setYRot(getYRot() + side * 12);
				if (trapped == 10) {
					squeeze();
				}
				if (trapped > 40) {
					relocate(2);
					trapped = 0;
				}
				return;
			}
			trapped = Math.max(0, trapped - 1);
			setDeltaMovement(heading(getYRot(), getXRot()).scale(isInWater() ? 0.4 : speed));
			hasImpulse = true;
		}
	}

	static Vec3 heading(double yaw, double pitch) {
		double a = Math.toRadians(yaw);
		double b = Math.toRadians(pitch);
		return new Vec3(-Math.sin(a) * Math.cos(b), -Math.sin(b), Math.cos(a) * Math.cos(b));
	}
}
