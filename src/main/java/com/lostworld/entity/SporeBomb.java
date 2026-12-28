package com.lostworld.entity;

import com.lostworld.LostWorld;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;

/** Thrown by explorers and spat by the Rootmaw. Harms no blocks. */
public class SporeBomb extends ThrowableItemProjectile {
	public SporeBomb(EntityType<? extends SporeBomb> type, Level level) {
		super(type, level);
	}

	public SporeBomb(Level level, LivingEntity owner) {
		super(LostWorld.SPORE_BOMB_ENTITY, owner, level);
	}

	@Override
	protected Item getDefaultItem() {
		return LostWorld.SPORE_BOMB;
	}

	@Override
	protected void onHit(HitResult hit) {
		super.onHit(hit);
		if (!(level() instanceof ServerLevel server)) {
			return;
		}
		boolean fromPlant = getOwner() instanceof Dinosaur;
		for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(3.5))) {
			if (victim == getOwner() || fromPlant && victim instanceof Dinosaur) {
				continue;
			}
			victim.hurt(damageSources().thrown(this, getOwner()), fromPlant ? 6 : victim instanceof Dinosaur ? 16 : 9);
			victim.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 1));
		}
		server.sendParticles(ParticleTypes.EXPLOSION, getX(), getY(), getZ(), 2, 0.5, 0.5, 0.5, 0);
		server.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, getX(), getY(), getZ(), 90, 1.6, 1.2, 1.6, 0.1);
		playSound(SoundEvents.GENERIC_EXPLODE.value(), 0.8F, 1.4F);
		discard();
	}
}
