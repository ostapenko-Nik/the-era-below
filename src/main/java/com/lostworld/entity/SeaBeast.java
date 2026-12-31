package com.lostworld.entity;

import com.lostworld.LostWorld;

import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.control.SmoothSwimmingLookControl;
import net.minecraft.world.entity.ai.control.SmoothSwimmingMoveControl;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;

/**
 * Peaceful swimmers of the hushed sea: shy ichthyosaurs in schools, ammonites that drift about, the plesiosaur, won over with fish and
 * ridden under water, and the archelon, a slow and sturdy carrier that eats weed.
 */
public class SeaBeast extends Dinosaur {
	private static final String SINGER = "lostworld.singer";
	/** Where the song calls it, or null. */
	private Vec3 lead;

	public SeaBeast(EntityType<? extends SeaBeast> type, Level level) {
		super(type, level);
		setPathfindingMalus(PathType.WATER, 0);
		moveControl = new SmoothSwimmingMoveControl(this, 80, type == LostWorld.ICHTHYOSAUR ? 14 : type == LostWorld.ARCHELON || type == com.lostworld.Deep.BASILOSAURUS ? 3 : 6, 0.05F, 0.1F, true);
		lookControl = new SmoothSwimmingLookControl(this, 12);
		xpReward = 6;
	}

	private boolean shy() {
		return getType() == LostWorld.ICHTHYOSAUR || getType() == LostWorld.AMMONITE || getType() == com.lostworld.Deep.ANOMALOCARIS;
	}

	private boolean turtle() {
		return getType() == LostWorld.ARCHELON;
	}

	/** Comes when the conch is blown; one that waits somewhere stops waiting. */
	public void summon(Vec3 to) {
		bond().rise();
		if (distanceToSqr(to) > 40 * 40) {
			// Too far to see it swim: it simply gets here sooner.
			for (int i = 0; i < 24; i++) {
				double a = random.nextDouble() * Math.PI * 2;
				double r = 10 + random.nextDouble() * 14;
				Vec3 at = new Vec3(to.x + Math.cos(a) * r, Math.min(to.y - 2, Swim.surface(level()) - 4), to.z + Math.sin(a) * r);
				if (level().noCollision(this, getBoundingBox().move(at.subtract(position()))) && level().getFluidState(net.minecraft.core.BlockPos.containing(at)).is(FluidTags.WATER)) {
					moveTo(at.x, at.y, at.z, getYRot(), 0);
					return;
				}
			}
		}
	}

	/** Singers go back to where they came from once nobody is near, or each song would leave a herd behind. */
	@Override
	public boolean removeWhenFarAway(double distance) {
		return getTags().contains(SINGER) && ownerId() == null;
	}

	/** Follows the song to this place; null sets it free. */
	void lead(Vec3 to) {
		addTag(SINGER);
		lead = to;
	}

