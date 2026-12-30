package com.lostworld.entity;

import java.util.EnumSet;
import java.util.List;

import com.lostworld.entity.Dinosaur.Action;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/** The daily round: to the water when thirsty, asleep at night while one of the herd stays awake, and to whatever a lure promises. */
class RoutineGoal extends Goal {
	private final Dinosaur dino;
	private int thirst;
	private BlockPos water;
	private int time;

	RoutineGoal(Dinosaur dino) {
		this.dino = dino;
		this.thirst = 600 + dino.getRandom().nextInt(3600);
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	private boolean idle() {
		return dino.getTarget() == null && !dino.rivalry().busy() && !dino.isVehicle() && !dino.snared() && dino.action() == Action.NONE;
	}

	@Override
	public boolean canUse() {
		thirst -= 2;
		if (dino.called() != null) {
			return idle();
		}
		if (dino.tickCount % 40 != dino.getId() % 20 * 2 || !idle()) {
			return false;
		}
		if (dino.level().isNight() != dino.nocturnal() && (dino.ownerId() == null || dino.bond().stays()) && !guard() && dino.getRandom().nextInt(dino.nocturnal() ? 24 : 4) == 0) {
			dino.getNavigation().stop();
			dino.act(Action.SLEEP);
			return false;
		}
		if (thirst <= 0 && dino.ownerId() == null) {
			water = find();
			thirst = water == null ? 1200 : 3000 + dino.getRandom().nextInt(3000);
			return water != null;
		}
		return false;
	}

	/** The one with the lowest number keeps watch. A loner sleeps with one eye open anyway. */
	private boolean guard() {
		List<Dinosaur> herd = dino.level().getEntitiesOfClass(Dinosaur.class, dino.getBoundingBox().inflate(24, 8, 24), one -> one != dino && one.getType() == dino.getType() && one.isAlive());
		return !herd.isEmpty() && herd.stream().allMatch(one -> one.getId() > dino.getId());
	}

	private BlockPos find() {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		BlockPos best = null;
		for (int i = 0; i < 90; i++) {
			int x = dino.getBlockX() + dino.getRandom().nextInt(57) - 28;
			int z = dino.getBlockZ() + dino.getRandom().nextInt(57) - 28;
			for (int y = dino.getBlockY() + 5; y > dino.getBlockY() - 8; y--) {
				if (!dino.level().getBlockState(pos.set(x, y, z)).isAir()) {
					if (dino.level().getFluidState(pos).is(FluidTags.WATER) && (best == null || pos.distSqr(dino.blockPosition()) < best.distSqr(dino.blockPosition()))) {
						best = pos.immutable();
					}
					break;
				}
			}
		}
		return best;
	}

	@Override
	public void start() {
		time = 0;
	}

	@Override
	public boolean canContinueToUse() {
		return (dino.called() != null || water != null && time < 500) && dino.getTarget() == null && !dino.rivalry().busy() && !dino.snared();
	}

	@Override
	public void stop() {
		water = null;
		dino.getNavigation().stop();
	}

	@Override
	public void tick() {
		time++;
		Vec3 to = dino.called() != null ? dino.called() : water.getCenter();
		double near = dino.getBbWidth() * 0.5 + 3.5;
		if (dino.position().subtract(to).horizontalDistanceSqr() > near * near) {
			if (time % 10 == 1) {
				dino.getNavigation().moveTo(to.x, to.y, to.z, dino.called() == null ? 1 : dino.getTags().contains("lostworld_trek") ? 1.8 : 1.25);
			}
			return;
		}
		dino.getNavigation().stop();
		if (dino.called() != null) {
			dino.getLookControl().setLookAt(to.x, to.y + 1, to.z);
			return;
		}
		float yaw = (float) (Mth.atan2(to.z - dino.getZ(), to.x - dino.getX()) * Mth.RAD_TO_DEG) - 90;
		dino.setYRot(yaw);
		dino.yBodyRot = dino.yHeadRot = yaw;
		dino.act(Action.DRINK);
		water = null;
	}

	/** Drops around the muzzle while it drinks; called by the animal itself, which stands still for that. */
	static void sip(Dinosaur dino) {
		if (dino.level() instanceof ServerLevel level) {
			Vec3 mouth = dino.position().add(Vec3.directionFromRotation(0, dino.yBodyRot).scale(dino.getBbWidth() * 0.5 + 2.4));
			level.sendParticles(ParticleTypes.SPLASH, mouth.x, dino.getY() + 0.3, mouth.z, 8, 0.4, 0.1, 0.4, 0.1);
			dino.playSound(SoundEvents.GENERIC_DRINK, 0.7F, 0.6F);
		}
	}
}
