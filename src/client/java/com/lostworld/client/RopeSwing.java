package com.lostworld.client;

import com.lostworld.entity.RopeAnchor;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;

/**
 * Movement while hanging on the rope hook: gravity, a push from the movement keys and a rope that pulls back like rubber once it
 * is taut. There is hardly any drag, so a swing keeps going, and speed is kept when the rope is let go.
 */
public final class RopeSwing {
	private static final double STIFFNESS = 0.26;
	private static final double SHORTEST = 2;
	private static int anchorId = -1;
	private static double length;

	private RopeSwing() {
	}

	/** Returns true when it has moved the player and the usual movement must be skipped. */
	public static boolean travel(LocalPlayer player, Vec3 input) {
		RopeAnchor anchor = RopeAnchor.of(player);
		if (anchor == null || player.getAbilities().flying || player.isPassenger() || player.isInWater() || player.isInLava()) {
			anchorId = -1;
			return false;
		}
		Vec3 hold = player.position().add(0, 1.5, 0);
		double distance = hold.distanceTo(anchor.position());
		if (anchor.getId() != anchorId) {
			anchorId = anchor.getId();
			length = Math.max(SHORTEST, distance);
		}
		if (player.input.jumping) {
			length = Math.max(SHORTEST, Math.min(length, distance + 1) - 0.34);
		} else if (player.input.shiftKeyDown && !player.onGround()) {
			length = Math.min(RopeAnchor.RANGE, length + 0.4);
		}
		if (player.onGround() && distance <= length) {
			return false;
		}
		double yaw = player.getYRot() * Mth.DEG_TO_RAD;
		double sin = Math.sin(yaw);
		double cos = Math.cos(yaw);
		Vec3 push = new Vec3(input.x * cos - input.z * sin, 0, input.z * cos + input.x * sin);
		Vec3 v = player.getDeltaMovement().add(push.scale(0.028 / Math.max(1, push.length()))).add(0, -0.08, 0);
		Vec3 out = hold.add(v).subtract(anchor.position());
		double stretch = out.length() - length;
		if (stretch > 0) {
			out = out.normalize();
			v = v.subtract(out.scale(stretch * STIFFNESS));
			// Eats some of the bounce, none of the swing.
			v = v.subtract(out.scale(v.dot(out) * 0.12));
		}
		v = v.scale(0.996);
		if (v.lengthSqr() > 9) {
			v = v.normalize().scale(3);
		}
		player.setDeltaMovement(v);
		player.move(MoverType.SELF, v);
		if (player.horizontalCollision) {
			// Kicks off the wall a little.
			player.setDeltaMovement(player.getDeltaMovement().add(-v.x * 0.35, 0, -v.z * 0.35));
		}
		player.resetFallDistance();
		player.calculateEntityAnimation(false);
		return true;
	}
}
