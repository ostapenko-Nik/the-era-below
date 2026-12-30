package com.lostworld.entity;

import com.lostworld.LostWorld;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A dragonfly as wide as a phantom. Hangs in the air, darts off in a straight line, hangs again, and now and then settles down for a while. */
public class Meganeura extends Dinosaur {
	private Vec3 aim;
	private int hold;
	private int perched;
	/** Client side: 1 with still wings, now and one tick ago. */
	public float rest;
	public float restBefore;

	public Meganeura(EntityType<? extends Meganeura> type, Level level) {
		super(type, level);
		setNoGravity(true);
		xpReward = 2;
	}

	@Override
	protected void registerGoals() {
	}

	@Override
	protected boolean walks() {
		return false;
	}

	/** Never a danger to anybody, so it lets itself be fed by whoever comes close quietly. */
	@Override
	public boolean calm() {
		return true;
	}

	@Override
	public boolean eats(ItemStack stack) {
		return stack.is(LostWorld.CARNIVORE_FOOD) || stack.is(net.minecraft.world.item.Items.HONEYCOMB) || stack.is(net.minecraft.world.item.Items.SPIDER_EYE);
	}

	@Override
	void settled() {
		aim = null;
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (level().isClientSide) {
			restBefore = rest;
			rest = Mth.approach(rest, getDeltaMovement().lengthSqr() < 1e-4 && !level().getBlockState(blockPosition().below()).isAir() && getY() - Math.floor(getY()) < 0.2 ? 1 : 0, 0.12F);
			if (rest < 0.5F && tickCount % 12 == getId() % 12) {
				level().playLocalSound(getX(), getY(), getZ(), SoundEvents.BEE_LOOP, getSoundSource(), 0.35F, 0.55F + random.nextFloat() * 0.1F, false);
			}
		}
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (frozen() || !(level() instanceof ServerLevel server)) {
			return;
		}
		LivingEntity owner = ownerId() == null ? null : bond().owner();
		Player near = server.getNearestPlayer(getX(), getY(), getZ(), 7, false);
		boolean scared = ownerId() == null && near != null && !near.isCrouching() && !near.isSpectator() && !eats(near.getMainHandItem());
		if (perched > 0) {
			setDeltaMovement(Vec3.ZERO);
			if (scared || owner != null && !bond().stays() && distanceToSqr(owner) > 100 || --perched == 0 || level().getBlockState(blockPosition().below()).isAir()) {
				perched = 0;
				aim = null;
			}
			return;
		}
		if (aim == null || --hold <= 0 || scared && hold > 14) {
			choose(owner, scared ? near : null);
		}
		Vec3 way = aim.subtract(position());
		double left = way.length();
		// Quick off the mark, dead still at the end.
		double pace = Math.min(left * 0.24, hold > 40 ? 0.95 : 0.3);
		setDeltaMovement(getDeltaMovement().lerp(left < 0.05 ? Vec3.ZERO : way.scale(pace / left), 0.34).add(0, Math.sin((tickCount + getId()) * 0.35) * 0.006, 0));
		if (left > 1.2) {
			setYRot(Mth.approachDegrees(getYRot(), (float) Math.toDegrees(Math.atan2(way.z, way.x)) - 90, 34));
			setXRot(Mth.approach(getXRot(), (float) Math.toDegrees(-Math.atan2(way.y, way.horizontalDistance())) * 0.5F, 6));
		} else {
			setXRot(Mth.approach(getXRot(), 0, 4));
		}
		yBodyRot = yHeadRot = getYRot();
		if (horizontalCollision && hold > 5) {
			hold = 5;
		}
		if (left < 0.4 && hold < 30 && ownerId() == null == (random.nextInt(4) == 0) && !level().getBlockState(BlockPos.containing(getX(), getY() - 0.6, getZ())).isAir()) {
			perched = 80 + random.nextInt(200);
		}
	}

	/** Somewhere it can reach in a straight line: a few steps aside or right across the clearing. */
	private void choose(LivingEntity owner, Player from) {
		aim = position();
		hold = 14 + random.nextInt(36);
		boolean dart = from != null || random.nextInt(3) == 0;
		boolean land = from == null && random.nextInt(7) == 0;
		for (int attempt = 0; attempt < 9; attempt++) {
			double a = from != null ? Math.atan2(getZ() - from.getZ(), getX() - from.getX()) + random.nextGaussian() * 0.6 : random.nextDouble() * Math.PI * 2;
			double r = dart ? 9 + random.nextDouble() * 14 : 1 + random.nextDouble() * 3;
			Vec3 to = owner != null && !bond().stays() ? owner.position().add(Math.cos(a) * 3, 2.2 + random.nextDouble() * 1.6, Math.sin(a) * 3) : position().add(Math.cos(a) * r, (random.nextDouble() - 0.5) * r * 0.5, Math.sin(a) * r);
			BlockPos.MutableBlockPos ground = BlockPos.containing(to).mutable();
			int down = 0;
			while (down < 24 && level().getBlockState(ground).getCollisionShape(level(), ground).isEmpty() && level().getFluidState(ground).isEmpty()) {
				ground.move(0, -1, 0);
				down++;
			}
			if (down == 0 || down >= 24 && owner == null && attempt < 8) {
				to = to.add(0, down == 0 ? 2 : -8, 0);
			}
			boolean wet = !level().getFluidState(ground).isEmpty();
			if (land && !wet && down < 14) {
				to = new Vec3(to.x, ground.getY() + 1.05, to.z);
			} else {
				to = new Vec3(to.x, Mth.clamp(to.y, ground.getY() + 2.2, ground.getY() + 13), to.z);
			}
			if (level().clip(new ClipContext(position().add(0, 0.4, 0), to.add(0, 0.4, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, this)).getType() == HitResult.Type.MISS) {
				aim = to;
				hold = dart || land || owner != null && distanceToSqr(owner) > 64 ? 60 + random.nextInt(20) : hold;
				return;
			}
		}
	}

	@Override
	public void travel(Vec3 input) {
		if (!frozen()) {
			if (isControlledByLocalInstance()) {
				move(MoverType.SELF, getDeltaMovement());
			}
			calculateEntityAnimation(true);
		}
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		perched = 0;
		aim = null;
		return super.hurt(source, amount);
	}

	@Override
	public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
	}

	/** The hum of the wings is all one hears of it. */
	@Override
	protected net.minecraft.sounds.SoundEvent getAmbientSound() {
		return null;
	}
}
