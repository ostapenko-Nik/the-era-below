package com.lostworld.client;

import com.lostworld.entity.RisingChest;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

/** Shakes the view while the ground opens over Ashfang's hoard. */
public final class Quake {
	private static float before;
	private static float now;
	/** Waiting to be felt: the last footfall of something heavy. */
	private static float step;

	private Quake() {
	}

	/** A foot comes down this far away. */
	static void footfall(double distance, float weight) {
		step = Math.max(step, 0.3F * weight * Mth.clamp(1.15F - (float) distance / 24, 0, 1));
	}

	static void tick(Minecraft client) {
		before = now;
		float want = 0;
		if (client.level != null && client.player != null) {
			want = Weather.tremor(client);
			for (RisingChest chest : client.level.getEntitiesOfClass(RisingChest.class, client.player.getBoundingBox().inflate(56))) {
				want = Math.max(want, chest.shake() * Mth.clamp(1.3F - chest.distanceTo(client.player) / 50, 0, 1));
			}
		}
		if (client.level != null && client.player != null) {
			for (var beast : com.lostworld.entity.Leviathan.SEEN) {
				if (beast.mode() == com.lostworld.entity.Leviathan.Mode.SHAKE && beast.since > 6 && beast.distanceTo(client.player) < 60) {
					want = Math.max(want, beast.since % 22 > 16 ? 1 : 0.35F);
				}
			}
		}
		now = Math.max(Mth.approach(now, want, 0.08F), step);
		step = 0;
	}

	public static void shake(PoseStack pose, float partial) {
		float force = Mth.lerp(partial, before, now) * Minecraft.getInstance().options.screenEffectScale().get().floatValue();
		if (force <= 0.001F || Minecraft.getInstance().player == null) {
			return;
		}
		float t = Minecraft.getInstance().player.tickCount + partial;
		pose.mulPose(Axis.ZP.rotationDegrees((Mth.sin(t * 2.1F) + Mth.sin(t * 3.7F)) * 1.5F * force));
		pose.mulPose(Axis.XP.rotationDegrees((Mth.sin(t * 2.7F + 1) + Mth.sin(t * 4.3F)) * 1.3F * force));
		pose.translate(0, Mth.sin(t * 3.1F) * 0.04F * force, 0);
	}
}
