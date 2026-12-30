package com.lostworld.entity;

import com.lostworld.world.CableWays;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Hangs from a cable and runs from one pylon to the other as soon as somebody sits down in it. Room for four. */
public class CableCabin extends Entity {
	/** From the cable down to the floor. */
	public static final double HANGS = 2.85;
	private static final EntityDataAccessor<Integer> MOVES = SynchedEntityData.defineId(CableCabin.class, EntityDataSerializers.INT);
	private static final double FAST = 0.42;
	private static final double[][] SEATS = {{-0.4, -0.4}, {0.4, -0.4}, {-0.4, 0.4}, {0.4, 0.4}};
	private int way;
	private int number;
	private Vec3 from = Vec3.ZERO;
	private Vec3 to = Vec3.ZERO;
	/** Blocks from the first pylon, how fast, and where to; -1 to rest. */
	private double run;
	private double speed;
	private double goal = -1;
	private int wait;
	private int steps;
	private Vec3 next = Vec3.ZERO;
	private float nextYaw;

	public CableCabin(EntityType<? extends CableCabin> type, Level level) {
		super(type, level);
		noPhysics = true;
		blocksBuilding = true;
	}

	/** What a cabin takes up under this point of the cable. */
	public static AABB room(Vec3 cable) {
		return new AABB(cable.x - 0.85, cable.y - HANGS, cable.z - 0.85, cable.x + 0.85, cable.y - 0.3, cable.z + 0.85);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(MOVES, 0);
	}

	public int way() {
		return way;
	}

	public int number() {
		return number;
	}

	public boolean moves() {
		return entityData.get(MOVES) != 0;
	}

	public void hang(CableWays.Way on, double at) {
		way = on.id;
		number = on.cabin;
		from = on.from;
		to = on.to;
		run = at * from.distanceTo(to);
		place();
		setOldPosAndRot();
	}

	private void place() {
		double length = Math.max(1, from.distanceTo(to));
		Vec3 at = CableWays.on(from, to, Math.clamp(run / length, 0, 1));
		setPos(at.x, at.y - HANGS, at.z);
		Vec3 along = to.subtract(from);
		if (along.horizontalDistanceSqr() > 1) {
			setYRot((float) Math.toDegrees(Math.atan2(-along.x, along.z)));
		}
	}

	/** True while it rests at this end (0 or 1). */
	public boolean at(double end) {
		return goal < 0 && Math.abs(run - end * from.distanceTo(to)) < 0.6;
	}

	public void send(double end) {
		goal = end * from.distanceTo(to);
		wait = 0;
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide) {
			if (steps > 0) {
				lerpPositionAndRotationStep(steps--, next.x, next.y, next.z, nextYaw, 0);
			}
			return;
		}
		ServerLevel level = (ServerLevel) level();
		if (tickCount % 20 == 1) {
			CableWays.Way mine = CableWays.get(level, way);
			if (mine == null || mine.cabin != number) {
				ejectPassengers();
				discard();
				return;
			}
		}
		double length = from.distanceTo(to);
		if (goal < 0) {
			if (isVehicle() && getFirstPassenger() instanceof Player && ++wait > 30) {
				send(run < length / 2 ? 1 : 0);
			}
			if (!isVehicle()) {
				wait = 0;
			}
			return;
		}
		double left = goal - run;
		// Gently off, gently in.
		double most = Math.min(FAST, 0.05 + Math.abs(left) * 0.07);
		speed = Math.min(most, speed + 0.012);
		if (Math.abs(left) <= speed) {
			run = goal;
			goal = -1;
			speed = 0;
			// Whoever has arrived may sit and look for as long as they like.
			wait = Integer.MIN_VALUE;
			entityData.set(MOVES, 0);
			place();
			level.playSound(null, blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 0.7F, 1.7F);
			for (Entity one : getPassengers()) {
				if (one instanceof ServerPlayer player) {
					CableWays.arrived(player, (int) length);
				}
			}
			return;
		}
		run += Math.signum(left) * speed;
		entityData.set(MOVES, left > 0 ? 1 : -1);
		place();
		if (tickCount % 12 == 0) {
			level.playSound(null, getX(), getY() + HANGS, getZ(), SoundEvents.CHAIN_STEP, SoundSource.BLOCKS, 0.5F, 0.7F);
		}
	}

	@Override
	public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps) {
		next = new Vec3(x, y, z);
		nextYaw = yaw;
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
	public InteractionResult interact(Player player, InteractionHand hand) {
		if (player.isSecondaryUseActive() || !canAddPassenger(player)) {
			return InteractionResult.PASS;
		}
		if (!level().isClientSide) {
			return player.startRiding(this) ? InteractionResult.CONSUME : InteractionResult.PASS;
		}
		return InteractionResult.SUCCESS;
	}

	/** Everybody who gets in wants to go somewhere. */
	@Override
	protected void addPassenger(Entity passenger) {
		super.addPassenger(passenger);
		wait = 0;
	}

	@Override
	protected boolean canAddPassenger(Entity passenger) {
		return getPassengers().size() < SEATS.length && passenger.getBbWidth() < 1.4F;
	}

	@Override
	protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
		int i = Math.max(0, getPassengers().indexOf(passenger));
		double[] seat = SEATS[Math.min(i, SEATS.length - 1)];
		return new Vec3(seat[0], 0.75, seat[1]).yRot(-getYRot() * ((float) Math.PI / 180));
	}

	/** Beside the pylon if it is near, otherwise where the cabin hangs. */
	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
		BlockPos here = BlockPos.containing(getX(), getY() + 0.3, getZ());
		Vec3 best = null;
		double nearest = 1e9;
		for (BlockPos pos : BlockPos.betweenClosed(here.offset(-3, -2, -3), here.offset(3, 1, 3))) {
			double floor = level().getBlockFloorHeight(pos);
			if (!DismountHelper.isBlockFloorValid(floor)) {
				continue;
			}
			Vec3 spot = Vec3.upFromBottomCenterOf(pos, floor);
			double far = spot.distanceToSqr(getX(), getY(), getZ());
			if (far < nearest && far > 1.2 && DismountHelper.canDismountTo(level(), passenger, passenger.getLocalBoundsForPose(passenger.getPose()).move(spot))) {
				nearest = far;
				best = spot;
			}
		}
		return best != null ? best : new Vec3(getX(), getY() + 0.1, getZ());
	}

	@Override
	public boolean isPickable() {
		return !isRemoved();
	}

	@Override
	public boolean canBeCollidedWith() {
		return false;
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		return false;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 160 * 160;
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
		way = tag.getInt("Way");
		number = tag.getInt("Number");
		run = tag.getDouble("Run");
		goal = tag.contains("Goal") ? tag.getDouble("Goal") : -1;
		from = new Vec3(tag.getDouble("FromX"), tag.getDouble("FromY"), tag.getDouble("FromZ"));
		to = new Vec3(tag.getDouble("ToX"), tag.getDouble("ToY"), tag.getDouble("ToZ"));
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
		tag.putInt("Way", way);
		tag.putInt("Number", number);
		tag.putDouble("Run", run);
		tag.putDouble("Goal", goal);
		tag.putDouble("FromX", from.x);
		tag.putDouble("FromY", from.y);
		tag.putDouble("FromZ", from.z);
		tag.putDouble("ToX", to.x);
		tag.putDouble("ToY", to.y);
		tag.putDouble("ToZ", to.z);
	}
}
