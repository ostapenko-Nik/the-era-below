package com.lostworld.client;

import com.lostworld.Sounds;
import com.lostworld.entity.Boss;

import net.minecraft.client.Minecraft;
import net.minecraft.sounds.Music;

/** Drums for as long as one of the great beasts is after somebody near. */
public final class BossMusic {
	private static final Music DRUMS = new Music(Sounds.MUSIC_BOSS, 0, 0, true);
	private static int left;

	private BossMusic() {
	}

	/** Null when nothing is going on. Asked once a tick. */
	public static Music now(Minecraft client) {
		if (client.level == null || client.player == null) {
			left = 0;
			return null;
		}
		if (client.player.tickCount % 20 == 0) {
			boolean fight = !client.level.getEntitiesOfClass(Boss.class, client.player.getBoundingBox().inflate(56), boss -> boss.isAlive() && boss.getHealth() < boss.getMaxHealth()).isEmpty();
			left = fight ? 160 : Math.max(0, left - 20);
		}
		return left > 0 ? DRUMS : null;
	}
}
