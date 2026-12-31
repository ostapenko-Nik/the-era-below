package com.lostworld.client;

import com.lostworld.Sky;
import com.lostworld.client.platform.ClientPlatform;
import com.lostworld.entity.Dinosaur;
import com.lostworld.entity.PetOrder;

import net.minecraft.client.Minecraft;

/** Who the left button belongs to. */
public final class Saddle {
	private Saddle() {
	}

	/** Whether the player steers a beast and holds nothing that is made for the saddle. */
	public static boolean owns() {
		var player = Minecraft.getInstance().player;
		return player != null && player.getVehicle() instanceof Dinosaur mount && mount.getControllingPassenger() == player && !player.getMainHandItem().is(Sky.STORM_LANCE);
	}

	public static void strike() {
		ClientPlatform.send(new PetOrder(Minecraft.getInstance().player.getVehicle().getId(), PetOrder.STRIKE));
	}
}
