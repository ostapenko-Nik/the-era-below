package com.lostworld.entity;

import java.util.function.IntSupplier;

import com.lostworld.Expedition;
import com.lostworld.Homestead;
import com.lostworld.LostWorld;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** A ball of iron and glass for two. It breathes for them, carries the weight of the water and lights the way; what strikes them strikes its hull. */
public class Bathyscaphe extends Entity {
	public static final int HULL = 240;
	/** Bits of the helm: up, down, forward, back. Set by the client. */
	public static IntSupplier helm = () -> 0;
	private static final EntityDataAccessor<Integer> DAMAGE = SynchedEntityData.defineId(Bathyscaphe.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> LAMP = SynchedEntityData.defineId(Bathyscaphe.class, EntityDataSerializers.BOOLEAN);
	private final BlockPos[] lights = new BlockPos[2];
	private int steps;
	private Vec3 next = Vec3.ZERO;
	private float nextYaw;
	private float nextPitch;
	/** Turns with the speed; for the client. */
	public float screw;
	public float screwO;
	/** Blocks a tick, smoothed; for the client. */
	public float pace;

	public Bathyscaphe(EntityType<? extends Bathyscaphe> type, Level level) {
		super(type, level);
		blocksBuilding = true;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(DAMAGE, 0);
		builder.define(LAMP, true);
	}

	public int damage() {
		return entityData.get(DAMAGE);
	}

	public void damage(int damage) {
		entityData.set(DAMAGE, Math.clamp(damage, 0, hull()));
	}

	public boolean lamp() {
		return entityData.get(LAMP) && isVehicle();
	}

	/** Something has hit the hull or somebody behind it. */
	public void struck(float amount) {
		if (level().isClientSide || isRemoved() || amount <= 0) {
			return;
		}
		damage(damage() + Mth.ceil(amount));
		playSound(SoundEvents.IRON_GOLEM_HURT, 1, 0.6F);
		((ServerLevel) level()).sendParticles(ParticleTypes.BUBBLE, getX(), getY() + 1.2, getZ(), 24, 0.9, 0.9, 0.9, 0.1);
		if (damage() >= hull()) {
			playSound(SoundEvents.IRON_GOLEM_DEATH, 1.4F, 0.6F);
			pack(hull() - 1);
		}
	}

	/** How much it can take. */
	public int hull() {
		return HULL;
	}

	protected ItemStack packed() {
		return new ItemStack(Expedition.BATHYSCAPHE_ITEM);
	}

	protected void pack(int damage) {
		ejectPassengers();
		ItemStack stack = packed();
		stack.setDamageValue(damage);
		if (hasCustomName()) {
			stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, getCustomName());
		}
		spawnAtLocation(stack);
		discard();
	}

	/** Whether anybody sits in it. */
	protected boolean manned() {
		return isVehicle();
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (level().isClientSide || isRemoved() || isInvulnerableTo(source)) {
			return false;
		}
		if (source.getEntity() instanceof Player player && !manned()) {
			playSound(SoundEvents.IRON_GOLEM_REPAIR, 1, 0.8F);
			if (player.isCreative()) {
				discard();
			} else {
				pack(damage());
			}
			return true;
		}
		struck(amount);
		return true;
	}

