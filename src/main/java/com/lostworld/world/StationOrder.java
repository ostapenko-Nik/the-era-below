package com.lostworld.world;

import com.lostworld.LostWorld;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** A button pressed at the board (settler -1) or in front of one of the settlers. */
public record StationOrder(BlockPos board, int settler, int action) implements CustomPacketPayload {
	public static final int GIVE = 0;
	public static final int CLAIM = 1;
	public static final int TRADE = 2;
	public static final int SWAP = 3;
	public static final Type<StationOrder> TYPE = new Type<>(LostWorld.id("station_order"));
	public static final StreamCodec<RegistryFriendlyByteBuf, StationOrder> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, StationOrder::board, ByteBufCodecs.VAR_INT, StationOrder::settler, ByteBufCodecs.VAR_INT, StationOrder::action, StationOrder::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
