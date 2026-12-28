package com.lostworld.item;

import com.lostworld.LostWorld;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Tells the client to open a page of the diary. */
public record PageNote(int page, Component way) implements CustomPacketPayload {
	public static final Type<PageNote> TYPE = new Type<>(LostWorld.id("page"));
	public static final StreamCodec<RegistryFriendlyByteBuf, PageNote> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, PageNote::page, ComponentSerialization.STREAM_CODEC, PageNote::way, PageNote::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
