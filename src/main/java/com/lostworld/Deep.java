package com.lostworld;

import java.util.List;

import com.lostworld.block.DeepPlantBlock;
import com.lostworld.block.RiftGateBlock;
import com.lostworld.entity.Dinosaur.Action;
import com.lostworld.entity.Helicoprion;
import com.lostworld.entity.Leech;
import com.lostworld.entity.Leviathan;
import com.lostworld.entity.Population;
import com.lostworld.entity.SeaBeast;
import com.lostworld.entity.TideChariot;
import com.lostworld.entity.Traits;
import com.lostworld.item.AmberiteTier;
import com.lostworld.item.EchoSounderItem;
import com.lostworld.item.SongShellItem;
import com.lostworld.item.TideChariotItem;
import com.lostworld.item.CurrentSpearItem;
import com.lostworld.world.DeepGate;
import com.lostworld.world.DeepGenerator;
import com.lostworld.world.DeepShape;
import com.lostworld.world.SeaShape.Place;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The waters below the Abyss: smokers, sunken ships, domes of air, the shell drawn by beasts and the Leviathan. */
public final class Deep {
	public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION, LostWorld.id("below_abyss"));
	public static final ResourceKey<Biome> PLAIN = biome("ink_plain");
	public static final ResourceKey<Biome> SMOKERS = biome("smoker_field");
	public static final ResourceKey<Biome> GRAVES = biome("ship_graveyard");
	public static final ResourceKey<Biome> HOLLOW = biome("air_hollow");
	public static final ResourceKey<Biome> VAULT = biome("leviathan_vault");

	public static final Block RIFT_GATE = LostWorld.bare("rift_gate", new RiftGateBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).noCollission().strength(-1, 3600000).noLootTable().noOcclusion().lightLevel(s -> 9)
		.sound(SoundType.AMETHYST).pushReaction(PushReaction.BLOCK).isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false)));
	public static final Block RIFT_STONE = LostWorld.block("rift_stone", new Block(rock(3F).mapColor(MapColor.COLOR_BLACK).sound(SoundType.DEEPSLATE_TILES)));
	public static final Block RIFT_RUNE = LostWorld.block("rift_rune", new Block(rock(3F).mapColor(MapColor.COLOR_BLACK).sound(SoundType.DEEPSLATE_TILES).lightLevel(s -> 12)));
	public static final Block VENT_ROCK = LostWorld.block("vent_rock", new Block(rock(1.4F).mapColor(MapColor.TERRACOTTA_ORANGE).sound(SoundType.TUFF)));
	public static final Block ORICHALCUM_ORE = LostWorld.block("orichalcum_ore", new Block(rock(3.5F).mapColor(MapColor.TERRACOTTA_ORANGE).sound(SoundType.TUFF).lightLevel(s -> 3)));
	public static final Block ORICHALCUM_BLOCK = LostWorld.block("orichalcum_block", new Block(rock(4F).mapColor(MapColor.GOLD).sound(SoundType.COPPER)));
	public static final Block WRECK_PLANKS = LostWorld.block("wreck_planks", new Block(BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_GREEN).strength(1.4F, 3F).sound(SoundType.WOOD)));
	public static final Block GHOST_LANTERN = LostWorld.block("ghost_lantern", new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(0.8F).sound(SoundType.LANTERN).lightLevel(s -> 14)));
	public static final Block TUBE_WORMS = LostWorld.block("tube_worms", new DeepPlantBlock(growth(MapColor.COLOR_RED, 4)));
	public static final Block GLOW_POLYP = LostWorld.block("glow_polyp", new DeepPlantBlock(growth(MapColor.COLOR_CYAN, 11)));
	public static final Block LEVIATHAN_LAMP = LostWorld.block("leviathan_lamp", new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(1.5F).sound(SoundType.FROGLIGHT).lightLevel(s -> 15)));

	public static final EntityType<Helicoprion> HELICOPRION = LostWorld.entity("helicoprion", EntityType.Builder.of(Helicoprion::new, MobCategory.MONSTER).sized(2.2F, 2F).clientTrackingRange(10).updateInterval(2));
	public static final EntityType<SeaBeast> BASILOSAURUS = LostWorld.entity("basilosaurus", EntityType.Builder.of(SeaBeast::new, MobCategory.WATER_CREATURE).sized(3.6F, 3.2F).clientTrackingRange(12).updateInterval(2));
	public static final EntityType<SeaBeast> ANOMALOCARIS = LostWorld.entity("anomalocaris", EntityType.Builder.of(SeaBeast::new, MobCategory.WATER_CREATURE).sized(1.3F, 0.7F).clientTrackingRange(8).updateInterval(2));
	public static final EntityType<Leviathan> LEVIATHAN = entity("leviathan", EntityType.Builder.<Leviathan>of(Leviathan::new, MobCategory.MISC).sized(8F, 6F).fireImmune().clientTrackingRange(16).updateInterval(1));
	public static final EntityType<Leech> LEECH = entity("leviathan_leech", EntityType.Builder.<Leech>of(Leech::new, MobCategory.MISC).sized(2.2F, 2.6F).noSave().fireImmune().clientTrackingRange(12).updateInterval(20));
	public static final EntityType<TideChariot> CHARIOT = entity("tide_chariot", EntityType.Builder.<TideChariot>of(TideChariot::new, MobCategory.MISC).sized(2.6F, 2.3F).clientTrackingRange(12).updateInterval(1).fireImmune());

	public static final Item RAW_ORICHALCUM = LostWorld.item("raw_orichalcum", new Item(new Item.Properties()));
	public static final Item ORICHALCUM_INGOT = LostWorld.item("orichalcum_ingot", new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
	public static final Item AMBERGRIS = LostWorld.item("ambergris", new Item(new Item.Properties().rarity(Rarity.RARE)));
	public static final Item ECHO_SOUNDER = LostWorld.item("echo_sounder", new EchoSounderItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
	public static final Item CHARIOT_ITEM = LostWorld.item("tide_chariot", new TideChariotItem(new Item.Properties().durability(TideChariot.HULL).rarity(Rarity.RARE)));
	public static final Item CURRENT_SPEAR = LostWorld.item("current_spear", new CurrentSpearItem(AmberiteTier.INSTANCE, new Item.Properties().rarity(Rarity.RARE).attributes(SwordItem.createAttributes(AmberiteTier.INSTANCE, 3, -2.6F)
		.withModifierAdded(Attributes.ENTITY_INTERACTION_RANGE, new AttributeModifier(LostWorld.id("spear_reach"), 1.5, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND))));
	public static final Item SONG_SHELL = LostWorld.item("song_shell", new SongShellItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));

	static final List<Block> BLOCKS = List.of(RIFT_STONE, RIFT_RUNE, VENT_ROCK, ORICHALCUM_ORE, ORICHALCUM_BLOCK, WRECK_PLANKS, GHOST_LANTERN, TUBE_WORMS, GLOW_POLYP, LEVIATHAN_LAMP);
	static final List<Item> ITEMS = List.of(ECHO_SOUNDER, CHARIOT_ITEM, CURRENT_SPEAR, SONG_SHELL, RAW_ORICHALCUM, ORICHALCUM_INGOT, AMBERGRIS, LostWorld.egg("helicoprion", HELICOPRION, 0x46505C, 0xD8C8A0),
		LostWorld.egg("basilosaurus", BASILOSAURUS, 0x2E4656, 0xC8D4D0), LostWorld.egg("anomalocaris", ANOMALOCARIS, 0xB0482C, 0x3CC8C0));

	private Deep() {
	}

	private static ResourceKey<Biome> biome(String name) {
		return ResourceKey.create(Registries.BIOME, LostWorld.id(name));
	}

	private static <T extends Entity> EntityType<T> entity(String name, EntityType.Builder<T> builder) {
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, LostWorld.id(name), builder.build());
	}

	private static BlockBehaviour.Properties rock(float hard) {
		return BlockBehaviour.Properties.of().requiresCorrectToolForDrops().strength(hard, 8F);
	}

	private static BlockBehaviour.Properties growth(MapColor color, int light) {
		return BlockBehaviour.Properties.of().mapColor(color).noCollission().instabreak().sound(SoundType.CORAL_BLOCK).noOcclusion().lightLevel(s -> light).offsetType(BlockBehaviour.OffsetType.XZ).pushReaction(PushReaction.DESTROY);
	}

	static void register() {
		LostWorld.settle(HELICOPRION, LostWorld.stats(80, 5, 0.6, 0.7, 40).add(Attributes.ARMOR, 4), new Traits(SoundEvents.GUARDIAN_AMBIENT, SoundEvents.GUARDIAN_HURT, SoundEvents.GUARDIAN_DEATH, 0.5F, Action.BITE, Action.BITE, 1.2, 28));
		LostWorld.settle(BASILOSAURUS, LostWorld.stats(160, 14, 0.5, 1, 30).add(Attributes.ARMOR, 4), new Traits(Sounds.PLESIOSAUR_SONG, SoundEvents.DOLPHIN_HURT, SoundEvents.DOLPHIN_DEATH, 0.6F, Action.BITE, Action.BITE, 1.6, 0));
		LostWorld.settle(ANOMALOCARIS, LostWorld.stats(12, 3, 0.55, 0.1, 16), new Traits(SoundEvents.SQUID_AMBIENT, SoundEvents.SQUID_HURT, SoundEvents.SQUID_DEATH, 1.3F, Action.BITE, Action.BITE, 0.4, 0));
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, LostWorld.id("below_abyss"), DeepGenerator.CODEC);
		Registry.register(BuiltInRegistries.BIOME_SOURCE, LostWorld.id("below_abyss"), DeepGenerator.Biomes.CODEC);
		ServerTickEvents.END_SERVER_TICK.register(Deep::tick);
	}

	private static void tick(MinecraftServer server) {
		int now = server.getTickCount();
		if (now % 40 == 25) {
			ServerLevel sea = server.getLevel(LostWorld.SEA_LEVEL);
			if (sea != null) {
				DeepGate.tick(sea);
			}
		}
		ServerLevel level = now % 20 == 15 ? server.getLevel(LEVEL) : null;
		if (level == null || level.players().isEmpty() || !(level.getChunkSource().getGenerator() instanceof DeepGenerator deep)) {
			return;
		}
		if (now % Population.INTERVAL == 15) {
			Population.deep(level, deep.shape());
		}
		for (ServerPlayer player : level.players()) {
			visit(level, deep.shape(), player);
		}
	}

	private static void visit(ServerLevel level, DeepShape shape, ServerPlayer player) {
		if (player.isSpectator()) {
			return;
		}
		Homestead.award(player, "below_abyss", "done");
		DeepShape.Column c = shape.column(player.getBlockX(), player.getBlockZ());
		if (c.land == DeepShape.Land.HOLLOW && player.getY() > DeepShape.LEVEL && !player.isInWater() && c.hollow != null && c.hollow.kind() != 0) {
			Homestead.award(player, "deep_breath", "done");
		}
		if (c.grave < 30) {
			Homestead.award(player, "flagship", "done");
		}
		if (c.vault < DeepShape.VAULT_RADIUS + 20) {
			stir(level, shape.vault(player.getX(), player.getZ()));
		}
	}

	/** There is one Leviathan in each vault, and it never leaves it. */
	private static void stir(ServerLevel level, Place vault) {
		for (int dx = -48; dx <= 48; dx += 16) {
			for (int dz = -48; dz <= 48; dz += 16) {
				if (!level.areEntitiesLoaded(ChunkPos.asLong(vault.x() + dx >> 4, vault.z() + dz >> 4))) {
					return;
				}
			}
		}
		Vec3 home = new Vec3(vault.x() + 0.5, DeepShape.LEVEL, vault.z() + 0.5);
		if (level.getEntitiesOfClass(Leviathan.class, new AABB(home, home).inflate(80, 90, 80)).isEmpty()) {
			Leviathan one = new Leviathan(LEVIATHAN, level);
			one.settle(home, level.random.nextDouble() * Math.PI * 2);
			level.addFreshEntity(one);
		}
	}
}
