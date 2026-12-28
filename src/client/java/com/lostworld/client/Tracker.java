package com.lostworld.client;

import com.lostworld.LostWorld;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

/** Points the way to the place picked on the map: an arrow and the distance at the top of the screen. */
public final class Tracker {
	private static final double ARRIVED = 26;
	/** The way down to the sea is narrow and lies under water. */
	private static final double AT_THE_SINKHOLE = 9;
	private static String place;
	private static double x;
	private static double z;
	private static ResourceKey<Level> dimension = Level.OVERWORLD;

	private Tracker() {
	}

	public static void toggle(String id, double tx, double tz, ResourceKey<Level> where) {
		place = follows(id, tx, tz) ? null : id;
		dimension = where;
		x = tx;
		z = tz;
	}

	public static boolean follows(String id, double tx, double tz) {
		return id.equals(place) && x == tx && z == tz;
	}

	public static void clear() {
		place = null;
	}

	public static ResourceLocation sprite(String id) {
		return LostWorld.id("textures/map/decorations/" + id + ".png");
	}

	public static void tick(Minecraft client) {
		if (place != null && client.player != null && client.level.dimension() == dimension && Math.hypot(client.player.getX() - x, client.player.getZ() - z) < (place.equals("sinkhole") || place.equals("sea_spring") ? AT_THE_SINKHOLE : ARRIVED)) {
			client.player.displayClientMessage(Component.translatable("item.lostworld.cavern_map.arrived", Component.translatable("landmark.lostworld." + place)), true);
			client.player.playSound(SoundEvents.PLAYER_LEVELUP, 0.6F, 1.2F);
			place = null;
		}
	}

	public static void render(GuiGraphics g, DeltaTracker delta) {
		Minecraft client = Minecraft.getInstance();
		if (place == null || client.player == null || client.options.hideGui || client.level.dimension() != dimension) {
			return;
		}
		float partial = delta.getGameTimeDeltaPartialTick(true);
		double dx = x - client.player.getX();
		double dz = z - client.player.getZ();
		double turn = Math.toRadians(Mth.wrapDegrees(Math.toDegrees(Math.atan2(dz, dx)) - 90 - client.player.getViewYRot(partial)));
		Component label = Component.translatable("item.lostworld.cavern_map.distance", Component.translatable("landmark.lostworld." + place), (int) Math.hypot(dx, dz));
		int wide = client.font.width(label) + 44;
		int left = (g.guiWidth() - wide) / 2;
		// Boss bars live in the same place; step below them.
		int top = Atmosphere.bossNear(client) ? 34 : 6;
		g.fill(left, top, left + wide, top + 18, 0x90140E0A);
		g.fill(left, top + 17, left + wide, top + 18, 0xFFD8843A);
		g.blit(sprite(place), left + 5, top + 5, 0, 0, 8, 8, 8, 8);
		g.drawString(client.font, label, left + 18, top + 5, 0xFFF3E6C8);
		g.pose().pushPose();
		g.pose().translate(left + wide - 12, top + 8.5, 0);
		g.pose().mulPose(com.mojang.math.Axis.ZP.rotation((float) turn));
		// An arrow head drawn row by row, pointing up.
		for (int i = 0; i < 6; i++) {
			g.fill(-(i + 1) / 2 - 1, i - 5, (i + 1) / 2 + 1, i - 4, 0xFFFFB347);
		}
		g.fill(-1, 1, 1, 6, 0xFFFFB347);
		g.pose().popPose();
	}
}
