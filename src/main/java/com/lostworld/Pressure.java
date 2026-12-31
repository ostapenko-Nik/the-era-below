package com.lostworld;

import java.util.List;

import com.lostworld.world.SeaShape;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** The weight of the water in the Abyss. Shell armour carries a quarter of it for each piece. */
public final class Pressure {
	private static final ResourceKey<DamageType> CRUSHED = ResourceKey.create(Registries.DAMAGE_TYPE, LostWorld.id("pressure"));
	/** Blocks under the surface where it begins, and where it is at its worst. */
	private static final int BEGINS = 52;
	private static final int WORST = 86;

	private Pressure() {
	}

	/** 0 where nothing presses, 1 at the bottom of the Abyss. */
	public static float at(Player player) {
		if (player.level().dimension() == Deep.LEVEL) {
			// Easy under the domes, worse the further down.
			return player.getVehicle() instanceof com.lostworld.entity.Bathyscaphe || !player.isUnderWater() ? 0 : (float) Math.clamp((com.lostworld.world.DeepShape.LEVEL - player.getEyeY() - 24) / 46, 0.0, 1.0);
		}
		if (player.level().dimension() != LostWorld.SEA_LEVEL || player.getVehicle() instanceof com.lostworld.entity.Bathyscaphe || !player.isUnderWater() || !player.level().getBiome(player.blockPosition()).is(LostWorld.ABYSS)) {
			return 0;
		}
		return (float) Math.clamp((SeaShape.LEVEL - player.getEyeY() - BEGINS) / (WORST - BEGINS), 0.0, 1.0);
	}

	/** Called every two seconds. */
	static void tick(List<ServerPlayer> players) {
		for (ServerPlayer player : players) {
			float weight = at(player);
			if (weight <= 0 || player.isCreative() || player.isSpectator() || player.hasEffect(LostWorld.DEEP_CALM)) {
				continue;
			}
			int pieces = 0;
			for (ItemStack worn : player.getArmorSlots()) {
				pieces += worn.is(LostWorld.WITHSTANDS_PRESSURE) ? 1 : 0;
			}
			if (pieces == 4) {
				continue;
			}
			player.hurt(new DamageSource(player.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(CRUSHED)), (1.5F + 3 * weight) * (1 - pieces / 4F));
			player.displayClientMessage(Component.translatable("gui.lostworld.pressure"), true);
			if (player.tickCount % 200 < 40) {
				player.playNotifySound(Sounds.PRESSURE, SoundSource.AMBIENT, 1, 1);
			}
		}
	}
}
