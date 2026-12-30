package com.lostworld.world;

import com.lostworld.LostWorld;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** What goes on in the cavern a player is in: the event, and how many plant eaters and hunters are left, in percent. */
public record SeasonNote(int event, int prey, int hunters) implements CustomPacketPayload {
	public static final Type<SeasonNote> TYPE = new Type<>(LostWorld.id("season"));
	public static final StreamCodec<RegistryFriendlyByteBuf, SeasonNote> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, SeasonNote::event, ByteBufCodecs.VAR_INT, SeasonNote::prey,
		ByteBufCodecs.VAR_INT, SeasonNote::hunters, SeasonNote::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
