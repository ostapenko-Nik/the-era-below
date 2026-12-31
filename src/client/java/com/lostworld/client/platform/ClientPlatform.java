package com.lostworld.client.platform;

import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

import com.lostworld.LostWorld;
import com.mojang.blaze3d.vertex.PoseStack;

import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.DimensionRenderingRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/** Everything the client side asks of the loader, here Fabric. Each loader brings its own class of this name. */
public final class ClientPlatform {
	private ClientPlatform() {
	}

	/** Draws a piece of armour on whoever wears it. */
	public interface Armour {
		void render(PoseStack pose, MultiBufferSource buffers, ItemStack stack, LivingEntity entity, EquipmentSlot slot, int light, HumanoidModel<LivingEntity> wearer);
	}

	/** Draws an item that has no model of its own. */
	public interface ItemPainter {
		void render(ItemStack stack, ItemDisplayContext mode, PoseStack pose, MultiBufferSource buffers, int light, int overlay);
	}

	/** Draws into the world after its creatures. */
	public interface WorldPainter {
		void render(PoseStack pose, MultiBufferSource buffers, Camera camera, float partial);
	}

	public interface Hud {
		void render(GuiGraphics graphics, DeltaTracker delta);
	}

	public static void layer(ModelLayerLocation location, Supplier<LayerDefinition> layer) {
		EntityModelLayerRegistry.registerModelLayer(location, layer::get);
	}

	public static <T extends Entity> void renderer(EntityType<? extends T> type, EntityRendererProvider<T> renderer) {
		EntityRendererRegistry.register(type, renderer);
	}

	public static void blocks(RenderType type, Block... blocks) {
		BlockRenderLayerMap.INSTANCE.putBlocks(type, blocks);
	}

	public static void armour(Armour armour, Item... items) {
		ArmorRenderer.register(armour::render, items);
	}

	/** One more layer on every player. */
	public static void onPlayers(Function<PlayerRenderer, RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>>> layer) {
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof PlayerRenderer player) {
				helper.register(layer.apply(player));
			}
		});
	}

	public static void effects(ResourceLocation dimension, DimensionSpecialEffects effects) {
		DimensionRenderingRegistry.registerDimensionEffects(dimension, effects);
	}

	public static void item(Item item, ItemPainter painter) {
		BuiltinItemRendererRegistry.INSTANCE.register(item, painter::render);
	}

	/** Models that belong to no block and no item. */
	public static void models(ResourceLocation... models) {
		ModelLoadingPlugin.register(context -> context.addModels(models));
	}

	public static BakedModel model(ResourceLocation model) {
		return Minecraft.getInstance().getModelManager().getModel(model);
	}

	public static void afterReload(String name, Runnable then) {
		ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
			@Override
			public ResourceLocation getFabricId() {
				return LostWorld.id(name);
			}

			@Override
			public void onResourceManagerReload(ResourceManager manager) {
				then.run();
			}
		});
	}

	public static void afterEntities(WorldPainter painter) {
		WorldRenderEvents.AFTER_ENTITIES.register(context -> {
			if (context.consumers() != null && context.matrixStack() != null) {
				painter.render(context.matrixStack(), context.consumers(), context.camera(), context.tickCounter().getGameTimeDeltaPartialTick(true));
			}
		});
	}

	public static void hud(Hud hud) {
		HudRenderCallback.EVENT.register(hud::render);
	}

	public static void eachTick(Consumer<Minecraft> then) {
		ClientTickEvents.END_CLIENT_TICK.register(then::accept);
	}

	public static void eachWorldTick(Consumer<ClientLevel> then) {
		ClientTickEvents.END_WORLD_TICK.register(then::accept);
	}

	public static void left(Runnable then) {
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> then.run());
	}

	public static <T extends CustomPacketPayload> void hear(CustomPacketPayload.Type<T> type, Consumer<T> then) {
		ClientPlayNetworking.registerGlobalReceiver(type, (note, context) -> then.accept(note));
	}

	public static void send(CustomPacketPayload note) {
		ClientPlayNetworking.send(note);
	}
}
