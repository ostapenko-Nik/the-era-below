package com.lostworld;

import java.util.List;

import com.lostworld.block.GongBlock;
import com.lostworld.block.NestBlock;
import com.lostworld.block.NestEntity;
import com.lostworld.block.TroughBlock;
import com.lostworld.block.TroughEntity;
import com.lostworld.entity.Arena;
import com.lostworld.item.BredEggItem;
import com.lostworld.item.Clutch;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** What it takes to breed, feed and try the animals: the nest, the trough and the gong. */
public final class Homestead {
	/** Marks an animal that came for one fight only. */
	public static final String CHALLENGER = "lostworld_challenger";
	public static final DataComponentType<Clutch> CLUTCH = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, LostWorld.id("clutch"),
		DataComponentType.<Clutch>builder().persistent(Clutch.CODEC).networkSynchronized(Clutch.STREAM).build());
	public static final Block NEST = LostWorld.block("nest", new NestBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(0.8F).sound(SoundType.GRASS).noOcclusion()));
	public static final Block TROUGH = LostWorld.block("trough", new TroughBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.5F).sound(SoundType.WOOD).noOcclusion()));
	public static final Block GONG = LostWorld.block("arena_gong", new GongBlock(BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(2.5F).sound(SoundType.COPPER).noOcclusion()));
	public static final BlockEntityType<NestEntity> NEST_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, LostWorld.id("nest"), BlockEntityType.Builder.of(NestEntity::new, NEST).build(null));
	public static final BlockEntityType<TroughEntity> TROUGH_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, LostWorld.id("trough"), BlockEntityType.Builder.of(TroughEntity::new, TROUGH).build(null));
	public static final Item BRED_EGG = LostWorld.item("bred_egg", new BredEggItem(new Item.Properties().stacksTo(1)));
	/** For the creative tab. */
	static final List<Block> BLOCKS = List.of(NEST, TROUGH, GONG);

	private Homestead() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> Arena.tick());
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> Arena.forget());
	}

	/** Hands out an advancement that no trigger of the game describes. */
	public static void award(ServerPlayer player, String name, String criterion) {
		AdvancementHolder advancement = player.server.getAdvancements().get(LostWorld.id(name));
		if (advancement != null) {
			player.getAdvancements().award(advancement, criterion);
		}
	}
}
