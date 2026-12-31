package com.lostworld.entity;

import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Shared by everything that lives in the water. */
final class Swim {
	private Swim() {
	}

	/** The highest block of water in this world. */
	static int surface(Level level) {
		return level.dimension() == com.lostworld.Deep.LEVEL ? com.lostworld.world.DeepShape.LEVEL : level.dimension() == com.lostworld.LostWorld.SEA_LEVEL ? com.lostworld.world.SeaShape.LEVEL : level.getSeaLevel() - 1;
	}

	static PathNavigation navigation(Dinosaur one, Level level) {
		return new WaterBoundPathNavigation(one, level) {
			@Override
			protected void trimPath() {
			}
		};
	}

	/** Glides on under water. False on land, where ordinary movement applies. */
	static boolean travel(Dinosaur one, Vec3 input) {
		if (!one.isInWater() || !one.isControlledByLocalInstance()) {
			return false;
		}
		if (input.lengthSqr() > 0) {
			one.moveRelative(one.getSpeed(), input);
		}
		one.move(MoverType.SELF, one.getDeltaMovement());
		one.setDeltaMovement(one.getDeltaMovement().scale(0.9));
		one.calculateEntityAnimation(true);
		return true;
	}

	/** Off the water: jumps about until it is back. */
	static void stranded(Dinosaur one) {
		if (!one.isInWater() && one.onGround() && one.tickCount % 20 == 0) {
			one.setDeltaMovement(one.getDeltaMovement().add((one.getRandom().nextDouble() - 0.5) * 0.5, 0.4, (one.getRandom().nextDouble() - 0.5) * 0.5));
			one.hasImpulse = true;
		}
	}
}
