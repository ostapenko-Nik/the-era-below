package com.lostworld.entity;

import com.lostworld.LostWorld;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/** What an owner tells an animal from the pet screen or from its back. Everything is checked again on the server. */
public record PetOrder(int animal, int order) implements CustomPacketPayload {
	public static final int STAY = 0;
	public static final int BAGS = 1;
	public static final int STRIP = 2;
	public static final int STRIKE = 3;
	public static final Type<PetOrder> TYPE = new Type<>(LostWorld.id("pet_order"));
	public static final StreamCodec<RegistryFriendlyByteBuf, PetOrder> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, PetOrder::animal, ByteBufCodecs.VAR_INT, PetOrder::order, PetOrder::new);

	@Override
	public Type<PetOrder> type() {
		return TYPE;
	}

	public void carryOut(ServerPlayer player) {
		if (player.serverLevel().getEntity(animal) instanceof Dinosaur dino && dino.isAlive() && player.isAlive() && !player.isSpectator()
			&& player.getUUID().equals(dino.ownerId()) && dino.distanceTo(player) < 12 + dino.getBbWidth()) {
			dino.bond().obey(player, order);
		}
	}
}
