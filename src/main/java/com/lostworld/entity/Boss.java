package com.lostworld.entity;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A named beast with a health bar for everyone within {@link #barRange} blocks. Below half health it is {@link #enraged()}. */
public abstract class Boss extends Dinosaur {
	private final ServerBossEvent bar;
	private Vec3 home;
	protected int pause = 60;

	protected Boss(EntityType<? extends Boss> type, Level level, BossEvent.BossBarColor color) {
		super(type, level);
		this.bar = new ServerBossEvent(getDisplayName(), color, BossEvent.BossBarOverlay.NOTCHED_10);
		this.xpReward = 250;
	}

	public boolean enraged() {
		return getHealth() < getMaxHealth() * 0.5F;
	}

	/** Wild animals can wear a great beast down to half its health, but the kill is left to the player. */
	@Override
	public boolean hurt(net.minecraft.world.damagesource.DamageSource source, float amount) {
		if (source.getEntity() instanceof Dinosaur) {
			return !enraged() && super.hurt(source, amount * 0.35F);
		}
		return super.hurt(source, amount);
	}

	/** Picks a special move for a target at this distance, or NONE. */
	protected abstract Action special(double distance);

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (home == null) {
			home = position();
		}
		LivingEntity target = getTarget();
		bar.setProgress(getHealth() / getMaxHealth());
		if (tickCount % 5 == 0) {
			for (ServerPlayer player : ((ServerLevel) level()).players()) {
				if (player.distanceToSqr(this) < barRange() * barRange()) {
					bar.addPlayer(player);
				} else {
					bar.removePlayer(player);
				}
			}
		}
		if (target != null && tooFar(target)) {
			setTarget(null);
			getNavigation().moveTo(home.x, home.y, home.z, 1);
		}
		if (getTarget() == null) {
			return;
		}
		if (--pause <= 0 && action() == Action.NONE) {
			Action move = special(distanceTo(target));
			if (move != Action.NONE) {
				getLookControl().setLookAt(target);
				act(move);
				pause = (enraged() ? 45 : 80) + random.nextInt(40);
			} else {
				pause = 10;
			}
		}
	}

	protected double barRange() {
		return 50;
	}

	/** How far from its home it may go; targets a little further out are ignored. */
	protected double leash() {
		return 90;
	}

	protected Vec3 home() {
		return home == null ? position() : home;
	}

	protected void settle(Vec3 spot) {
		home = spot;
	}

	/** Horizontal distance from the middle of its ground. */
	protected double strayed(Vec3 spot) {
		return spot.subtract(home()).horizontalDistance();
	}

	private boolean tooFar(LivingEntity target) {
		return strayed(position()) > leash() + 4 || strayed(target.position()) > leash() + 9;
	}

	@Override
	public void stopSeenByPlayer(ServerPlayer player) {
		super.stopSeenByPlayer(player);
		bar.removePlayer(player);
	}

	@Override
	public void setCustomName(Component name) {
		super.setCustomName(name);
		bar.setName(getDisplayName());
	}

	@Override
	public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		if (home != null) {
			tag.putDouble("HomeX", home.x);
			tag.putDouble("HomeY", home.y);
			tag.putDouble("HomeZ", home.z);
		}
	}

	@Override
	public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		if (tag.contains("HomeX")) {
			home = new Vec3(tag.getDouble("HomeX"), tag.getDouble("HomeY"), tag.getDouble("HomeZ"));
		}
		bar.setName(getDisplayName());
	}

	@Override
	protected boolean canRide(net.minecraft.world.entity.Entity vehicle) {
		return false;
	}

	@Override
	public boolean canUsePortal(boolean allowPassengers) {
		return false;
	}
}
