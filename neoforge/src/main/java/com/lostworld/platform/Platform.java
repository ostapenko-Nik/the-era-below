package com.lostworld.platform;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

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
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Everything the mod asks of the loader it runs on, here NeoForge. Each loader brings its own class of this name. */
public final class Platform {
	private static final Map<EntityType<? extends LivingEntity>, AttributeSupplier.Builder> STATS = new HashMap<>();
	private static final Map<CustomPacketPayload.Type<?>, Note<?>> NOTES = new LinkedHashMap<>();
	/** What the client does with a note from the server; empty on a dedicated server. */
	public static final Map<CustomPacketPayload.Type<?>, Consumer<CustomPacketPayload>> HEARD = new HashMap<>();

	private Platform() {
	}

	/** Lets something hurt or not. */
	public interface Shield {
		boolean allows(LivingEntity entity, DamageSource source, float amount);
	}

	static void attach(IEventBus bus) {
		bus.addListener((EntityAttributeCreationEvent event) -> STATS.forEach((type, stats) -> event.put(type, stats.build())));
		bus.addListener((RegisterPayloadHandlersEvent event) -> {
			PayloadRegistrar registrar = event.registrar("1");
			NOTES.values().forEach(note -> note.enter(registrar));
		});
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

		private void enter(PayloadRegistrar registrar) {
			if (onServer == null) {
				registrar.playToClient(type, codec, (note, context) -> hear(note));
			} else if (!toClient) {
				registrar.playToServer(type, codec, (note, context) -> onServer.accept(note, (ServerPlayer) context.player()));
			} else {
				registrar.playBidirectional(type, codec, (note, context) -> {
					if (context.player() instanceof ServerPlayer player) {
						onServer.accept(note, player);
					} else {
						hear(note);
					}
				});
			}
		}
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
		PacketDistributor.sendToPlayer(player, note);
	}

	// ---- what happens on the server ----------------------------------------------------------------------------

	public static void eachTick(Consumer<MinecraftServer> then) {
		NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> then.accept(event.getServer()));
	}

	public static void starting(Consumer<MinecraftServer> then) {
		NeoForge.EVENT_BUS.addListener((ServerAboutToStartEvent event) -> then.accept(event.getServer()));
	}

	public static void stopped(Consumer<MinecraftServer> then) {
		NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> then.accept(event.getServer()));
	}

	public static void shield(Shield shield) {
		NeoForge.EVENT_BUS.addListener((LivingIncomingDamageEvent event) -> {
			if (!event.getEntity().level().isClientSide && !shield.allows(event.getEntity(), event.getSource(), event.getAmount())) {
				event.setCanceled(true);
			}
		});
	}

	public static void afterDeath(BiConsumer<LivingEntity, DamageSource> then) {
		NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (LivingDeathEvent event) -> {
			if (!event.getEntity().level().isClientSide) {
				then.accept(event.getEntity(), event.getSource());
			}
		});
	}

	public static void commands(Consumer<CommandDispatcher<CommandSourceStack>> then) {
		NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> then.accept(event.getDispatcher()));
	}
}
