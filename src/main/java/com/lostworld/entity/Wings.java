package com.lostworld.entity;

import net.minecraft.util.Mth;

/** Client side: eased values for the pose of a flyer, now and one tick ago. */
public final class Wings {
	public float bank;
	public float bankBefore;
	/** 1 for hard work, 0 for still wings. */
	public float effort = 0.5F;
	public float effortBefore = 0.5F;
	public float beat;
	public float beatBefore;
	/** 1 when it sits on the ground with folded wings. */
	public float perch;
	public float perchBefore;

	/** @param strain whether it works as hard as it can, whatever its course */
	void tick(Dinosaur one, boolean strain) {
		bankBefore = bank;
		effortBefore = effort;
		beatBefore = beat;
		perchBefore = perch;
		boolean ground = one.onGround();
		perch += ((ground ? 1 : 0) - perch) * 0.16F;
		float turn = Mth.wrapDegrees(one.getYRot() - one.yRotO);
		bank += (Mth.clamp(turn * 0.2F, -1.05F, 1.05F) - bank) * 0.14F;
		// Hard work on the way up, still wings on the way down, a few lazy beats in level flight.
		float climb = -one.getXRot() / 25F;
		float lazy = Mth.sin((one.tickCount + one.getId() * 37) * 0.035F) > 0.35F ? 0.55F : 0.06F;
		float want = strain ? 1 : ground ? 0 : climb > 0.25F ? 1F : climb < -0.3F ? 0F : lazy;
		effort += (want - effort) * 0.09F;
		// Short, hurried beats while it takes off or settles down.
		boolean slow = !ground && one.position().subtract(one.xo, one.yo, one.zo).horizontalDistanceSqr() < 0.36;
		beat += (0.2F + (slow ? 0.36F : 0.22F) * effort) * (one.getBbWidth() < 1.5F ? 1.9F : one.getBbWidth() > 4 ? 0.8F : 1);
	}
}
