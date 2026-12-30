package com.lostworld.world;

import com.lostworld.LostWorld;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** To the client: the heart asks. To the server: the answer, whether to melt the ice. */
public record FateNote(BlockPos heart, boolean melt) implements CustomPacketPayload {
	public static final Type<FateNote> TYPE = new Type<>(LostWorld.id("fate"));
	public static final StreamCodec<RegistryFriendlyByteBuf, FateNote> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, FateNote::heart, ByteBufCodecs.BOOL, FateNote::melt, FateNote::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
