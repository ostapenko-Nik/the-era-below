package com.lostworld.client.platform;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

import com.lostworld.LostWorld;
import com.lostworld.platform.Platform;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.Lifecycle;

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
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.IEventBus;

/** Everything the client side asks of the loader, here Forge. Each loader brings its own class of this name. */
public final class ClientPlatform {
	/** Who draws which piece of armour. */
	public static final Map<Item, Armour> ARMOUR = new HashMap<>();
	/** Who draws which item without a model. */
	public static final Map<Item, ItemPainter> PAINTERS = new HashMap<>();
	public static final List<Hud> HUDS = new ArrayList<>();
	/** What is asked for before the events come that allow it. */
	private static final Map<Class<? extends Event>, List<Consumer<Event>>> LATER = new HashMap<>();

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

	public static void attach(IEventBus bus) {
		answer(bus, EntityRenderersEvent.RegisterLayerDefinitions.class);
		answer(bus, EntityRenderersEvent.RegisterRenderers.class);
		answer(bus, EntityRenderersEvent.AddLayers.class);
		answer(bus, RegisterDimensionSpecialEffectsEvent.class);
		answer(bus, RegisterClientReloadListenersEvent.class);
		answer(bus, ModelEvent.RegisterAdditional.class);
	}

	private static <E extends Event> void answer(IEventBus bus, Class<E> kind) {
		Platform.listen(bus, kind, event -> LATER.getOrDefault(kind, List.of()).forEach(one -> one.accept(event)));
	}

	private static <E extends Event> void later(Class<E> kind, Consumer<E> then) {
		LATER.computeIfAbsent(kind, one -> new ArrayList<>()).add(event -> then.accept(kind.cast(event)));
	}

	public static void layer(ModelLayerLocation location, Supplier<LayerDefinition> layer) {
		later(EntityRenderersEvent.RegisterLayerDefinitions.class, event -> event.registerLayerDefinition(location, layer));
	}

	public static <T extends Entity> void renderer(EntityType<? extends T> type, EntityRendererProvider<T> renderer) {
		later(EntityRenderersEvent.RegisterRenderers.class, event -> event.registerEntityRenderer(type, renderer));
	}

	@SuppressWarnings("deprecation")
	public static void blocks(RenderType type, Block... blocks) {
		for (Block block : blocks) {
			ItemBlockRenderTypes.setRenderLayer(block, type);
		}
	}

	public static void armour(Armour armour, Item... items) {
		for (Item item : items) {
			ARMOUR.put(item, armour);
		}
	}

	/** One more layer on every player. */
	public static void onPlayers(Function<PlayerRenderer, RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>>> layer) {
		later(EntityRenderersEvent.AddLayers.class, event -> {
			for (PlayerSkin.Model skin : event.getSkins()) {
				PlayerRenderer player = event.getPlayerSkin(skin);
				if (player != null) {
					player.addLayer(layer.apply(player));
				}
			}
		});
	}

	public static void effects(ResourceLocation dimension, DimensionSpecialEffects effects) {
		later(RegisterDimensionSpecialEffectsEvent.class, event -> event.register(dimension, effects));
	}

	public static void item(Item item, ItemPainter painter) {
		PAINTERS.put(item, painter);
	}

	/** Models that belong to no block and no item. */
	public static void models(ResourceLocation... models) {
		later(ModelEvent.RegisterAdditional.class, event -> {
			for (ResourceLocation model : models) {
				event.register(new ModelResourceLocation(model, "standalone"));
			}
		});
	}

	public static BakedModel model(ResourceLocation model) {
		return Minecraft.getInstance().getModelManager().getModel(new ModelResourceLocation(model, "standalone"));
	}

	public static void afterReload(String name, Runnable then) {
		later(RegisterClientReloadListenersEvent.class, event -> event.registerReloadListener((ResourceManagerReloadListener) manager -> then.run()));
	}

	public static void afterEntities(WorldPainter painter) {
		Platform.listen(MinecraftForge.EVENT_BUS, RenderLevelStageEvent.class, event -> {
			if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
				painter.render(new PoseStack(), Minecraft.getInstance().renderBuffers().bufferSource(), event.getCamera(), Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true));
			}
		});
	}

	public static void hud(Hud hud) {
		HUDS.add(hud);
	}

	public static void eachTick(Consumer<Minecraft> then) {
		Platform.listen(MinecraftForge.EVENT_BUS, TickEvent.ClientTickEvent.Post.class, event -> then.accept(Minecraft.getInstance()));
	}

	public static void eachWorldTick(Consumer<ClientLevel> then) {
		Platform.listen(MinecraftForge.EVENT_BUS, TickEvent.LevelTickEvent.Post.class, event -> {
			if (event.level instanceof ClientLevel level) {
				then.accept(level);
			}
		});
	}

	public static void left(Runnable then) {
		Platform.listen(MinecraftForge.EVENT_BUS, ClientPlayerNetworkEvent.LoggingOut.class, event -> then.run());
	}

	@SuppressWarnings("unchecked")
	public static <T extends CustomPacketPayload> void hear(CustomPacketPayload.Type<T> type, Consumer<T> then) {
		Platform.HEARD.put(type, note -> then.accept((T) note));
	}

	public static void send(CustomPacketPayload note) {
		Platform.toServer(note);
	}

	/** Whether nothing but this mod keeps the game from calling the world a settled one. */
	public static boolean onlyOurs(RegistryAccess known) {
		return known.registries().allMatch(one -> one.value().registryLifecycle() == Lifecycle.stable() || settled(one.value()));
	}

	private static <T> boolean settled(Registry<T> registry) {
		return registry.registryKeySet().stream().allMatch(key -> key.location().getNamespace().equals(LostWorld.ID)
			|| registry.registrationInfo(key).map(info -> info.lifecycle() == Lifecycle.stable()).orElse(true));
	}
}
