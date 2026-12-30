package com.lostworld;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.lostworld.entity.Dinosaur;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/** The field journal: whoever carries the guide book and watches a beast for two seconds has studied it. Kept as the criteria of one advancement. */
public final class Naturalist {
	private static final double SIGHT = 48;
	private static final int LOOKS = 4;

	private record Watch(int animal, int looks) {
	}

	private static final Map<UUID, Watch> WATCHING = new HashMap<>();

	private Naturalist() {
	}

	/** Called twice a second. */
	static void tick(List<ServerPlayer> players) {
		for (ServerPlayer player : players) {
			if (player.isSpectator() || !player.getInventory().contains(stack -> stack.is(LostWorld.GUIDE_BOOK))) {
				continue;
			}
			Dinosaur seen = watched(player);
			if (seen == null) {
				WATCHING.remove(player.getUUID());
				continue;
			}
			Watch before = WATCHING.get(player.getUUID());
			int looks = before != null && before.animal == seen.getId() ? before.looks + 1 : 1;
			WATCHING.put(player.getUUID(), new Watch(seen.getId(), looks));
			if (looks == LOOKS) {
				com.lostworld.world.Station.watched(player, seen);
			}
			if (looks == LOOKS && award(player, "naturalist", BuiltInRegistries.ENTITY_TYPE.getKey(seen.getType()).getPath())) {
				player.displayClientMessage(Component.translatable("entity.lostworld.studied", seen.getType().getDescription()), true);
				player.playNotifySound(SoundEvents.BOOK_PAGE_TURN, player.getSoundSource(), 1, 1);
			}
		}
	}

	static void forget() {
		WATCHING.clear();
	}

	private static Dinosaur watched(ServerPlayer player) {
		Vec3 eye = player.getEyePosition();
		Vec3 end = eye.add(player.getLookAngle().scale(SIGHT));
		Dinosaur best = null;
		double nearest = SIGHT * SIGHT;
		for (Dinosaur one : player.level().getEntitiesOfClass(Dinosaur.class, player.getBoundingBox().inflate(SIGHT), Dinosaur::isAlive)) {
			var hit = one.getBoundingBox().inflate(0.6).clip(eye, end);
			double distance = one.getBoundingBox().contains(eye) ? 0 : hit.isPresent() ? hit.get().distanceToSqr(eye) : 1e9;
			if (distance < nearest && player.hasLineOfSight(one)) {
				nearest = distance;
				best = one;
			}
		}
		return best;
	}

	/** True if this was new to the player. */
	public static boolean award(ServerPlayer player, String advancement, String criterion) {
		AdvancementHolder holder = player.server.getAdvancements().get(LostWorld.id(advancement));
		return holder != null && holder.value().criteria().containsKey(criterion) && player.getAdvancements().award(holder, criterion);
	}
}
