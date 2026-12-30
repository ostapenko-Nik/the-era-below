package com.lostworld.client;

import com.lostworld.world.Season.Event;
import com.lostworld.world.SeasonNote;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/** What the cavern goes through, as the server tells it, and the time of day under the ice; both eased. */
public final class Weather {
	private static SeasonNote note = new SeasonNote(0, 100, 100);
	private static int silence = 999;
	private static float ashBefore;
	private static float ash;
	private static float furyBefore;
	private static float fury;
	private static float nightBefore;
	private static float night;

	private Weather() {
	}

	static void hear(SeasonNote said) {
		note = said;
		silence = 0;
	}

	/** Null while the player is not in a cavern. */
	static SeasonNote note() {
		return silence < 120 ? note : null;
	}

	static Event event() {
		return silence < 120 ? Event.values()[Math.floorMod(note.event(), Event.values().length)] : Event.NONE;
	}

	static void tick(Minecraft client) {
		silence++;
		ashBefore = ash;
		furyBefore = fury;
		nightBefore = night;
		if (client.level == null || client.player == null) {
			silence = 999;
			ashBefore = ash = furyBefore = fury = nightBefore = night = 0;
			return;
		}
		Event event = event();
		ash = Mth.approach(ash, event == Event.ASH_WINTER ? 1 : event == Event.ERUPTION ? 0.4F : 0, 0.004F);
		fury = Mth.approach(fury, event == Event.ERUPTION ? 1 : 0, 0.01F);
		// 1 in the middle of the night, 0 all day. The first look is not eased, or every join would begin with a sunrise.
		float dark = Mth.clamp((0.12F - Mth.cos(client.level.getTimeOfDay(1) * Mth.TWO_PI)) * 2.4F, 0, 1);
		night = client.player.tickCount < 5 ? dark : Mth.approach(night, dark, 0.02F);
		float here = Atmosphere.strength(1);
		if (client.isPaused() || here < 0.5F) {
			return;
		}
		BlockPos eye = client.gameRenderer.getMainCamera().getBlockPosition();
		RandomSource random = client.level.random;
		for (int i = 0; i < 16 * ash; i++) {
			client.level.addParticle(i % 3 == 0 ? ParticleTypes.WHITE_ASH : ParticleTypes.ASH, eye.getX() + (random.nextDouble() - 0.5) * 40, eye.getY() + (random.nextDouble() - 0.2) * 20, eye.getZ() + (random.nextDouble() - 0.5) * 40, 0, 0, 0);
		}
		if (night > 0.5F && Atmosphere.inferno(1) < 0.4F && random.nextInt(3) == 0) {
			// Small lights between the ferns.
			BlockPos pos = eye.offset(random.nextInt(41) - 20, random.nextInt(9) - 6, random.nextInt(41) - 20);
			if (client.level.isEmptyBlock(pos)) {
				client.level.addParticle(ParticleTypes.GLOW, pos.getX() + random.nextDouble(), pos.getY() + random.nextDouble(), pos.getZ() + random.nextDouble(), 0, 0.01, 0);
			}
		}
	}

	public static float ash(float partial) {
		return Mth.lerp(partial, ashBefore, ash);
	}

	public static float fury(float partial) {
		return Mth.lerp(partial, furyBefore, fury);
	}

	/** The fires of the scorched lands burn day and night. */
	public static float night(float partial) {
		return Mth.lerp(partial, nightBefore, night) * (1 - 0.6F * Atmosphere.inferno(partial));
	}

	/** How hard the ground trembles: a rumble that comes and goes. */
	static float tremor(Minecraft client) {
		if (fury < 0.05F || Atmosphere.strength(1) < 0.3F) {
			return 0;
		}
		return fury * 0.32F * Mth.clamp(Mth.sin(client.level.getGameTime() * 0.024F) * 2.4F - 1.2F, 0, 1);
	}
}
