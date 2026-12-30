package com.lostworld;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.lostworld.block.CalamiteBlock;
import com.lostworld.block.CrownLeavesBlock;
import com.lostworld.block.EraGateBlock;
import com.lostworld.entity.Dinosaur.Action;
import com.lostworld.entity.Grazer;
import com.lostworld.entity.Hunter;
import com.lostworld.entity.Meganeura;
import com.lostworld.entity.Population;
import com.lostworld.entity.Traits;
import com.lostworld.item.AmberiteTier;
import com.lostworld.item.EraMapItem;
import com.lostworld.item.SabreItem;
import com.lostworld.world.CavernHost;
import com.lostworld.world.CavernLocator;
import com.lostworld.world.EraGate;
import com.lostworld.world.EraGenerator;
import com.lostworld.world.EraMark;
import com.lostworld.world.EraShape;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** The land below the eras: caverns of the age of ice and of the age of coal, the tunnels between them and what lives there. */
public final class Eras {
	public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION, LostWorld.id("eras"));
	public static final ResourceKey<Biome> STEPPE = ResourceKey.create(Registries.BIOME, LostWorld.id("mammoth_steppe"));
	public static final ResourceKey<Biome> COAL_FOREST = ResourceKey.create(Registries.BIOME, LostWorld.id("coal_forest"));
	public static final ResourceKey<Biome> TUNNEL = ResourceKey.create(Registries.BIOME, LostWorld.id("ancient_tunnel"));

	public static final Block GATE = LostWorld.bare("era_gate", new EraGateBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).noCollission().strength(-1, 3600000).noLootTable().noOcclusion().lightLevel(s -> 12)
		.sound(SoundType.AMETHYST).pushReaction(PushReaction.BLOCK).isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false)));
	public static final Block TUNNEL_BRICKS = LostWorld.block("tunnel_bricks", new Block(old()));
	public static final Block TUNNEL_TILES = LostWorld.block("tunnel_tiles", new Block(old()));
	public static final Block TUNNEL_RELIEF = LostWorld.block("tunnel_relief", new Block(old()));
	public static final Block FROST_RUNE = LostWorld.block("frost_rune", new Block(old().lightLevel(s -> 11)));
	public static final Block COAL_RUNE = LostWorld.block("coal_rune", new Block(old().lightLevel(s -> 11)));
	public static final Block SCALE_LOG = LostWorld.block("scale_log", new RotatedPillarBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.MANGROVE_LOG)));
	public static final Block SCALE_LEAVES = LostWorld.block("scale_leaves", new CrownLeavesBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.JUNGLE_LEAVES)));
	public static final Block CALAMITE = LostWorld.block("calamite", new CalamiteBlock(BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).strength(0.5F).sound(SoundType.BAMBOO).noOcclusion().ignitedByLava().pushReaction(PushReaction.DESTROY)));
	public static final Block AMBER_BLOCK = LostWorld.block("amber_block", new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(1F).sound(SoundType.AMETHYST).lightLevel(s -> 9)));
	public static final Block AMBER_LAMP = LostWorld.block("amber_lamp", new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(1.5F).sound(SoundType.LANTERN).lightLevel(s -> 15)));

	public static final EntityType<Hunter> SMILODON = LostWorld.entity("smilodon", EntityType.Builder.of(Hunter::new, MobCategory.CREATURE).sized(1.5F, 2.5F).clientTrackingRange(10));
	public static final EntityType<Hunter> CAVE_LION = LostWorld.entity("cave_lion", EntityType.Builder.of(Hunter::new, MobCategory.CREATURE).sized(1.7F, 2.8F).clientTrackingRange(10));
	public static final EntityType<Grazer> WOOLLY_RHINO = LostWorld.entity("woolly_rhino", EntityType.Builder.of(Grazer::new, MobCategory.CREATURE).sized(2.8F, 4F).clientTrackingRange(10));
	public static final EntityType<Grazer> GIANT_SLOTH = LostWorld.entity("giant_sloth", EntityType.Builder.of(Grazer::new, MobCategory.CREATURE).sized(3F, 5F).clientTrackingRange(10));
	public static final EntityType<Meganeura> MEGANEURA = LostWorld.entity("meganeura", EntityType.Builder.of(Meganeura::new, MobCategory.AMBIENT).sized(1.3F, 0.8F).clientTrackingRange(8).updateInterval(2));
	public static final EntityType<Grazer> ARTHROPLEURA = LostWorld.entity("arthropleura", EntityType.Builder.of(Grazer::new, MobCategory.CREATURE).sized(1.8F, 1.1F).clientTrackingRange(10));

	public static final Item SABRE_FANG = LostWorld.item("sabre_fang", new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
	public static final Item WOOLLY_PELT = LostWorld.item("woolly_pelt", new Item(new Item.Properties()));
	public static final Item CHITIN_PLATE = LostWorld.item("chitin_plate", new Item(new Item.Properties()));
	public static final Item GAUZE_WING = LostWorld.item("gauze_wing", new Item(new Item.Properties()));
	public static final Item AMBER = LostWorld.item("amber", new Item(new Item.Properties()));
	public static final Item ERA_MAP = LostWorld.item("era_map", new EraMapItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
	public static final Item SABRE = LostWorld.item("sabre", new SabreItem(AmberiteTier.INSTANCE, new Item.Properties().rarity(Rarity.RARE).attributes(SwordItem.createAttributes(AmberiteTier.INSTANCE, 1, -1.7F))));

	static final List<Block> BLOCKS = List.of(TUNNEL_BRICKS, TUNNEL_TILES, TUNNEL_RELIEF, FROST_RUNE, COAL_RUNE, SCALE_LOG, SCALE_LEAVES, CALAMITE, AMBER_BLOCK, AMBER_LAMP);
	static final List<Item> ITEMS = List.of(ERA_MAP, SABRE, SABRE_FANG, WOOLLY_PELT, CHITIN_PLATE, GAUZE_WING, AMBER,
		LostWorld.egg("smilodon", SMILODON, 0xAC7C4C, 0x462A1A), LostWorld.egg("cave_lion", CAVE_LION, 0xBCA682, 0xE8DCC2), LostWorld.egg("woolly_rhino", WOOLLY_RHINO, 0x603C24, 0xBEAA82),
		LostWorld.egg("giant_sloth", GIANT_SLOTH, 0x745A3A, 0xBEAA82), LostWorld.egg("meganeura", MEGANEURA, 0x2C6E5C, 0xDE962C), LostWorld.egg("arthropleura", ARTHROPLEURA, 0x703E26, 0xE28A30));

	/** Which hall somebody was in last. */
	private static final Map<UUID, EraShape.Hall> VISITS = new HashMap<>();

	private Eras() {
	}

	private static BlockBehaviour.Properties old() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_BROWN).requiresCorrectToolForDrops().strength(2.5F, 9F).sound(SoundType.TUFF_BRICKS);
	}

	static void register() {
		LostWorld.settle(SMILODON, LostWorld.stats(60, 10, 0.35, 0.6, 30), new Traits(SoundEvents.OCELOT_AMBIENT, SoundEvents.POLAR_BEAR_HURT, SoundEvents.POLAR_BEAR_DEATH, 0.45F, Action.BITE, Action.CHARGE, 0.8, 17));
		LostWorld.settle(CAVE_LION, LostWorld.stats(76, 9, 0.34, 0.6, 34), new Traits(SoundEvents.POLAR_BEAR_AMBIENT, SoundEvents.POLAR_BEAR_HURT, SoundEvents.POLAR_BEAR_DEATH, 0.6F, Action.BITE, Action.CHARGE, 0.9, 19));
		LostWorld.settle(WOOLLY_RHINO, LostWorld.stats(110, 12, 0.24, 0.95, 24), new Traits(SoundEvents.SNIFFER_IDLE, SoundEvents.RAVAGER_HURT, SoundEvents.RAVAGER_DEATH, 0.55F, Action.BUTT, Action.STOMP, 1.1, 0));
		LostWorld.settle(GIANT_SLOTH, LostWorld.stats(130, 12, 0.18, 1, 20), new Traits(SoundEvents.CAMEL_AMBIENT, SoundEvents.CAMEL_HURT, SoundEvents.CAMEL_DEATH, 0.4F, Action.STOMP, Action.BUTT, 1.5, 0));
		LostWorld.settle(ARTHROPLEURA, LostWorld.stats(70, 7, 0.27, 0.9, 20).add(Attributes.ARMOR, 10), new Traits(SoundEvents.SILVERFISH_AMBIENT, SoundEvents.SPIDER_HURT, SoundEvents.SPIDER_DEATH, 0.45F, Action.BITE, Action.BITE, 0.9, 0));
		LostWorld.settle(MEGANEURA, LostWorld.stats(12, 3, 0.4, 0, 20), new Traits(SoundEvents.BEE_LOOP, SoundEvents.BEE_HURT, SoundEvents.BEE_DEATH, 0.5F, Action.BITE, Action.BITE, 0.3, 0));
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, LostWorld.id("eras"), EraGenerator.CODEC);
		Registry.register(BuiltInRegistries.BIOME_SOURCE, LostWorld.id("eras"), EraGenerator.Biomes.CODEC);
		EraMark.register();
		ServerTickEvents.END_SERVER_TICK.register(Eras::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			EraGate.forget();
			VISITS.clear();
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (source.getEntity() instanceof ServerPlayer player && entity instanceof com.lostworld.entity.Dinosaur beast && beast.alpha() && (beast.getType() == CAVE_LION || beast.getType() == ARTHROPLEURA)) {
				Homestead.award(player, "era_lords", beast.getType() == CAVE_LION ? "lion" : "millipede");
			}
		});
	}

	private static void tick(MinecraftServer server) {
		int now = server.getTickCount();
		if (now % 40 == 30) {
			EraGate.tick(server.overworld());
		}
		ServerLevel level = now % 20 == 10 ? server.getLevel(LEVEL) : null;
		if (level == null || !(level.getChunkSource().getGenerator() instanceof EraGenerator eras)) {
			return;
		}
		if (now % Population.INTERVAL == 10) {
			Population.eras(level, eras.shape());
		}
		VISITS.keySet().removeIf(id -> level.getPlayerByUUID(id) == null);
		for (ServerPlayer player : level.players()) {
			arrive(level, eras.shape(), player);
		}
	}

	/** Tells which age this is and what lies overhead. */
	private static void arrive(ServerLevel level, EraShape shape, ServerPlayer player) {
		EraShape.Column c = shape.column(player.getBlockX(), player.getBlockZ());
		if (c.d > 0.97 || player.isSpectator()) {
			return;
		}
		EraShape.Hall before = VISITS.put(player.getUUID(), c.hall);
		if (before == c.hall) {
			return;
		}
		if (before != null && Math.abs(before.i - c.hall.i) + Math.abs(before.j - c.hall.j) == 1) {
			Homestead.award(player, "era_tunnels", "done");
		}
		Homestead.award(player, "second_era", c.hall.ice ? "ice" : "coal");
		Component name = Component.translatable("gui.lostworld.era." + (c.hall.ice ? "ice" : "coal")).withStyle(c.hall.ice ? ChatFormatting.AQUA : ChatFormatting.GOLD);
		CavernLocator locator = ((CavernHost) level.getServer().overworld().getChunkSource().getGenerator().getBiomeSource()).lostworld$getLocator();
		if (locator == null) {
			player.displayClientMessage(name, true);
		} else {
			BlockPos above = locator.middleOf(c.hall.i, c.hall.j);
			player.displayClientMessage(Component.translatable("gui.lostworld.era.above", name, above.getX(), above.getZ()), true);
		}
	}

	public static void backstab(ServerPlayer player, Entity target) {
		if (target instanceof com.lostworld.entity.Dinosaur) {
			Homestead.award(player, "backstab", "done");
		}
	}
}
