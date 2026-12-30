package com.lostworld.client;

import com.lostworld.LostWorld;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LightLayer;

/** How strongly the cavern's own light and haze apply to the camera, eased so that the entrance fades rather than snaps. */
public final class Atmosphere {
	public static final float FOG_RED = 0.53F;
	public static final float FOG_GREEN = 0.60F;
	public static final float FOG_BLUE = 0.50F;
	private static float previous;
	private static float current;
	private static float previousDepth;
	private static float depth;
	private static float previousHeat;
	private static float heat;
	private static float previousSea;
	private static float sea;
	private static float previousThicket;
	private static float thicket;
	private static float previousGrave;
	private static float grave;
	private static float previousReef;
	private static float reef;
	private static float previousTrench;
	private static float trench;
	private static float previousStorm;
	private static float storm;
	private static float previousFrost;
	private static float frost;
	private static float previousCoal;
	private static float coal;
	private static float previousEra;
	private static float era;

	private Atmosphere() {
	}

	static void tick(Minecraft client) {
		previous = current;
		previousDepth = depth;
		previousHeat = heat;
		previousSea = sea;
		previousThicket = thicket;
		previousGrave = grave;
		previousReef = reef;
		previousTrench = trench;
		previousStorm = storm;
		previousFrost = frost;
		previousCoal = coal;
		previousEra = era;
		if (client.level == null || client.player == null) {
			previous = current = previousDepth = depth = previousHeat = heat = 0;
			previousSea = sea = previousThicket = thicket = previousGrave = grave = previousReef = reef = previousTrench = trench = previousStorm = storm = 0;
			previousFrost = frost = previousCoal = coal = previousEra = era = 0;
			return;
		}
		BlockPos pos = client.gameRenderer.getMainCamera().getBlockPosition();
		boolean here = client.level.getBiome(pos).is(LostWorld.CAVERN);
		boolean burnt = here && client.level.getBiome(pos).is(LostWorld.SCORCHED_LANDS);
		// Daylight coming down the entrance shaft pushes the haze back; on top of the glacier there is none.
		float target = here ? 1F - Mth.clamp(client.level.getBrightness(LightLayer.SKY, pos) / 10F, 0F, 1F) : 0F;
		current = Mth.approach(current, target, 0.04F);
		// The chasm floor is the only dry place this deep.
		depth = Mth.approach(depth, here ? Mth.clamp((-41F - pos.getY()) / 8F, 0F, 1F) : 0F, 0.02F);
		heat = Mth.approach(heat, burnt ? 1F : 0F, 0.012F);
		boolean below = client.level.dimension() == LostWorld.SEA_LEVEL;
		// Whoever arrives has been under water a moment ago: no fading in.
		sea = below ? 1 : 0;
		if (!below) {
			previousSea = 0;
		}
		boolean eras = client.level.dimension() == com.lostworld.Eras.LEVEL;
		era = eras ? 1 : 0;
		if (!eras) {
			previousEra = 0;
		}
		frost = Mth.approach(frost, eras && client.level.getBiome(pos).is(com.lostworld.Eras.STEPPE) ? 1F : 0F, 0.025F);
		coal = Mth.approach(coal, eras && client.level.getBiome(pos).is(com.lostworld.Eras.COAL_FOREST) ? 1F : 0F, 0.025F);
		thicket = Mth.approach(thicket, below && client.level.getBiome(pos).is(LostWorld.SPORE_THICKET) ? 1F : 0F, 0.02F);
		grave = Mth.approach(grave, below && client.level.getBiome(pos).is(LostWorld.GIANTS_GRAVEYARD) ? 1F : 0F, 0.02F);
		reef = Mth.approach(reef, below && client.level.getBiome(pos).is(LostWorld.SHINING_REEF) ? 1F : 0F, 0.02F);
		// The dark thickens on the way down; the shell helmet looks through most of it.
		float down = below && client.level.getBiome(pos).is(LostWorld.ABYSS) ? Mth.clamp((com.lostworld.world.SeaShape.LEVEL - 20F - pos.getY()) / 34F, 0F, 1F) : 0F;
		boolean seeing = client.player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).is(com.lostworld.item.ArmorSets.SHELLGUARD.items[0]);
		trench = Mth.approach(trench, down * (seeing ? 0.45F : 1F), 0.02F);
		boolean ash = heat > 0 && !client.level.getEntitiesOfClass(com.lostworld.entity.Ashfang.class, client.player.getBoundingBox().inflate(60), com.lostworld.entity.Ashfang::hidden).isEmpty();
		storm = Mth.approach(storm, ash ? 1F : 0F, ash ? 0.025F : 0.12F);
		if (storm > 0.2F && !client.isPaused()) {
			ashes(client, pos);
		}
		if (below && !client.isPaused()) {
			motes(client, pos);
		}
		if (heat > 0.3F && !client.isPaused()) {
			embers(client, pos);
		}
	}

	/** Ash driven sideways, thick enough to lose sight of the ring. */
	private static void ashes(Minecraft client, BlockPos pos) {
		RandomSource random = client.level.random;
		for (int i = 0; i < 26 * storm; i++) {
			double x = pos.getX() + (random.nextDouble() - 0.5) * 26;
			double y = pos.getY() + (random.nextDouble() - 0.3) * 12;
			double z = pos.getZ() + (random.nextDouble() - 0.5) * 26;
			client.level.addParticle(i % 6 == 0 ? ParticleTypes.LARGE_SMOKE : i % 2 == 0 ? ParticleTypes.ASH : ParticleTypes.WHITE_ASH, x, y, z, 0.35, 0.01, 0.12);
		}
	}

	/** Spores in the thicket, dust over the bones. */
	private static void motes(Minecraft client, BlockPos pos) {
		RandomSource random = client.level.random;
		for (int i = 0; i < 1 + 7 * thicket + 3 * grave; i++) {
			double x = pos.getX() + (random.nextDouble() - 0.5) * 36;
			double y = pos.getY() + (random.nextDouble() - 0.4) * 18;
			double z = pos.getZ() + (random.nextDouble() - 0.5) * 36;
			if (client.level.getBlockState(BlockPos.containing(x, y, z)).isAir()) {
				client.level.addParticle(thicket > 0.5F ? (i % 3 == 0 ? ParticleTypes.GLOW : ParticleTypes.WARPED_SPORE) : ParticleTypes.WHITE_ASH, x, y, z, 0, 0, 0);
			}
		}
	}

	/** Ash falls and sparks rise all over the scorched lands. */
	private static void embers(Minecraft client, BlockPos pos) {
		RandomSource random = client.level.random;
		for (int i = 0; i < 9 * heat; i++) {
			double x = pos.getX() + (random.nextDouble() - 0.5) * 44;
			double y = pos.getY() + (random.nextDouble() - 0.4) * 22;
			double z = pos.getZ() + (random.nextDouble() - 0.5) * 44;
			if (!client.level.getBlockState(BlockPos.containing(x, y, z)).isAir()) {
				continue;
			}
			if (i % 9 == 0) {
				client.level.addParticle(ParticleTypes.SMALL_FLAME, x, y, z, (random.nextDouble() - 0.5) * 0.04, 0.05 + random.nextDouble() * 0.05, (random.nextDouble() - 0.5) * 0.04);
			} else {
				client.level.addParticle(i % 3 == 0 ? ParticleTypes.WHITE_ASH : ParticleTypes.ASH, x, y, z, 0, 0, 0);
			}
		}
	}

	/** Whether a boss bar is likely on screen. */
	static boolean bossNear(Minecraft client) {
		return !client.level.getEntitiesOfClass(com.lostworld.entity.Boss.class, client.player.getBoundingBox().inflate(52), boss -> boss.distanceTo(client.player) < 51).isEmpty();
	}

	/** 1 anywhere in the land below the eras. */
	public static float era(float partialTick) {
		return Mth.lerp(partialTick, previousEra, era);
	}

	/** 1 in a hall of the age of ice, 0 in the tunnels. */
	public static float frost(float partialTick) {
		return Mth.lerp(partialTick, previousFrost, frost);
	}

	/** 1 in a hall of the age of coal, 0 in the tunnels. */
	public static float coal(float partialTick) {
		return Mth.lerp(partialTick, previousCoal, coal);
	}

	/** 1 in the hushed sea. */
	public static float sea(float partialTick) {
		return Mth.lerp(partialTick, previousSea, sea);
	}

	public static float thicket(float partialTick) {
		return Mth.lerp(partialTick, previousThicket, thicket);
	}

	public static float graveyard(float partialTick) {
		return Mth.lerp(partialTick, previousGrave, grave);
	}

	public static float reef(float partialTick) {
		return Mth.lerp(partialTick, previousReef, reef);
	}

	/** 1 at the bottom of the Abyss. */
	public static float trench(float partialTick) {
		return Mth.lerp(partialTick, previousTrench, trench);
	}

	/** Neither under water nor blinded: then the game's own fog is the one to see. */
	public static boolean clear(net.minecraft.client.Camera camera) {
		return camera.getFluidInCamera() == net.minecraft.world.level.material.FogType.NONE && !(camera.getEntity() instanceof net.minecraft.world.entity.LivingEntity living
			&& (living.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS) || living.hasEffect(net.minecraft.world.effect.MobEffects.DARKNESS)));
	}

	public static float haze(net.minecraft.client.Camera camera, float partialTick) {
		return clear(camera) ? strength(partialTick) : 0;
	}

	/** 1 in the thick of Ashfang's ash storm. */
	public static float storm(float partialTick) {
		return Mth.lerp(partialTick, previousStorm, storm);
	}

	/** 0 elsewhere, 1 in the scorched lands. */
	public static float inferno(float partialTick) {
		return Mth.lerp(partialTick, previousHeat, heat);
	}

	/** 0 in the jungle, 1 on the floor of the chasm. */
	public static float abyss(float partialTick) {
		return Mth.lerp(partialTick, previousDepth, depth);
	}

	public static float strength(float partialTick) {
		return Mth.lerp(partialTick, previous, current);
	}
}
