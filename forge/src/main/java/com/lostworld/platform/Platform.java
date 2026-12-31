package com.lostworld.platform;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import com.lostworld.LostWorld;
import com.mojang.brigadier.CommandDispatcher;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.LoadingModList;
import net.minecraftforge.network.Channel;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.payload.PayloadFlow;

/** Everything the mod asks of the loader it runs on, here Forge. Each loader brings its own class of this name. */
public final class Platform {
	private static final Map<EntityType<? extends LivingEntity>, AttributeSupplier.Builder> STATS = new HashMap<>();
	private static final Map<CustomPacketPayload.Type<?>, Note<?>> NOTES = new LinkedHashMap<>();
	/** What the client does with a note from the server; empty on a dedicated server. */
	public static final Map<CustomPacketPayload.Type<?>, Consumer<CustomPacketPayload>> HEARD = new HashMap<>();

	private static Channel<CustomPacketPayload> channel;

	private Platform() {
	}

	/** Lets something hurt or not. */
	public interface Shield {
		boolean allows(LivingEntity entity, DamageSource source, float amount);
	}

	static void attach(IEventBus bus) {
		listen(bus, EntityAttributeCreationEvent.class, event -> STATS.forEach((type, stats) -> event.put(type, stats.build())));
	}

	public static <E extends Event> void listen(IEventBus bus, Class<E> kind, Consumer<E> then) {
		bus.addListener(EventPriority.NORMAL, false, kind, then);
	}

	/** Opens the way for the notes once all of them are known. */
	static void openChannel() {
		PayloadFlow<RegistryFriendlyByteBuf, CustomPacketPayload> way = ChannelBuilder.named(LostWorld.id("notes")).networkProtocolVersion(1).payloadChannel().play().bidirectional();
		for (Note<?> note : NOTES.values()) {
			way = note.enter(way);
		}
		channel = way.build();
	}

	public static boolean loaded(String mod) {
		return ModList.get() != null ? ModList.get().isLoaded(mod) : LoadingModList.get().getModFileById(mod) != null;
	}

	public static <T extends Entity> EntityType<T> build(EntityType.Builder<T> builder, ResourceLocation id) {
		return builder.build(id.toString());
	}

	public static void attributes(EntityType<? extends LivingEntity> type, AttributeSupplier.Builder stats) {
		STATS.put(type, stats);
	}

	public static CreativeModeTab.Builder tab() {
		return CreativeModeTab.builder();
	}

	public static GameRules.Key<GameRules.BooleanValue> rule(String name, GameRules.Category category, boolean normally) {
		return GameRules.register(name, category, GameRules.BooleanValue.create(normally));
	}

	// ---- notes over the net ------------------------------------------------------------------------------------

	/** A note from the server; what the client does with it is said there. */
	public static <T extends CustomPacketPayload> void toClient(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec) {
		note(type, codec).toClient = true;
	}

	@SuppressWarnings("unchecked")
	private static <T extends CustomPacketPayload> Note<T> note(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec) {
		return (Note<T>) NOTES.computeIfAbsent(type, one -> new Note<>(type, codec));
	}

	/** One kind of note. A kind that goes both ways has to be entered once with both ends. */
	private static final class Note<T extends CustomPacketPayload> {
		private final CustomPacketPayload.Type<T> type;
		private final StreamCodec<? super RegistryFriendlyByteBuf, T> codec;
		private boolean toClient;
		private BiConsumer<T, ServerPlayer> onServer;

		private Note(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec) {
			this.type = type;
			this.codec = codec;
		}

		@SuppressWarnings("unchecked")
		private PayloadFlow<RegistryFriendlyByteBuf, CustomPacketPayload> enter(PayloadFlow<RegistryFriendlyByteBuf, CustomPacketPayload> way) {
			return way.addMain(type, (StreamCodec<RegistryFriendlyByteBuf, T>) codec, (note, context) -> {
				ServerPlayer player = context.getSender();
				if (player == null) {
					if (toClient) {
						hear(note);
					}
				} else if (onServer != null) {
					onServer.accept(note, player);
				}
			});
		}
	}

	/** Sends a note of the client to the server. */
	public static void toServer(CustomPacketPayload note) {
		channel.send(note, PacketDistributor.SERVER.noArg());
	}

	private static void hear(CustomPacketPayload note) {
		Consumer<CustomPacketPayload> then = HEARD.get(note.type());
		if (then != null) {
			then.accept(note);
		}
	}

	public static <T extends CustomPacketPayload> void toServer(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec, BiConsumer<T, ServerPlayer> then) {
		note(type, codec).onServer = then;
	}

	public static void send(ServerPlayer player, CustomPacketPayload note) {
		channel.send(note, PacketDistributor.PLAYER.with(player));
	}

	// ---- what happens on the server ----------------------------------------------------------------------------

	public static void eachTick(Consumer<MinecraftServer> then) {
		listen(MinecraftForge.EVENT_BUS, TickEvent.ServerTickEvent.Post.class, event -> then.accept(event.getServer()));
	}

	public static void starting(Consumer<MinecraftServer> then) {
		listen(MinecraftForge.EVENT_BUS, ServerAboutToStartEvent.class, event -> then.accept(event.getServer()));
	}

	public static void stopped(Consumer<MinecraftServer> then) {
		listen(MinecraftForge.EVENT_BUS, ServerStoppedEvent.class, event -> then.accept(event.getServer()));
	}

	public static void shield(Shield shield) {
		listen(MinecraftForge.EVENT_BUS, LivingAttackEvent.class, event -> {
			if (!event.getEntity().level().isClientSide && !shield.allows(event.getEntity(), event.getSource(), event.getAmount())) {
				event.setCanceled(true);
			}
		});
	}

	public static void afterDeath(BiConsumer<LivingEntity, DamageSource> then) {
		MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingDeathEvent.class, event -> {
			if (!event.getEntity().level().isClientSide) {
				then.accept(event.getEntity(), event.getSource());
			}
		});
	}

	public static void commands(Consumer<CommandDispatcher<CommandSourceStack>> then) {
		listen(MinecraftForge.EVENT_BUS, RegisterCommandsEvent.class, event -> then.accept(event.getDispatcher()));
	}
}
