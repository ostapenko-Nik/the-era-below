package com.lostworld.world;

import com.lostworld.LostWorld;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** How the station stands, or what one of its people has to say. Opens the screen, or renews what it shows. */
public record StationNote(CompoundTag data) implements CustomPacketPayload {
	public static final Type<StationNote> TYPE = new Type<>(LostWorld.id("station"));
	public static final StreamCodec<RegistryFriendlyByteBuf, StationNote> CODEC = StreamCodec.composite(ByteBufCodecs.TRUSTED_COMPOUND_TAG, StationNote::data, StationNote::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
