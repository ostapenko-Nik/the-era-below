package com.lostworld.entity;

import com.lostworld.LostWorld;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

/** What a smoke bomb leaves behind for a while: spore fog gives way to it and no animal finds anybody in it. */
public class SmokeCloud extends Entity {
	private static final double RADIUS = 5.5;
	private static final int LIFE = 300;
	private int age;

	public SmokeCloud(EntityType<? extends SmokeCloud> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	public static boolean hides(Entity one) {
		return !one.level().getEntitiesOfClass(SmokeCloud.class, one.getBoundingBox().inflate(RADIUS), cloud -> cloud.distanceToSqr(one) < RADIUS * RADIUS).isEmpty();
	}

	@Override
	public void tick() {
		super.tick();
		age++;
		if (level().isClientSide) {
			for (int i = 0; i < 5; i++) {
				double a = random.nextDouble() * Math.PI * 2;
				double r = RADIUS * Math.sqrt(random.nextDouble());
				level().addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX() + Math.cos(a) * r, getY() + random.nextDouble() * 3, getZ() + Math.sin(a) * r, 0, 0.012, 0);
			}
			return;
		}
		if (age % 10 == 1) {
			int r = (int) RADIUS + 2;
			for (BlockPos pos : BlockPos.betweenClosed(blockPosition().offset(-r, -4, -r), blockPosition().offset(r, 5, r))) {
				if (level().getBlockState(pos).is(LostWorld.LAUGHING_GAS)) {
					level().setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
				}
			}
			for (Dinosaur hunter : level().getEntitiesOfClass(Dinosaur.class, getBoundingBox().inflate(40), one -> one.getTarget() != null && !(one instanceof Boss))) {
				LivingEntity target = hunter.getTarget();
				if (target.distanceToSqr(this) < RADIUS * RADIUS) {
					hunter.setTarget(null);
					hunter.setLastHurtByMob(null);
				}
			}
		}
		if (age > LIFE) {
			discard();
		}
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
		age = tag.getInt("Age");
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
		tag.putInt("Age", age);
	}
}
