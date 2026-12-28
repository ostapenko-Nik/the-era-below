package com.lostworld.entity;

import com.lostworld.LostWorld;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;

public class SmokeBomb extends ThrowableItemProjectile {
	public SmokeBomb(EntityType<? extends SmokeBomb> type, Level level) {
		super(type, level);
	}

	public SmokeBomb(Level level, LivingEntity owner) {
		super(LostWorld.SMOKE_BOMB_ENTITY, owner, level);
	}

	@Override
	protected Item getDefaultItem() {
		return LostWorld.SMOKE_BOMB;
	}

	@Override
	protected void onHit(HitResult hit) {
		super.onHit(hit);
		if (!level().isClientSide) {
			SmokeCloud cloud = new SmokeCloud(LostWorld.SMOKE_CLOUD, level());
			cloud.setPos(position());
			level().addFreshEntity(cloud);
			playSound(SoundEvents.FIRE_EXTINGUISH, 1.2F, 0.6F);
			Harker.hear(level(), position(), 22);
			discard();
		}
	}
}
