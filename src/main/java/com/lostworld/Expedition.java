package com.lostworld;

import java.util.List;

import com.lostworld.block.CablePylonBlock;
import com.lostworld.block.CablePylonEntity;
import com.lostworld.block.ExpeditionBoardBlock;
import com.lostworld.entity.Bathyscaphe;
import com.lostworld.entity.CableCabin;
import com.lostworld.entity.Settler;
import com.lostworld.item.BathyscapheItem;
import com.lostworld.item.CableSpoolItem;
import com.lostworld.world.Station;
import com.lostworld.world.StationNote;
import com.lostworld.world.StationOrder;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** The polar station, those who live there, and what their mechanic builds: cable ways and the bathyscaphe. */
public final class Expedition {
	public static final Block BOARD = LostWorld.block("expedition_board", new ExpeditionBoardBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.5F).sound(SoundType.WOOD).noOcclusion()));
	public static final Block PYLON = LostWorld.block("cable_pylon", new CablePylonBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3F, 12F).sound(SoundType.COPPER).noOcclusion().pushReaction(PushReaction.BLOCK)));
	public static final BlockEntityType<CablePylonEntity> PYLON_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, LostWorld.id("cable_pylon"), BlockEntityType.Builder.of(CablePylonEntity::new, PYLON).build(null));

	public static final EntityType<Settler> SETTLER = entity("settler", EntityType.Builder.of(Settler::new, MobCategory.MISC).sized(0.6F, 1.95F).eyeHeight(1.62F).clientTrackingRange(10));
	public static final EntityType<CableCabin> CABIN = entity("cable_cabin", EntityType.Builder.<CableCabin>of(CableCabin::new, MobCategory.MISC).sized(1.7F, 2.3F).clientTrackingRange(12).updateInterval(1).fireImmune());
	public static final EntityType<Bathyscaphe> BATHYSCAPHE = entity("bathyscaphe", EntityType.Builder.<Bathyscaphe>of(Bathyscaphe::new, MobCategory.MISC).sized(2.4F, 2.4F).clientTrackingRange(12).updateInterval(1).fireImmune());

	public static final Item MARK = LostWorld.item("expedition_mark", new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
	public static final Item SPOOL = LostWorld.item("cable_spool", new CableSpoolItem(new Item.Properties().stacksTo(16)));
	public static final Item BATHYSCAPHE_ITEM = LostWorld.item("bathyscaphe", new BathyscapheItem(new Item.Properties().durability(Bathyscaphe.HULL).rarity(Rarity.RARE)));

	static final List<Block> BLOCKS = List.of(BOARD, PYLON);
	static final List<Item> ITEMS = List.of(SPOOL, BATHYSCAPHE_ITEM, MARK);

	private Expedition() {
	}

	private static <T extends net.minecraft.world.entity.Entity> EntityType<T> entity(String name, EntityType.Builder<T> builder) {
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, LostWorld.id(name), builder.build());
	}

	static void register() {
		FabricDefaultAttributeRegistry.register(SETTLER, Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.STEP_HEIGHT, 1.1));
		PayloadTypeRegistry.playS2C().register(StationNote.TYPE, StationNote.CODEC);
		PayloadTypeRegistry.playC2S().register(StationOrder.TYPE, StationOrder.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(StationOrder.TYPE, (order, context) -> Station.order(context.player(), order));
		ServerTickEvents.END_SERVER_TICK.register(server -> Station.tick(server.overworld()));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> Station.forget());
		// Inside the bathyscaphe it is the hull that suffers.
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			if (entity.getVehicle() instanceof Bathyscaphe craft && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
				craft.struck(amount);
				return false;
			}
			return true;
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (source.getEntity() instanceof net.minecraft.server.level.ServerPlayer player) {
				Station.hunted(player, entity);
			}
		});
	}
}
