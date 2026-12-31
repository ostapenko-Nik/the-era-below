package com.lostworld.platform;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

import com.mojang.brigadier.CommandDispatcher;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.loader.api.FabricLoader;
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

/** Everything the mod asks of the loader it runs on, here Fabric. Each loader brings its own class of this name. */
public final class Platform {
	private Platform() {
	}

	/** Lets something hurt or not. */
	public interface Shield {
		boolean allows(LivingEntity entity, DamageSource source, float amount);
	}

	public static boolean loaded(String mod) {
		return FabricLoader.getInstance().isModLoaded(mod);
	}

	public static <T extends Entity> EntityType<T> build(EntityType.Builder<T> builder, ResourceLocation id) {
		return builder.build();
	}

	public static void attributes(EntityType<? extends LivingEntity> type, AttributeSupplier.Builder stats) {
		FabricDefaultAttributeRegistry.register(type, stats);
	}

	public static CreativeModeTab.Builder tab() {
		return FabricItemGroup.builder();
	}

	public static GameRules.Key<GameRules.BooleanValue> rule(String name, GameRules.Category category, boolean normally) {
		return GameRuleRegistry.register(name, category, GameRuleFactory.createBooleanRule(normally));
	}

	// ---- notes over the net ------------------------------------------------------------------------------------

	/** A note from the server; what the client does with it is said there. */
	public static <T extends CustomPacketPayload> void toClient(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec) {
		PayloadTypeRegistry.playS2C().register(type, codec);
	}

	public static <T extends CustomPacketPayload> void toServer(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec, BiConsumer<T, ServerPlayer> then) {
		PayloadTypeRegistry.playC2S().register(type, codec);
		ServerPlayNetworking.registerGlobalReceiver(type, (note, context) -> then.accept(note, context.player()));
	}

	public static void send(ServerPlayer player, CustomPacketPayload note) {
		ServerPlayNetworking.send(player, note);
	}

	// ---- what happens on the server ----------------------------------------------------------------------------

	public static void eachTick(Consumer<MinecraftServer> then) {
		ServerTickEvents.END_SERVER_TICK.register(then::accept);
	}

	public static void starting(Consumer<MinecraftServer> then) {
		ServerLifecycleEvents.SERVER_STARTING.register(then::accept);
	}

	public static void stopped(Consumer<MinecraftServer> then) {
		ServerLifecycleEvents.SERVER_STOPPED.register(then::accept);
	}

	public static void shield(Shield shield) {
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(shield::allows);
	}

	public static void afterDeath(BiConsumer<LivingEntity, DamageSource> then) {
		ServerLivingEntityEvents.AFTER_DEATH.register(then::accept);
	}

	public static void commands(Consumer<CommandDispatcher<CommandSourceStack>> then) {
		CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> then.accept(dispatcher));
	}
}