	@Override
	protected void registerGoals() {
		if (getType() == LostWorld.ICHTHYOSAUR) {
			goalSelector.addGoal(1, new AvoidEntityGoal<>(this, Player.class, 9, 1.6, 2.2));
			goalSelector.addGoal(1, new AvoidEntityGoal<>(this, Mosasaur.class, 24, 1.8, 2.4));
			goalSelector.addGoal(1, new AvoidEntityGoal<>(this, Dunkleosteus.class, 14, 1.6, 2.2));
		} else if (shy()) {
			goalSelector.addGoal(1, new AvoidEntityGoal<>(this, Player.class, 4, 1.2, 1.6));
		} else {
			goalSelector.addGoal(1, new StrikeGoal(this, 1.6));
			goalSelector.addGoal(2, new FollowGoal(this));
			targetSelector.addGoal(1, new HerdGuardGoal(this));
			goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 16));
		}
		goalSelector.addGoal(3, new RandomSwimmingGoal(this, 1, 12) {
			@Override
			public boolean canUse() {
				return !(ownerId() != null && bond().stays()) && !isVehicle() && lead == null && super.canUse();
			}
		});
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
	public float getWalkTargetValue(net.minecraft.core.BlockPos pos, LevelReader level) {
		return level.getFluidState(pos).is(FluidTags.WATER) ? 10 : 0;
	}

	/** Never having met anything that hunts it by daylight, a plesiosaur takes fish from any hand. */
	@Override
	public boolean calm() {
		return !shy() && getTarget() == null;
	}

	@Override
	public boolean eats(ItemStack stack) {
		return !shy() && (turtle() ? stack.is(net.minecraft.world.item.Items.KELP) || stack.is(net.minecraft.world.item.Items.SEAGRASS) || stack.is(net.minecraft.world.item.Items.SEA_PICKLE) : stack.is(ItemTags.FISHES));
	}

	@Override
	public boolean isPushedByFluid() {
		return false;
	}

	@Override
	public void travel(Vec3 input) {
		if (frozen() || !Swim.travel(this, input)) {
			super.travel(input);
		}
	}

	@Override
	protected Vec3 getRiddenInput(Player player, Vec3 input) {
		return isInWater() ? Vec3.ZERO : super.getRiddenInput(player, input);
	}

	/** Swims where the rider looks and holds the surface when they look ahead. */
	@Override
	protected void tickRidden(Player player, Vec3 input) {
		float turn = Mth.clamp(Mth.wrapDegrees(player.getYRot() - getYRot()), -6, 6);
		setRot(getYRot() + turn, Mth.approach(getXRot(), Mth.clamp(player.getXRot(), -50, 60), 4));
		yRotO = yBodyRot = yHeadRot = getYRot();
		if (!isControlledByLocalInstance() || !isInWater()) {
			return;
		}
		double dash = dash();
		double speed = dash > 0 ? dash : player.zza > 0 ? (player.isSprinting() ? 0.62 : 0.42) * (turtle() ? 0.72 : getType() == com.lostworld.Deep.BASILOSAURUS ? 1.25 : 1) : player.zza < 0 ? -0.1 : 0;
		Vec3 course = Vec3.directionFromRotation(getXRot(), getYRot()).scale(speed * bond().rider());
		Vec3 v = getDeltaMovement();
		// The ninth part that water takes away is put back, so the wanted speed is reached.
		setDeltaMovement(v.lerp(course.scale(1 / 0.95), 0.18));
		if (getFluidHeight(FluidTags.WATER) < getBbHeight() * 0.8 && getDeltaMovement().y > 0 && dash <= 0) {
			setDeltaMovement(getDeltaMovement().multiply(1, 0.3, 1));
		}
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (!turtle()) {
			Swim.stranded(this);
		}
		if (lead != null && ownerId() == null && !isVehicle()) {
			Vec3 way = lead.subtract(position());
			double far = way.length();
			setDeltaMovement(getDeltaMovement().lerp(way.scale((far > 6 ? 0.26 : 0.1) / Math.max(1, far)), 0.08));
			if (far > 2) {
				float yaw = (float) (Mth.atan2(getDeltaMovement().z, getDeltaMovement().x) * Mth.RAD_TO_DEG) - 90;
				setYRot(Mth.approachDegrees(getYRot(), yaw, 5));
				yBodyRot = yHeadRot = getYRot();
			}
		}
	}

	@Override
	public void tick() {
		super.tick();
		if (!level().isClientSide && tickCount % 40 == 0 && getFirstPassenger() instanceof Player player) {
			player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 120, 0, true, false, true));
		}
	}

	@Override
	public boolean dismountsUnderwater() {
		return false;
	}

	@Override
	public boolean checkSpawnObstruction(LevelReader level) {
		return level.isUnobstructed(this);
	}

	/** In harness it goes where the shell goes, through narrow places as well. */
	@Override
	public boolean isInWall() {
		return !(getVehicle() instanceof TideChariot) && super.isInWall();
	}
}
