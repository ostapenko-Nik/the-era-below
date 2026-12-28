package com.lostworld.entity;

import com.lostworld.LostWorld;
import com.lostworld.item.ArmorSets;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** How well a player goes unnoticed. */
public final class Stealth {
	private Stealth() {
	}

	/** What is left of an animal's sight when it looks at this target: 1 in plain view, 0 behind smoke. */
	public static double seen(LivingEntity target) {
		if (SmokeCloud.hides(target)) {
			return 0;
		}
		double sight = target.isCrouching() ? 0.35 : 1;
		if (target instanceof Player player) {
			if (ArmorSets.SHADOW.worn(player)) {
				sight *= 0.5;
			}
			if (charmed(player)) {
				sight *= 0.6;
			}
			if (player.getVehicle() instanceof Dinosaur mount) {
				// A guanlong slips through the ferns; nobody picks a quarrel with a tyrannosaurus.
				sight *= mount.getType() == LostWorld.GUANLONG ? 0.3 : mount.getType() == LostWorld.TYRANNOSAUR ? 0.4 : 1;
			}
		}
		return sight;
	}

	/** Carries the reward for the full field journal. */
	public static boolean charmed(Player player) {
		return player.getInventory().contains(stack -> stack.is(LostWorld.NATURALIST_CHARM));
	}

	/** How far steps can be heard, in blocks. */
	public static double noise(LivingEntity one) {
		boolean moving = one.getDeltaMovement().horizontalDistanceSqr() > 0.0009 || one instanceof Player && one.walkDist - one.walkDistO > 0.02F;
		if (one.isCrouching() || !moving) {
			return 0;
		}
		return one instanceof Player player && ArmorSets.SHADOW.worn(player) ? player.isSprinting() ? 6 : 0 : one.isSprinting() ? 24 : 13;
	}
}
