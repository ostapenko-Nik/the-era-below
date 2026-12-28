package com.lostworld.client;

import com.lostworld.LostWorld;
import com.lostworld.client.mixin.ClientAdvancementsAccessor;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;

/** What the player has studied so far, read from the progress of the naturalist advancement. */
final class Journal {
	private Journal() {
	}

	private static AdvancementProgress progress() {
		ClientPacketListener connection = Minecraft.getInstance().getConnection();
		AdvancementHolder holder = connection == null ? null : connection.getAdvancements().get(LostWorld.id("naturalist"));
		return holder == null ? null : ((ClientAdvancementsAccessor) connection.getAdvancements()).lostworld$progress().get(holder);
	}

	static boolean known(String species) {
		AdvancementProgress progress = progress();
		return progress != null && progress.getCriterion(species) != null && progress.getCriterion(species).isDone();
	}

	static int count() {
		AdvancementProgress progress = progress();
		int count = 0;
		if (progress != null) {
			for (String ignored : progress.getCompletedCriteria()) {
				count++;
			}
		}
		return count;
	}

	static int total() {
		AdvancementProgress progress = progress();
		int count = count();
		if (progress != null) {
			for (String ignored : progress.getRemainingCriteria()) {
				count++;
			}
		}
		return count;
	}
}