	@Override
	public InteractionResult interact(Player player, InteractionHand hand) {
		ItemStack held = player.getItemInHand(hand);
		if (held.is(Items.IRON_INGOT) && damage() > 0) {
			if (!level().isClientSide) {
				damage(damage() - 40);
				held.consume(1, player);
				playSound(SoundEvents.IRON_GOLEM_REPAIR, 1, 1);
			}
			return InteractionResult.sidedSuccess(level().isClientSide);
		}
		if (player.isSecondaryUseActive()) {
			if (!level().isClientSide) {
				entityData.set(LAMP, !entityData.get(LAMP));
				playSound(SoundEvents.LEVER_CLICK, 0.6F, 1.2F);
			}
			return InteractionResult.sidedSuccess(level().isClientSide);
		}
		if (!canAddPassenger(player)) {
			return InteractionResult.PASS;
		}
		if (!level().isClientSide) {
			return player.startRiding(this) ? InteractionResult.CONSUME : InteractionResult.PASS;
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected boolean canAddPassenger(Entity passenger) {
		return getPassengers().size() < 2 && passenger instanceof Player;
	}

	@Override
	public LivingEntity getControllingPassenger() {
		return getFirstPassenger() instanceof Player player ? player : null;
	}

	@Override
	protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
		// Side by side, the pilot on the left. The eyes keep their place in the cabin when the ball tips over.
		boolean pilot = getPassengers().indexOf(passenger) <= 0;
		float tip = getXRot() * Mth.DEG_TO_RAD;
		double up = 0.2 * Mth.cos(tip) + 0.2 * Mth.sin(tip);
		double ahead = 0.2 * Mth.sin(tip) - 0.2 * Mth.cos(tip);
		return new Vec3(pilot ? 0.36 : -0.36, 1.2 + up - 1.62 + 0.6, ahead).yRot(-getYRot() * Mth.DEG_TO_RAD);
	}

	/** Climbs the steps of the sea floor instead of digging into them. */
	@Override
	public float maxUpStep() {
		return 1.2F;
	}

	/** They sit facing the window and turn only their heads. */
	@Override
	protected void positionRider(Entity passenger, MoveFunction function) {
		super.positionRider(passenger, function);
		if (passenger instanceof LivingEntity rider) {
			rider.setYBodyRot(getYRot());
		}
	}

	/** The hull is dry inside, whatever the game thinks of the water around it. */
	@Override
	public boolean dismountsUnderwater() {
		return false;
	}

	@Override
	public void tick() {
		super.tick();
		if (isControlledByLocalInstance()) {
			steps = 0;
			steer();
			move(MoverType.SELF, getDeltaMovement());
		} else if (level().isClientSide) {
			if (steps > 0) {
				lerpPositionAndRotationStep(steps--, next.x, next.y, next.z, nextYaw, nextPitch);
			}
		}
		if (level().isClientSide) {
			double pace = position().subtract(xo, yo, zo).length();
			screwO = screw;
			screw += (float) pace * 2.4F;
			this.pace += ((float) pace - this.pace) * 0.15F;
			if (isUnderWater() && pace > 0.05 && random.nextInt(3) == 0) {
				Vec3 back = Vec3.directionFromRotation(0, getYRot()).scale(-1.5);
				level().addParticle(ParticleTypes.BUBBLE, getX() + back.x, getY() + 1.1, getZ() + back.z, 0, 0.05, 0);
			}
			return;
		}
		ServerLevel level = (ServerLevel) level();
		if (tickCount % 2 == 0) {
			shine(level);
		}
		if (tickCount % 20 == 0) {
			serve(level);
		}
	}

	/** What the engine gives, in blocks a tick each tick. */
	protected double push() {
		return 0.045;
	}

	private void steer() {
		boolean deep = isInWater();
		Vec3 v = getDeltaMovement();
		int bits = getControllingPassenger() != null ? helm.getAsInt() : 0;
		double lift = 0;
		if (getControllingPassenger() instanceof Player pilot && level().isClientSide) {
			setYRot(Mth.approachDegrees(getYRot(), pilot.getYRot(), 4));
			setXRot(Mth.approachDegrees(getXRot(), deep ? Mth.clamp(pilot.getXRot(), -50, 50) : 0, 2.5F));
			if (deep) {
				double push = (bits & 4) != 0 ? push() : (bits & 8) != 0 ? -0.025 : 0;
				v = v.add(Vec3.directionFromRotation(getXRot(), getYRot()).scale(push));
				lift = (bits & 1) != 0 ? 0.03 : (bits & 2) != 0 ? -0.03 : 0;
			}
		}
		if (deep) {
			double under = getFluidHeight(FluidTags.WATER);
			// Left alone it floats up slowly; a crew keeps it level.
			double drift = getControllingPassenger() == null ? 0.004 : under < 2 && lift >= 0 && v.y > 0 ? -0.02 : 0;
			setDeltaMovement(v.x * 0.9, (v.y + lift + drift) * 0.88, v.z * 0.9);
		} else {
			setDeltaMovement(v.x * (onGround() ? 0.5 : 0.98), v.y - 0.05, v.z * (onGround() ? 0.5 : 0.98));
		}
	}

	public int depth() {
		int surface = Swim.surface(level());
		return Math.max(0, surface - blockPosition().getY());
	}

	/** Air, dials and what lies about. */
	private void serve(ServerLevel level) {
		for (Entity one : getPassengers()) {
			if (!(one instanceof ServerPlayer player)) {
				continue;
			}
			player.setAirSupply(player.getMaxAirSupply());
			player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 60, 0, true, false, false));
			int depth = depth();
			player.displayClientMessage(Component.translatable("gui.lostworld.bathyscaphe", depth, 100 - damage() * 100 / hull()), true);
			if (level.dimension() == LostWorld.SEA_LEVEL && depth > 60 && getClass() == Bathyscaphe.class) {
				Homestead.award(player, "bathyscaphe", "done");
			}
		}
		if (getControllingPassenger() instanceof ServerPlayer pilot) {
			for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, getBoundingBox().inflate(2.5), ItemEntity::isAlive)) {
				if (!item.hasPickUpDelay()) {
					item.playerTouch(pilot);
				}
			}
		}
	}

	/** The lamp is light in the water itself: one spot at the hull, one ahead. */
	private void shine(ServerLevel level) {
		for (int i = 0; i < 2; i++) {
			BlockPos at = null;
			if (lamp()) {
				Vec3 eye = position().add(0, 1.2, 0);
				Vec3 far = eye.add(Vec3.directionFromRotation(getXRot(), getYRot()).scale(i * 7));
				if (i == 1) {
					far = level.clip(new net.minecraft.world.level.ClipContext(eye, far, net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, this)).getLocation().lerp(eye, 0.15);
				}
				at = BlockPos.containing(far);
			}
			if (at != null && at.equals(lights[i])) {
				continue;
			}
			BlockPos old = lights[i];
			lights[i] = null;
			if (at != null && level.isLoaded(at)) {
				BlockState there = level.getBlockState(at);
				if (there.is(Blocks.WATER) && there.getFluidState().isSource()) {
					level.setBlock(at, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, i == 0 ? 13 : 15).setValue(LightBlock.WATERLOGGED, true), 2);
					lights[i] = at;
				}
			}
			dark(level, old, i);
		}
	}

	private void dark(ServerLevel level, BlockPos at, int i) {
		if (at != null && !at.equals(lights[1 - i]) && level.isLoaded(at) && level.getBlockState(at).is(Blocks.LIGHT)) {
			level.setBlock(at, Blocks.WATER.defaultBlockState(), 2);
		}
	}

	@Override
	public void remove(RemovalReason reason) {
		if (level() instanceof ServerLevel level) {
			for (int i = 0; i < 2; i++) {
				BlockPos old = lights[i];
				lights[i] = null;
				dark(level, old, i);
			}
		}
		super.remove(reason);
	}

	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
		Vec3 side = Vec3.directionFromRotation(0, getYRot() + 90).scale(1.7);
		for (Vec3 way : new Vec3[] {side, side.scale(-1), new Vec3(0, 2.5, 0)}) {
			Vec3 at = position().add(way);
			if (level().noCollision(passenger, passenger.getLocalBoundsForPose(net.minecraft.world.entity.Pose.SWIMMING).move(at))) {
				return at;
			}
		}
		return position();
	}

	@Override
	public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps) {
		next = new Vec3(x, y, z);
		nextYaw = yaw;
		nextPitch = pitch;
		this.steps = 3;
	}

	@Override
	public double lerpTargetX() {
		return steps > 0 ? next.x : getX();
	}

	@Override
	public double lerpTargetY() {
		return steps > 0 ? next.y : getY();
	}

	@Override
	public double lerpTargetZ() {
		return steps > 0 ? next.z : getZ();
	}

	@Override
	protected MovementEmission getMovementEmission() {
		return MovementEmission.EVENTS;
	}

	@Override
	public boolean isPushedByFluid() {
		return false;
	}

	@Override
	public boolean isPickable() {
		return !isRemoved();
	}

	@Override
	public boolean canBeCollidedWith() {
		return true;
	}

	@Override
	public ItemStack getPickResult() {
		return packed();
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
		damage(tag.getInt("Damage"));
		entityData.set(LAMP, !tag.contains("Lamp") || tag.getBoolean("Lamp"));
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
		tag.putInt("Damage", damage());
		tag.putBoolean("Lamp", entityData.get(LAMP));
	}
}
