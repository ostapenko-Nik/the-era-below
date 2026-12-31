package com.lostworld;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.lostworld.block.BeastTrapBlock;
import com.lostworld.block.DinoEggBlock;
import com.lostworld.block.DisplayCaseBlock;
import com.lostworld.block.Exhibit;
import com.lostworld.block.SkeletonStandBlock;
import com.lostworld.block.TrophyBlock;
import com.lostworld.block.UndertowBlock;
import com.lostworld.block.FireVentBlock;
import com.lostworld.block.LaughingGasBlock;
import com.lostworld.block.LostPlantBlock;
import com.lostworld.block.SnapperPlantBlock;
import com.lostworld.block.SteamVentBlock;
import com.lostworld.block.SunbeamIceBlock;
import com.lostworld.block.SunbeamIceBlockEntity;
import com.lostworld.block.SunlitIceBlock;
import com.lostworld.block.CrownLeavesBlock;
import com.lostworld.block.CrumblingBasaltBlock;
import com.lostworld.entity.Archaeopteryx;
import com.lostworld.entity.Ashfang;
import com.lostworld.entity.BoneBoat;
import com.lostworld.entity.Dinosaur.Action;
import com.lostworld.entity.Harker;
import com.lostworld.entity.Mosasaur;
import com.lostworld.entity.PetOrder;
import com.lostworld.entity.SeaBeast;
import com.lostworld.entity.SmokeBomb;
import com.lostworld.entity.SmokeCloud;
import com.lostworld.entity.Grazer;
import com.lostworld.entity.Hunter;
import com.lostworld.entity.MossMatriarch;
import com.lostworld.entity.Population;
import com.lostworld.entity.Pteranodon;
import com.lostworld.entity.RisingChest;
import com.lostworld.entity.Rootmaw;
import com.lostworld.entity.RopeAnchor;
import com.lostworld.entity.SporeBomb;
import com.lostworld.entity.Traits;
import com.lostworld.item.AbyssCleaverItem;
import com.lostworld.item.AmberiteTier;
import com.lostworld.item.CavernMapItem;
import com.lostworld.item.CleaverUpgradeRecipe;
import com.lostworld.item.GrappleItem;
import com.lostworld.item.GuideBookItem;
import com.lostworld.item.RopeHookItem;
import com.lostworld.item.SporeBombItem;
import com.lostworld.item.BoneBoatItem;
import com.lostworld.item.GliderItem;
import com.lostworld.item.LureItem;
import com.lostworld.item.SmokeBombItem;
import com.lostworld.item.SpeciesItem;
import com.lostworld.world.Landmark;
import com.lostworld.world.SeaGate;
import com.lostworld.world.SeaGenerator;
import com.mojang.serialization.Codec;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

public class LostWorld implements ModInitializer {
	public static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("The Era Below");
	public static final String ID = "lostworld";
	public static final ResourceKey<Biome> BIOME = ResourceKey.create(Registries.BIOME, id("lost_world"));

	public static final ResourceKey<Biome> MISTY_LAKES = ResourceKey.create(Registries.BIOME, id("misty_lakes"));
	public static final ResourceKey<Biome> LEANING_STONES = ResourceKey.create(Registries.BIOME, id("leaning_stones"));
	public static final ResourceKey<Biome> BONE_CHASM = ResourceKey.create(Registries.BIOME, id("bone_chasm"));
	public static final ResourceKey<Biome> SCORCHED_LANDS = ResourceKey.create(Registries.BIOME, id("scorched_lands"));
	public static final ResourceKey<Biome> ANCIENT_GLACIER = ResourceKey.create(Registries.BIOME, id("ancient_glacier"));
	public static final ResourceKey<Biome> HUSHED_SEA = ResourceKey.create(Registries.BIOME, id("hushed_sea"));
	public static final ResourceKey<Biome> PALE_SHORE = ResourceKey.create(Registries.BIOME, id("pale_shore"));
	public static final ResourceKey<Biome> SPORE_THICKET = ResourceKey.create(Registries.BIOME, id("spore_thicket"));
	public static final ResourceKey<Biome> GIANTS_GRAVEYARD = ResourceKey.create(Registries.BIOME, id("giants_graveyard"));
	public static final ResourceKey<Biome> SHINING_REEF = ResourceKey.create(Registries.BIOME, id("shining_reef"));
	public static final ResourceKey<Biome> ABYSS = ResourceKey.create(Registries.BIOME, id("abyss"));
	/** The tier below the cavern. */
	public static final ResourceKey<net.minecraft.world.level.Level> SEA_LEVEL = ResourceKey.create(Registries.DIMENSION, id("hushed_sea"));
	/** Every biome under the ice. */
	public static final TagKey<Biome> CAVERN = TagKey.create(Registries.BIOME, id("cavern"));
	/** What tame animals take from the hand. Data packs and other mods may add to it. */
	public static final TagKey<Item> CARNIVORE_FOOD = TagKey.create(Registries.ITEM, id("carnivore_food"));
	public static final TagKey<Item> HERBIVORE_FOOD = TagKey.create(Registries.ITEM, id("herbivore_food"));
	/** Armour that holds against the weight of the Abyss, each piece a quarter of it. */
	public static final TagKey<Item> WITHSTANDS_PRESSURE = TagKey.create(Registries.ITEM, id("withstands_pressure"));
	/** What dinosaurs simply push through. */
	/** Ground that eruptions and floods may change. */
	public static final TagKey<Block> WILD_GROUND = TagKey.create(Registries.BLOCK, id("wild_ground"));
	public static final TagKey<Block> FOLIAGE = TagKey.create(Registries.BLOCK, id("foliage"));

	/** Set while a server is running; world generation needs the registry entries before any chunk exists. */
	public static volatile Map<ResourceKey<Biome>, Holder<Biome>> biomeHolders;

	public static final Block ANCIENT_ICE = block("ancient_ice", new Block(ice().lightLevel(s -> 7)));
	public static final Block ANCIENT_ICE_SLAB = block("ancient_ice_slab", new SlabBlock(ice().lightLevel(s -> 7)));
	public static final Block SUNLIT_ICE = block("sunlit_ice", new SunlitIceBlock(ice().lightLevel(s -> 15)));
	public static final Block SUNBEAM_ICE = block("sunbeam_ice", new SunbeamIceBlock(ice().lightLevel(s -> 15)));
	public static final Block FERN_TRUNK = block("fern_trunk", new RotatedPillarBlock(
		BlockBehaviour.Properties.of().mapColor(MapColor.PODZOL).strength(1.5F).sound(SoundType.STEM).ignitedByLava()));
	public static final Block ANCIENT_LOG = block("ancient_log", new RotatedPillarBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.JUNGLE_LOG)));
	public static final Block ANCIENT_WOOD = block("ancient_wood", new RotatedPillarBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.JUNGLE_WOOD)));
	public static final Block WITHERED_WOOD = block("withered_wood", new RotatedPillarBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.STRIPPED_SPRUCE_WOOD)));
	public static final Block ANCIENT_LEAVES = block("ancient_leaves", new CrownLeavesBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.JUNGLE_LEAVES)));
	public static final Block FERN_FRONDS = block("fern_fronds", new CrownLeavesBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.AZALEA_LEAVES)));
	public static final Block GIANT_FERN = block("giant_fern", new DoublePlantBlock(plant().offsetType(BlockBehaviour.OffsetType.XZ)));
	public static final Block HORSETAIL = block("horsetail", new com.lostworld.block.NightPlantBlock(plant().randomTicks().lightLevel(s -> s.getValue(com.lostworld.block.NightPlantBlock.LIT) ? 5 : 0).offsetType(BlockBehaviour.OffsetType.XZ)));
	public static final Block DAWN_BLOOM = block("dawn_bloom", new com.lostworld.block.NightPlantBlock(plant().randomTicks().lightLevel(s -> s.getValue(com.lostworld.block.NightPlantBlock.LIT) ? 13 : 9)));
	public static final Block SNAPPER_PLANT = block("snapper_plant", new SnapperPlantBlock(plant()));
	public static final Block DINO_EGG = block("dino_egg", new DinoEggBlock(
		BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(1.5F, 6F).sound(SoundType.METAL).noOcclusion().randomTicks().pushReaction(PushReaction.DESTROY)));
	public static final Block LAUGHING_GAS = block("laughing_gas", new LaughingGasBlock(
		BlockBehaviour.Properties.of().air().noCollission().noLootTable().replaceable().randomTicks()));

	public static final BlockEntityType<SunbeamIceBlockEntity> SUNBEAM_ICE_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, id("sunbeam_ice"), BlockEntityType.Builder.of(SunbeamIceBlockEntity::new, SUNBEAM_ICE).build(null));

	public static final Block AMBERITE_ORE = block("amberite_ore", new DropExperienceBlock(UniformInt.of(4, 8), ore(3F, SoundType.STONE)));
	public static final Block DEEPSLATE_AMBERITE_ORE = block("deepslate_amberite_ore", new DropExperienceBlock(UniformInt.of(4, 8), ore(4.5F, SoundType.DEEPSLATE)));
	public static final Block AMBERITE_BLOCK = block("amberite_block", new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE)
		.requiresCorrectToolForDrops().strength(5F, 8F).sound(SoundType.METAL).lightLevel(s -> 8)));
	public static final Block CRUMBLING_BASALT = block("crumbling_basalt", new CrumblingBasaltBlock(
		BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(0.8F).sound(SoundType.BASALT)));

	public static final Block ASH_BLOCK = block("ash_block", new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(0.6F).sound(SoundType.SAND)));
	public static final Block FIRE_VENT = block("fire_vent", new FireVentBlock(BlockBehaviour.Properties.of().mapColor(MapColor.NETHER).requiresCorrectToolForDrops()
		.strength(1.5F, 6F).sound(SoundType.BASALT).randomTicks().lightLevel(s -> 6 + 4 * s.getValue(FireVentBlock.HEAT))));
	public static final Block STEAM_VENT = block("steam_vent", new SteamVentBlock(BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).strength(0.8F).sound(SoundType.CALCITE)));
	public static final Block CLEAR_ICE = block("clear_ice", new TransparentBlock(BlockBehaviour.Properties.of().mapColor(MapColor.ICE).strength(0.7F).friction(0.98F).sound(SoundType.GLASS)
		.noOcclusion().isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false).isValidSpawn((s, l, p, t) -> false)));

	public static final Block UNDERTOW = bare("undertow", new UndertowBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WATER).noCollission().forceSolidOn().strength(-1, 3600000).noLootTable().noOcclusion()
		.lightLevel(s -> 13).pushReaction(PushReaction.BLOCK).sound(SoundType.GLASS).isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false)));
	public static final Block MAELSTROM = bare("maelstrom", new com.lostworld.block.MaelstromBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WATER).noCollission().forceSolidOn().strength(-1, 3600000).noLootTable().noOcclusion()
		.lightLevel(s -> 14).pushReaction(PushReaction.BLOCK).sound(SoundType.GLASS).isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false)));
	public static final BlockEntityType<com.lostworld.block.MaelstromBlockEntity> MAELSTROM_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, id("maelstrom"), BlockEntityType.Builder.of(com.lostworld.block.MaelstromBlockEntity::new, MAELSTROM).build(null));
	public static final Block GLOWCAP = block("glowcap", new Block(cap(MapColor.COLOR_CYAN).lightLevel(s -> 7)));
	public static final Block DUSKCAP = block("duskcap", new Block(cap(MapColor.TERRACOTTA_BLUE)));
	public static final Block GLOWCAP_STEM = block("glowcap_stem", new Block(cap(MapColor.TERRACOTTA_WHITE)));
	public static final Block GLOWWORMS = block("glowworms", new Block(BlockBehaviour.Properties.of().mapColor(MapColor.DEEPSLATE).strength(2.5F, 6F).sound(SoundType.DEEPSLATE).lightLevel(s -> 10)));
	/** Rose, azure and amber. */
	public static final Block[] CORALS = {coral("rose_glowcoral", MapColor.COLOR_PINK), coral("azure_glowcoral", MapColor.COLOR_LIGHT_BLUE), coral("amber_glowcoral", MapColor.COLOR_ORANGE)};
	public static final Block PEARL_CLAM = block("pearl_clam", new com.lostworld.block.PearlClamBlock(BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).strength(1F).sound(SoundType.CORAL_BLOCK).noOcclusion().randomTicks()
		.lightLevel(s -> s.getValue(com.lostworld.block.PearlClamBlock.OPEN) ? 6 : 0).pushReaction(PushReaction.DESTROY)));
	public static final Block SMOKER = block("smoker", new com.lostworld.block.SmokerBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).requiresCorrectToolForDrops().strength(2F, 6F).sound(SoundType.BASALT).lightLevel(s -> 7)));
	public static final Block SUNKEN_BRICKS = block("sunken_bricks", new Block(drowned()));
	public static final Block SUNKEN_TILES = block("sunken_tiles", new Block(drowned()));
	public static final Block SUNKEN_RELIEF = block("sunken_relief", new Block(drowned()));
	public static final Block SEAL_STONE = block("seal_stone", new com.lostworld.block.SealStoneBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WARPED_STEM).strength(-1, 3600000).noLootTable().sound(SoundType.TUFF_BRICKS).lightLevel(s -> 5).pushReaction(PushReaction.BLOCK)));
	public static final Block STONE_EYE = block("stone_eye", new com.lostworld.block.StoneEyeBlock(drowned().lightLevel(s -> s.getValue(com.lostworld.block.StoneEyeBlock.LIT) ? 13 : 0)));
	public static final Block BRONZE_MIRROR = block("bronze_mirror", new com.lostworld.block.MirrorBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).requiresCorrectToolForDrops().strength(20F, 1200F).sound(SoundType.COPPER).noOcclusion()
		.isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false)));
	public static final Block BEAM_LENS = block("beam_lens", new com.lostworld.block.BeamLensBlock(drowned().lightLevel(s -> 13)));
	public static final Block TIDE_LOCK = block("tide_lock", new com.lostworld.block.TideLockBlock(drowned().lightLevel(s -> 6)));
	public static final BlockEntityType<com.lostworld.block.BeamLensBlockEntity> BEAM_LENS_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, id("beam_lens"), BlockEntityType.Builder.of(com.lostworld.block.BeamLensBlockEntity::new, BEAM_LENS).build(null));
	public static final BlockEntityType<com.lostworld.block.TideLockBlockEntity> TIDE_LOCK_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, id("tide_lock"), BlockEntityType.Builder.of(com.lostworld.block.TideLockBlockEntity::new, TIDE_LOCK).build(null));
	public static final Block COOLING_LAVA = block("cooling_lava", new com.lostworld.block.CoolingLavaBlock(BlockBehaviour.Properties.of().mapColor(MapColor.NETHER).requiresCorrectToolForDrops().strength(1.2F).sound(SoundType.BASALT)
		.lightLevel(s -> 9).randomTicks().emissiveRendering((state, level, pos) -> true)));
	public static final Block HIGH_WATER = bare("high_water", new com.lostworld.block.HighWaterBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WATER).replaceable().noCollission().noOcclusion().strength(100).noLootTable().pushReaction(PushReaction.DESTROY).liquid()));
	public static final Block SPORE_TUFT = block("spore_tuft", new LostPlantBlock(plant().lightLevel(s -> 6)));
	public static final Block BEAST_TRAP = block("beast_trap", new BeastTrapBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2F).sound(SoundType.CHAIN).noCollission().noOcclusion().pushReaction(PushReaction.DESTROY)));
	public static final Block SKELETON_STAND = block("skeleton_stand", new SkeletonStandBlock(BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(1.5F).sound(SoundType.POLISHED_DEEPSLATE).noOcclusion()));
	public static final Block DISPLAY_CASE = block("display_case", new DisplayCaseBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1F).sound(SoundType.GLASS).noOcclusion()
		.isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false)));
	public static final Block TROPHY_BLOCK = bare("trophy", new TrophyBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1F).sound(SoundType.WOOD).noOcclusion().noCollission().pushReaction(PushReaction.DESTROY)));
	public static final BlockEntityType<Exhibit> TROPHY_ENTITY = exhibit("trophy", () -> LostWorld.TROPHY_ENTITY, TROPHY_BLOCK);
	public static final BlockEntityType<Exhibit> SKELETON_STAND_ENTITY = exhibit("skeleton_stand", () -> LostWorld.SKELETON_STAND_ENTITY, SKELETON_STAND);
	public static final BlockEntityType<Exhibit> DISPLAY_CASE_ENTITY = exhibit("display_case", () -> LostWorld.DISPLAY_CASE_ENTITY, DISPLAY_CASE);

	public static final EntityType<Grazer> BRACHIOSAURUS = entity("brachiosaurus", EntityType.Builder.of(Grazer::new, MobCategory.CREATURE).sized(5.2F, 13.5F).eyeHeight(12.6F).clientTrackingRange(12));
	public static final EntityType<Grazer> TRICERATOPS = entity("triceratops", EntityType.Builder.of(Grazer::new, MobCategory.CREATURE).sized(3.9F, 5.8F).clientTrackingRange(10));
	public static final EntityType<Grazer> ANKYLOSAURUS = entity("ankylosaurus", EntityType.Builder.of(Grazer::new, MobCategory.CREATURE).sized(3.9F, 4.2F).clientTrackingRange(10));
	public static final EntityType<Grazer> PACHYCEPHALOSAURUS = entity("pachycephalosaurus", EntityType.Builder.of(Grazer::new, MobCategory.CREATURE).sized(1.8F, 4.6F).clientTrackingRange(10));
	public static final EntityType<Hunter> TYRANNOSAUR = entity("tyrannosaur", EntityType.Builder.of(Hunter::new, MobCategory.CREATURE).sized(3.9F, 9F).eyeHeight(8.6F).clientTrackingRange(12));
	public static final EntityType<Hunter> BARYONYX = entity("baryonyx", EntityType.Builder.of(Hunter::new, MobCategory.CREATURE).sized(2.8F, 6.8F).clientTrackingRange(10));
	public static final EntityType<Hunter> DILOPHOSAURUS = entity("dilophosaurus", EntityType.Builder.of(Hunter::new, MobCategory.CREATURE).sized(1.8F, 4.8F).clientTrackingRange(10));
	public static final EntityType<Pteranodon> PTERANODON = entity("pteranodon", EntityType.Builder.of(Pteranodon::new, MobCategory.AMBIENT).sized(3.4F, 2.6F).clientTrackingRange(12).updateInterval(2));
	public static final EntityType<Grazer> DIPLODOCUS = entity("diplodocus", EntityType.Builder.of(Grazer::new, MobCategory.CREATURE).sized(4.6F, 11F).eyeHeight(10.4F).clientTrackingRange(12));
	public static final EntityType<Grazer> STEGOSAURUS = entity("stegosaurus", EntityType.Builder.of(Grazer::new, MobCategory.CREATURE).sized(3F, 7F).eyeHeight(4F).clientTrackingRange(10));
	public static final EntityType<Grazer> KENTROSAURUS = entity("kentrosaurus", EntityType.Builder.of(Grazer::new, MobCategory.CREATURE).sized(1.9F, 3.8F).eyeHeight(2.6F).clientTrackingRange(10));
	public static final EntityType<Grazer> IGUANODON = entity("iguanodon", EntityType.Builder.of(Grazer::new, MobCategory.CREATURE).sized(2.7F, 6.2F).clientTrackingRange(10));
	public static final EntityType<Archaeopteryx> ARCHAEOPTERYX = entity("archaeopteryx", EntityType.Builder.of(Archaeopteryx::new, MobCategory.CREATURE).sized(0.5F, 1.05F).clientTrackingRange(8));
	public static final EntityType<Hunter> GUANLONG = entity("guanlong", EntityType.Builder.of(Hunter::new, MobCategory.CREATURE).sized(1.1F, 3.3F).clientTrackingRange(10));
	public static final EntityType<Hunter> DAKOTARAPTOR = entity("dakotaraptor", EntityType.Builder.of(Hunter::new, MobCategory.CREATURE).sized(1.6F, 4.3F).clientTrackingRange(10));
	public static final EntityType<Hunter> TROODON = entity("troodon", EntityType.Builder.of(Hunter::new, MobCategory.CREATURE).sized(0.8F, 2.5F).clientTrackingRange(10));
	public static final EntityType<Grazer> MAMMOTH = entity("mammoth", EntityType.Builder.of(Grazer::new, MobCategory.CREATURE).sized(3.2F, 6.2F).clientTrackingRange(10));
	public static final EntityType<Ashfang> ASHFANG = entity("ashfang", EntityType.Builder.of(Ashfang::new, MobCategory.MONSTER).sized(4.8F, 11.4F).eyeHeight(10.6F).fireImmune().clientTrackingRange(12));
	public static final EntityType<MossMatriarch> MOSS_MATRIARCH = entity("moss_matriarch", EntityType.Builder.of(MossMatriarch::new, MobCategory.MONSTER).sized(5.4F, 6.8F).clientTrackingRange(12));
	public static final EntityType<Rootmaw> ROOTMAW = entity("rootmaw", EntityType.Builder.of(Rootmaw::new, MobCategory.MONSTER).sized(3.8F, 9F).eyeHeight(7.2F).clientTrackingRange(12));
	public static final EntityType<com.lostworld.entity.Rimecrest> RIMECREST = entity("rimecrest", EntityType.Builder.of(com.lostworld.entity.Rimecrest::new, MobCategory.MONSTER).sized(4.4F, 10.6F).eyeHeight(9.8F).clientTrackingRange(12));
	public static final EntityType<Hunter> CRYOLOPHOSAURUS = entity("cryolophosaurus", EntityType.Builder.of(Hunter::new, MobCategory.CREATURE).sized(2.2F, 5.4F).clientTrackingRange(10));
	public static final EntityType<Grazer> LEAELLYNASAURA = entity("leaellynasaura", EntityType.Builder.of(Grazer::new, MobCategory.CREATURE).sized(0.8F, 2.1F).clientTrackingRange(8));
	public static final EntityType<SporeBomb> SPORE_BOMB_ENTITY = entity("spore_bomb", EntityType.Builder.<SporeBomb>of(SporeBomb::new, MobCategory.MISC).sized(0.35F, 0.35F).clientTrackingRange(6).updateInterval(10));

	public static final EntityType<SeaBeast> PLESIOSAUR = entity("plesiosaur", EntityType.Builder.of(SeaBeast::new, MobCategory.WATER_CREATURE).sized(3.4F, 2.6F).clientTrackingRange(10).updateInterval(2));
	public static final EntityType<SeaBeast> ICHTHYOSAUR = entity("ichthyosaur", EntityType.Builder.of(SeaBeast::new, MobCategory.WATER_CREATURE).sized(1.3F, 1.1F).clientTrackingRange(8).updateInterval(2));
	public static final EntityType<Mosasaur> MOSASAUR = entity("mosasaur", EntityType.Builder.of(Mosasaur::new, MobCategory.MONSTER).sized(4.4F, 3.8F).clientTrackingRange(12).updateInterval(2));
	public static final EntityType<Harker> HARKER = entity("harker", EntityType.Builder.of(Harker::new, MobCategory.MONSTER).sized(1.8F, 4.2F).clientTrackingRange(10));
	public static final EntityType<SeaBeast> ARCHELON = entity("archelon", EntityType.Builder.of(SeaBeast::new, MobCategory.WATER_CREATURE).sized(5F, 3.2F).clientTrackingRange(10).updateInterval(2));
	public static final EntityType<SeaBeast> AMMONITE = entity("ammonite", EntityType.Builder.of(SeaBeast::new, MobCategory.WATER_CREATURE).sized(0.9F, 0.9F).clientTrackingRange(6).updateInterval(2));
	public static final EntityType<com.lostworld.entity.Trilobite> TRILOBITE = entity("trilobite", EntityType.Builder.of(com.lostworld.entity.Trilobite::new, MobCategory.WATER_CREATURE).sized(0.8F, 0.35F).clientTrackingRange(6));
	public static final EntityType<com.lostworld.entity.Dunkleosteus> DUNKLEOSTEUS = entity("dunkleosteus", EntityType.Builder.of(com.lostworld.entity.Dunkleosteus::new, MobCategory.MONSTER).sized(2.8F, 2.6F).clientTrackingRange(10).updateInterval(2));
	public static final EntityType<com.lostworld.entity.GiantSquid> GIANT_SQUID = entity("giant_squid", EntityType.Builder.of(com.lostworld.entity.GiantSquid::new, MobCategory.MONSTER).sized(3.6F, 3.4F).clientTrackingRange(12).updateInterval(2));
	public static final EntityType<SmokeBomb> SMOKE_BOMB_ENTITY = entity("smoke_bomb", EntityType.Builder.<SmokeBomb>of(SmokeBomb::new, MobCategory.MISC).sized(0.35F, 0.35F).clientTrackingRange(6).updateInterval(10));
	public static final EntityType<SmokeCloud> SMOKE_CLOUD = entity("smoke_cloud", EntityType.Builder.<SmokeCloud>of(SmokeCloud::new, MobCategory.MISC).sized(0.5F, 0.5F).fireImmune().clientTrackingRange(8).updateInterval(40));
	public static final EntityType<BoneBoat> BONE_BOAT_ENTITY = entity("bone_boat", EntityType.Builder.<BoneBoat>of(BoneBoat::new, MobCategory.MISC).sized(1.375F, 0.5625F).eyeHeight(0.5625F).clientTrackingRange(10));

	public static final EntityType<RopeAnchor> ROPE_ANCHOR = entity("rope_anchor", EntityType.Builder.<RopeAnchor>of(RopeAnchor::new, MobCategory.MISC).sized(0.4F, 0.4F).noSave().fireImmune().clientTrackingRange(8).updateInterval(20));
	public static final EntityType<RisingChest> RISING_CHEST = entity("rising_chest", EntityType.Builder.<RisingChest>of(RisingChest::new, MobCategory.MISC).sized(1F, 1F).fireImmune().clientTrackingRange(6));

	/** Level of the Abyss Cleaver, from 1. */
	public static final DataComponentType<Integer> FORGED = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, id("forged"),
		DataComponentType.<Integer>builder().persistent(Codec.intRange(1, AbyssCleaverItem.MOST)).networkSynchronized(ByteBufCodecs.VAR_INT).build());
	/** Which page of the diary this is, from 1. */
	public static final DataComponentType<Integer> PAGE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, id("page"),
		DataComponentType.<Integer>builder().persistent(Codec.intRange(1, com.lostworld.item.TornPageItem.PAGES)).networkSynchronized(ByteBufCodecs.VAR_INT).build());
	/** Given by an archelon: the weight of the deep is not felt. */
	public static final Holder<net.minecraft.world.effect.MobEffect> DEEP_CALM = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, id("deep_calm"),
		new net.minecraft.world.effect.MobEffect(net.minecraft.world.effect.MobEffectCategory.BENEFICIAL, 0x4FA39A) { });
	/** Whose skull, head or voice an item is. */
	public static final DataComponentType<ResourceLocation> SPECIES = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, id("species"),
		DataComponentType.<ResourceLocation>builder().persistent(ResourceLocation.CODEC).networkSynchronized(ResourceLocation.STREAM_CODEC).build());
	public static final RecipeSerializer<CleaverUpgradeRecipe> CLEAVER_UPGRADE = Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, id("cleaver_upgrade"), new SimpleCraftingRecipeSerializer<>(CleaverUpgradeRecipe::new));

	public static final Item RAW_AMBERITE = item("raw_amberite", new Item(new Item.Properties()));
	public static final Item AMBERITE_INGOT = item("amberite_ingot", new Item(new Item.Properties()));
	public static final Item DINO_HIDE = item("dino_hide", new Item(new Item.Properties()));
	public static final Item DINO_MEAT = item("dino_meat", new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(4).saturationModifier(0.3F).build())));
	public static final Item COOKED_DINO_MEAT = item("cooked_dino_meat", new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(12).saturationModifier(0.9F).build())));
	public static final Item SMOLDERING_FANG = item("smoldering_fang", new Item(new Item.Properties().rarity(Rarity.EPIC).fireResistant()));
	public static final Item MATRIARCH_HEART = item("matriarch_heart", new Item(new Item.Properties().rarity(Rarity.EPIC)));
	public static final Item ROOTMAW_BULB = item("rootmaw_bulb", new Item(new Item.Properties().rarity(Rarity.RARE)));
	public static final Item AMBERITE_SWORD = item("amberite_sword", new SwordItem(AmberiteTier.INSTANCE, new Item.Properties().attributes(SwordItem.createAttributes(AmberiteTier.INSTANCE, 3, -2.4F))));
	public static final Item AMBERITE_PICKAXE = item("amberite_pickaxe", new PickaxeItem(AmberiteTier.INSTANCE, new Item.Properties().attributes(PickaxeItem.createAttributes(AmberiteTier.INSTANCE, 1, -2.8F))));
	public static final Item AMBERITE_AXE = item("amberite_axe", new AxeItem(AmberiteTier.INSTANCE, new Item.Properties().attributes(AxeItem.createAttributes(AmberiteTier.INSTANCE, 5, -3F))));
	public static final Item ABYSS_CLEAVER = item("abyss_cleaver", new AbyssCleaverItem(AmberiteTier.INSTANCE,
		new Item.Properties().rarity(Rarity.EPIC).fireResistant().attributes(SwordItem.createAttributes(AmberiteTier.INSTANCE, 6, -2.5F))));
	public static final Item GRAPPLE = item("grapple", new GrappleItem(new Item.Properties().rarity(Rarity.RARE).durability(420)));
	public static final Item ROPE_HOOK = item("rope_hook", new RopeHookItem(new Item.Properties().rarity(Rarity.UNCOMMON).durability(520)));
	public static final Item SPORE_BOMB = item("spore_bomb", new SporeBombItem(new Item.Properties().stacksTo(16)));
	public static final Holder<ArmorMaterial> PATHFINDER = Registry.registerForHolder(BuiltInRegistries.ARMOR_MATERIAL, id("pathfinder"), new ArmorMaterial(
		java.util.Map.of(ArmorItem.Type.HELMET, 3, ArmorItem.Type.CHESTPLATE, 8, ArmorItem.Type.LEGGINGS, 6, ArmorItem.Type.BOOTS, 3, ArmorItem.Type.BODY, 10),
		16, SoundEvents.ARMOR_EQUIP_LEATHER, () -> Ingredient.of(DINO_HIDE), java.util.List.of(new ArmorMaterial.Layer(id("pathfinder"))), 2.5F, 0.05F));
	public static final Item PATHFINDER_HELMET = armor("pathfinder_helmet", ArmorItem.Type.HELMET);
	public static final Item PATHFINDER_CHESTPLATE = armor("pathfinder_chestplate", ArmorItem.Type.CHESTPLATE);
	public static final Item PATHFINDER_LEGGINGS = armor("pathfinder_leggings", ArmorItem.Type.LEGGINGS);
	public static final Item PATHFINDER_BOOTS = armor("pathfinder_boots", ArmorItem.Type.BOOTS);
	public static final Item GUIDE_BOOK = item("guide_book", new GuideBookItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
	public static final Item CAVERN_MAP = item("cavern_map", new CavernMapItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));

	public static final Item BEAST_SADDLE = item("beast_saddle", new Item(new Item.Properties().stacksTo(1)));
	public static final Item PACK_BAGS = item("pack_bags", new Item(new Item.Properties().stacksTo(1)));
	public static final Item BARDING = item("barding", new Item(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
	public static final Item LURE = item("lure", new LureItem(new Item.Properties().durability(48)));
	public static final Item SMOKE_BOMB = item("smoke_bomb", new SmokeBombItem(new Item.Properties().stacksTo(16)));
	public static final Item BONE_GLIDER = item("bone_glider", new GliderItem(new Item.Properties().durability(360).rarity(Rarity.UNCOMMON)));
	public static final Item BONE_BOAT = item("bone_boat", new BoneBoatItem(new Item.Properties().stacksTo(1)));
	public static final Item SILENT_MEMBRANE = item("silent_membrane", new Item(new Item.Properties()));
	public static final Item MOSASAUR_FANG = item("mosasaur_fang", new Item(new Item.Properties().rarity(Rarity.EPIC)));
	public static final Item NATURALIST_CHARM = item("naturalist_charm", new Item(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
	public static final Item FOSSIL_SKULL = item("fossil_skull", new SpeciesItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
	public static final Item FOSSIL_SPINE = item("fossil_spine", new Item(new Item.Properties().stacksTo(16)));
	public static final Item FOSSIL_RIBS = item("fossil_ribs", new Item(new Item.Properties().stacksTo(16)));
	public static final Item FOSSIL_LIMBS = item("fossil_limbs", new Item(new Item.Properties().stacksTo(16)));
	public static final Item FOSSIL_TAIL = item("fossil_tail", new Item(new Item.Properties().stacksTo(16)));
	public static final Item TROPHY = item("trophy", new SpeciesItem.Placed(TROPHY_BLOCK, new Item.Properties().stacksTo(16).rarity(Rarity.RARE).fireResistant()));
	/** Animals whose bones lie in the graveyard. */
	public static final java.util.List<EntityType<?>> FOSSILS = List.of(TYRANNOSAUR, TRICERATOPS, STEGOSAURUS, BRACHIOSAURUS, ANKYLOSAURUS, DAKOTARAPTOR, PTERANODON, MAMMOTH, PLESIOSAUR, MOSASAUR);

	public static final Item SEA_CHART = item("sea_chart", new com.lostworld.item.SeaChartItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
	public static final Item TORN_PAGE = item("torn_page", new com.lostworld.item.TornPageItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)));
	public static final Item PEARL = item("pearl", new Item(new Item.Properties()));
	public static final Item AMMONITE_SHELL = item("ammonite_shell", new Item(new Item.Properties()));
	public static final Item TRILOBITE_PLATE = item("trilobite_plate", new Item(new Item.Properties()));
	public static final Item JAW_PLATE = item("jaw_plate", new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
	public static final Item SQUID_BEAK = item("squid_beak", new Item(new Item.Properties().rarity(Rarity.RARE)));
	public static final Item DEPTH_HARPOON = item("depth_harpoon", new com.lostworld.item.HarpoonItem(AmberiteTier.INSTANCE, new Item.Properties().rarity(Rarity.RARE).attributes(SwordItem.createAttributes(AmberiteTier.INSTANCE, 4, -2.7F))));
	public static final Item CONCH = item("conch", new com.lostworld.item.ConchItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
	public static final Item TIDE_HEART = item("tide_heart", new com.lostworld.item.TideHeartItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
	private static final Item[] ITEMS = {GUIDE_BOOK, CAVERN_MAP, SEA_CHART, TORN_PAGE, PEARL, AMMONITE_SHELL, TRILOBITE_PLATE, JAW_PLATE, SQUID_BEAK, DEPTH_HARPOON, CONCH, TIDE_HEART, RAW_AMBERITE, AMBERITE_INGOT, DINO_HIDE, DINO_MEAT, COOKED_DINO_MEAT, SMOLDERING_FANG, MATRIARCH_HEART, ROOTMAW_BULB,
		AMBERITE_SWORD, AMBERITE_PICKAXE, AMBERITE_AXE, ABYSS_CLEAVER, GRAPPLE, ROPE_HOOK, SPORE_BOMB, PATHFINDER_HELMET, PATHFINDER_CHESTPLATE, PATHFINDER_LEGGINGS, PATHFINDER_BOOTS,
		BEAST_SADDLE, PACK_BAGS, BARDING, LURE, SMOKE_BOMB, BONE_GLIDER, BONE_BOAT, SILENT_MEMBRANE, MOSASAUR_FANG, NATURALIST_CHARM, FOSSIL_SPINE, FOSSIL_RIBS, FOSSIL_LIMBS, FOSSIL_TAIL};

	private static final Item[] EGGS = {
		egg("brachiosaurus", BRACHIOSAURUS, 0x70866F, 0xBEBC96),
		egg("triceratops", TRICERATOPS, 0x8A785A, 0xA05C38),
		egg("ankylosaurus", ANKYLOSAURUS, 0x90764F, 0xCAB88C),
		egg("pachycephalosaurus", PACHYCEPHALOSAURUS, 0xA67648, 0xB08054),
		egg("tyrannosaur", TYRANNOSAUR, 0x865C3A, 0x32211A),
		egg("baryonyx", BARYONYX, 0x968654, 0x3E3C28),
		egg("dilophosaurus", DILOPHOSAURUS, 0x708048, 0xBA602C),
		egg("pteranodon", PTERANODON, 0x9C7856, 0xBE5C30),
		egg("diplodocus", DIPLODOCUS, 0x94866A, 0xCEC2A0),
		egg("stegosaurus", STEGOSAURUS, 0x868252, 0xB2683A),
		egg("kentrosaurus", KENTROSAURUS, 0xA07C4E, 0xD6C292),
		egg("iguanodon", IGUANODON, 0x7E845E, 0xCEC8A0),
		egg("archaeopteryx", ARCHAEOPTERYX, 0x3E4656, 0xB0ACA0),
		egg("guanlong", GUANLONG, 0x9E7A46, 0xC44A2C),
		egg("dakotaraptor", DAKOTARAPTOR, 0x745236, 0x261E1C),
		egg("troodon", TROODON, 0x767A68, 0x2E3432),
		egg("mammoth", MAMMOTH, 0x5A3A26, 0xE6DCC0),
		egg("plesiosaur", PLESIOSAUR, 0x3C5A66, 0xC8D2C4),
		egg("ichthyosaur", ICHTHYOSAUR, 0x3A4C66, 0xB8C4CC),
		egg("mosasaur", MOSASAUR, 0x18242E, 0x3CD8D0),
		egg("harker", HARKER, 0xB4A8A0, 0x6A4A52),
		egg("dunkleosteus", DUNKLEOSTEUS, 0x60686A, 0x84462F),
		egg("archelon", ARCHELON, 0x6C7454, 0x967042),
		egg("giant_squid", GIANT_SQUID, 0x8E302E, 0x5AE2E6),
		egg("ammonite", AMMONITE, 0xC48E5C, 0x6E3622),
		egg("trilobite", TRILOBITE, 0x685646, 0x965F36),
		egg("cryolophosaurus", CRYOLOPHOSAURUS, 0x707E86, 0xCE5C3A),
		egg("leaellynasaura", LEAELLYNASAURA, 0x9C907C, 0x789CA0),
		egg("rimecrest", RIMECREST, 0x222E42, 0x9CDCF4),
		egg("ashfang", ASHFANG, 0x1C1A1E, 0xFF9E2C),
		egg("moss_matriarch", MOSS_MATRIARCH, 0x546E2C, 0x348C80),
		egg("rootmaw", ROOTMAW, 0x4A3828, 0x962C52)
	};

	public static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath(ID, path);
	}

	private static BlockBehaviour.Properties ice() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.ICE).strength(1F).sound(SoundType.GLASS);
	}

	private static BlockBehaviour.Properties ore(float strength, SoundType sound) {
		return BlockBehaviour.Properties.of().mapColor(MapColor.DEEPSLATE).requiresCorrectToolForDrops().strength(strength, 3F).sound(sound).lightLevel(s -> 5);
	}

	static Item item(String name, Item item) {
		return Registry.register(BuiltInRegistries.ITEM, id(name), item);
	}

	private static Item armor(String name, ArmorItem.Type type) {
		return item(name, new ArmorItem(PATHFINDER, type, new Item.Properties().durability(type.getDurability(34))));
	}

	private static BlockBehaviour.Properties plant() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollission().instabreak().sound(SoundType.GRASS).ignitedByLava().pushReaction(PushReaction.DESTROY);
	}

	private static Block coral(String name, MapColor color) {
		return block(name, new Block(BlockBehaviour.Properties.of().mapColor(color).strength(0.6F).sound(SoundType.CORAL_BLOCK).lightLevel(s -> 12)));
	}

	/** Stone of the drowned city: old, and harder than it looks. */
	private static BlockBehaviour.Properties drowned() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_CYAN).requiresCorrectToolForDrops().strength(28F, 1200F).sound(SoundType.TUFF_BRICKS);
	}

	private static BlockBehaviour.Properties cap(MapColor color) {
		return BlockBehaviour.Properties.of().mapColor(color).strength(0.4F).sound(SoundType.FUNGUS);
	}

	/** A block without an item of its own. */
	static Block bare(String name, Block block) {
		return Registry.register(BuiltInRegistries.BLOCK, id(name), block);
	}

	private static BlockEntityType<Exhibit> exhibit(String name, java.util.function.Supplier<BlockEntityType<Exhibit>> self, Block block) {
		return Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id(name), BlockEntityType.Builder.of((pos, state) -> new Exhibit(self.get(), pos, state), block).build(null));
	}

	static Block block(String name, Block block) {
		Registry.register(BuiltInRegistries.BLOCK, id(name), block);
		if (!name.equals("laughing_gas")) {
			Registry.register(BuiltInRegistries.ITEM, id(name), new BlockItem(block, new Item.Properties()));
		}
		return block;
	}

	static <T extends net.minecraft.world.entity.Entity> EntityType<T> entity(String name, EntityType.Builder<T> builder) {
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, id(name), builder.build());
	}

	static Item egg(String name, EntityType<? extends Mob> type, int back, int spots) {
		return Registry.register(BuiltInRegistries.ITEM, id(name + "_spawn_egg"), new SpawnEggItem(type, back, spots, new Item.Properties()));
	}

	@Override
	public void onInitialize() {
		// Registers the sets while the game still accepts new entries.
		com.lostworld.item.ArmorSets.values();
		Homestead.register();
		Glacier.register();
		Expedition.register();
		Eras.register();
		Deep.register();
		Sky.register();
		com.lostworld.world.Season.RULE = net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry.register("eraBelowEvents", net.minecraft.world.level.GameRules.Category.UPDATES, net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory.createBooleanRule(true));
		PayloadTypeRegistry.playS2C().register(com.lostworld.world.SeasonNote.TYPE, com.lostworld.world.SeasonNote.CODEC);
		settle(BRACHIOSAURUS, stats(180, 12, 0.19, 1, 24), new Traits(SoundEvents.CAMEL_AMBIENT, SoundEvents.CAMEL_HURT, SoundEvents.CAMEL_DEATH, 0.42F, Action.STOMP, Action.TAIL, 1, 0));
		settle(TRICERATOPS, stats(90, 10, 0.26, 0.9, 24), new Traits(SoundEvents.SNIFFER_IDLE, SoundEvents.SNIFFER_HURT, SoundEvents.SNIFFER_DEATH, 0.6F, Action.BUTT, Action.STOMP, 0.9, 0));
		settle(ANKYLOSAURUS, stats(110, 11, 0.21, 1, 20), new Traits(SoundEvents.SNIFFER_SEARCHING, SoundEvents.SNIFFER_HURT, SoundEvents.SNIFFER_DEATH, 0.5F, Action.TAIL, Action.BUTT, 1.2, 0));
		settle(PACHYCEPHALOSAURUS, stats(40, 7, 0.3, 0.6, 20), new Traits(SoundEvents.GOAT_AMBIENT, SoundEvents.GOAT_HURT, SoundEvents.GOAT_DEATH, 0.6F, Action.BUTT, Action.BUTT, 0.5, 0));
		settle(TYRANNOSAUR, stats(140, 13, 0.27, 0.95, 40), new Traits(SoundEvents.RAVAGER_AMBIENT, SoundEvents.RAVAGER_HURT, SoundEvents.RAVAGER_DEATH, 0.6F, Action.BITE, Action.TAIL, 1.6, 22));
		settle(BARYONYX, stats(80, 9, 0.3, 0.7, 32), new Traits(SoundEvents.HOGLIN_AMBIENT, SoundEvents.HOGLIN_HURT, SoundEvents.HOGLIN_DEATH, 0.55F, Action.BITE, Action.TAIL, 1.2, 18));
		settle(DILOPHOSAURUS, stats(36, 6, 0.33, 0.3, 28), new Traits(SoundEvents.HOGLIN_ANGRY, SoundEvents.HOGLIN_HURT, SoundEvents.HOGLIN_DEATH, 1.2F, Action.BITE, Action.BITE, 0.6, 16));
		settle(ASHFANG, stats(500, 16, 0.31, 1, 72).add(Attributes.ARMOR, 8), new Traits(SoundEvents.RAVAGER_AMBIENT, SoundEvents.RAVAGER_HURT, SoundEvents.ENDER_DRAGON_GROWL, 0.42F, Action.BITE, Action.TAIL, 2, 34));
		settle(MOSS_MATRIARCH, stats(420, 14, 0.24, 1, 40).add(Attributes.ARMOR, 10), new Traits(SoundEvents.SNIFFER_IDLE, SoundEvents.SNIFFER_HURT, SoundEvents.SNIFFER_DEATH, 0.4F, Action.BITE, Action.STOMP, 1.8, 0));
		settle(ROOTMAW, stats(320, 13, 0, 1, 30).add(Attributes.ARMOR, 4), new Traits(SoundEvents.SCULK_CLICKING, SoundEvents.HOGLIN_HURT, SoundEvents.WARDEN_DEATH, 0.5F, Action.BITE, Action.BITE, 3, 22));
		settle(MAMMOTH, stats(100, 11, 0.23, 0.95, 24), new Traits(SoundEvents.CAMEL_AMBIENT, SoundEvents.RAVAGER_HURT, SoundEvents.RAVAGER_DEATH, 0.7F, Action.BUTT, Action.STOMP, 1, 0));
		settle(DIPLODOCUS, stats(170, 11, 0.18, 1, 24), new Traits(SoundEvents.CAMEL_AMBIENT, SoundEvents.CAMEL_HURT, SoundEvents.CAMEL_DEATH, 0.36F, Action.TAIL, Action.STOMP, 1, 0));
		settle(STEGOSAURUS, stats(100, 11, 0.21, 0.95, 22), new Traits(SoundEvents.SNIFFER_IDLE, SoundEvents.SNIFFER_HURT, SoundEvents.SNIFFER_DEATH, 0.5F, Action.TAIL, Action.TAIL, 1.4, 0));
		settle(KENTROSAURUS, stats(56, 8, 0.24, 0.7, 20), new Traits(SoundEvents.SNIFFER_SEARCHING, SoundEvents.SNIFFER_HURT, SoundEvents.SNIFFER_DEATH, 0.8F, Action.TAIL, Action.TAIL, 1.2, 0));
		settle(IGUANODON, stats(80, 9, 0.27, 0.8, 24), new Traits(SoundEvents.CAMEL_STAND, SoundEvents.CAMEL_HURT, SoundEvents.CAMEL_DEATH, 0.55F, Action.STOMP, Action.BUTT, 1, 0));
		settle(ARCHAEOPTERYX, stats(8, 1, 0.32, 0, 16), new Traits(SoundEvents.PARROT_AMBIENT, SoundEvents.PARROT_HURT, SoundEvents.PARROT_DEATH, 0.8F, Action.BITE, Action.BITE, 0.2, 0));
		settle(GUANLONG, stats(30, 5, 0.34, 0.2, 26), new Traits(SoundEvents.FOX_AGGRO, SoundEvents.HOGLIN_HURT, SoundEvents.HOGLIN_DEATH, 0.7F, Action.BITE, Action.BITE, 0.5, 13));
		settle(DAKOTARAPTOR, stats(50, 8, 0.35, 0.4, 30), new Traits(SoundEvents.HOGLIN_ANGRY, SoundEvents.HOGLIN_HURT, SoundEvents.HOGLIN_DEATH, 1F, Action.BITE, Action.CHARGE, 0.7, 17));
		settle(TROODON, stats(20, 4, 0.36, 0.1, 24), new Traits(SoundEvents.FOX_AMBIENT, SoundEvents.FOX_HURT, SoundEvents.FOX_DEATH, 0.6F, Action.BITE, Action.BITE, 0.4, 10));
		settle(CRYOLOPHOSAURUS, stats(70, 9, 0.32, 0.6, 30), new Traits(SoundEvents.HOGLIN_AMBIENT, SoundEvents.HOGLIN_HURT, SoundEvents.HOGLIN_DEATH, 0.75F, Action.BITE, Action.CHARGE, 1, 18));
		settle(LEAELLYNASAURA, stats(18, 3, 0.34, 0.1, 18), new Traits(SoundEvents.PARROT_AMBIENT, SoundEvents.PARROT_HURT, SoundEvents.PARROT_DEATH, 0.5F, Action.TAIL, Action.TAIL, 0.4, 0));
		settle(RIMECREST, stats(560, 15, 0.3, 1, 64).add(Attributes.ARMOR, 8), new Traits(SoundEvents.RAVAGER_AMBIENT, SoundEvents.RAVAGER_HURT, SoundEvents.ENDER_DRAGON_GROWL, 0.5F, Action.BITE, Action.TAIL, 2, 34));
		settle(PLESIOSAUR, stats(80, 9, 0.5, 0.8, 24), new Traits(Sounds.PLESIOSAUR_SONG, Sounds.PLESIOSAUR_HURT, Sounds.PLESIOSAUR_HURT, 1F, Action.BITE, Action.BITE, 1, 0));
		settle(ICHTHYOSAUR, stats(14, 3, 0.7, 0.1, 16), new Traits(SoundEvents.DOLPHIN_AMBIENT, SoundEvents.DOLPHIN_HURT, SoundEvents.DOLPHIN_DEATH, 0.7F, Action.BITE, Action.BITE, 0.4, 0));
		settle(MOSASAUR, stats(460, 18, 0.6, 1, 64).add(Attributes.ARMOR, 6), new Traits(Sounds.MOSASAUR_CALL, SoundEvents.RAVAGER_HURT, Sounds.MOSASAUR_ROAR, 1F, Action.BITE, Action.BITE, 2.5, 60));
		settle(HARKER, stats(64, 9, 0.33, 0.5, 30), new Traits(Sounds.HARKER_CLICK, Sounds.HARKER_HURT, Sounds.HARKER_SCREAM, 1F, Action.BITE, Action.CHARGE, 0.8, 0));
		settle(DUNKLEOSTEUS, stats(90, 11, 0.6, 0.9, 40).add(Attributes.ARMOR, 8), new Traits(SoundEvents.ELDER_GUARDIAN_AMBIENT, SoundEvents.IRON_GOLEM_HURT, SoundEvents.ELDER_GUARDIAN_DEATH, 0.5F, Action.BITE, Action.BITE, 1.4, 26));
		settle(ARCHELON, stats(140, 8, 0.36, 1, 24).add(Attributes.ARMOR, 10), new Traits(SoundEvents.TURTLE_AMBIENT_LAND, SoundEvents.TURTLE_HURT, SoundEvents.TURTLE_DEATH, 0.45F, Action.BITE, Action.BITE, 1, 0));
		settle(GIANT_SQUID, stats(220, 12, 0.6, 1, 64), new Traits(Sounds.SQUID_CALL, SoundEvents.SQUID_HURT, SoundEvents.SQUID_DEATH, 0.5F, Action.GRAB, Action.GRAB, 3, 30));
		settle(AMMONITE, stats(8, 1, 0.22, 0, 12), new Traits(SoundEvents.TURTLE_SHAMBLE_BABY, SoundEvents.SQUID_HURT, SoundEvents.TURTLE_EGG_BREAK, 1.4F, Action.BITE, Action.BITE, 0.2, 0));
		settle(TRILOBITE, stats(10, 1, 0.2, 0, 12).add(Attributes.ARMOR, 6), new Traits(SoundEvents.SILVERFISH_STEP, SoundEvents.SILVERFISH_HURT, SoundEvents.TURTLE_EGG_BREAK, 0.7F, Action.BITE, Action.BITE, 0.2, 0));
		PayloadTypeRegistry.playS2C().register(com.lostworld.item.PageNote.TYPE, com.lostworld.item.PageNote.CODEC);
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, id("hushed_sea"), SeaGenerator.CODEC);
		Registry.register(BuiltInRegistries.BIOME_SOURCE, id("hushed_sea"), SeaGenerator.Biomes.CODEC);
		PayloadTypeRegistry.playC2S().register(PetOrder.TYPE, PetOrder.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(PetOrder.TYPE, (order, context) -> order.carryOut(context.player()));
		Traits.put(PTERANODON, new Traits(SoundEvents.PHANTOM_AMBIENT, SoundEvents.PHANTOM_HURT, SoundEvents.PHANTOM_DEATH, 0.8F, Action.BITE, Action.BITE, 0, 0));
		FabricDefaultAttributeRegistry.register(PTERANODON, Pteranodon.attributes());
		Landmark.register();
		com.lostworld.world.SeaMark.register();
		CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> LocateCommand.register(dispatcher));

		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, id("lost_world"), FabricItemGroup.builder()
			.title(Component.translatable("itemGroup.lostworld"))
			.icon(() -> new ItemStack(DINO_EGG))
			.displayItems((parameters, output) -> {
				for (Block block : new Block[] {ANCIENT_ICE, ANCIENT_ICE_SLAB, SUNLIT_ICE, SUNBEAM_ICE, ANCIENT_LOG, ANCIENT_WOOD, ANCIENT_LEAVES, FERN_TRUNK, FERN_FRONDS, WITHERED_WOOD, GIANT_FERN, HORSETAIL, DAWN_BLOOM, SNAPPER_PLANT, DINO_EGG,
					AMBERITE_ORE, DEEPSLATE_AMBERITE_ORE, AMBERITE_BLOCK, CRUMBLING_BASALT, ASH_BLOCK, FIRE_VENT, STEAM_VENT, CLEAR_ICE,
					GLOWCAP, DUSKCAP, GLOWCAP_STEM, GLOWWORMS, SPORE_TUFT, CORALS[0], CORALS[1], CORALS[2], PEARL_CLAM, SMOKER, SUNKEN_BRICKS, SUNKEN_TILES, SUNKEN_RELIEF, STONE_EYE, SEAL_STONE, BRONZE_MIRROR, BEAM_LENS,
					BEAST_TRAP, SKELETON_STAND, DISPLAY_CASE, COOLING_LAVA}) {
					output.accept(block);
				}
				Homestead.BLOCKS.forEach(output::accept);
				Glacier.BLOCKS.forEach(output::accept);
				Glacier.ITEMS.forEach(output::accept);
				Expedition.BLOCKS.forEach(output::accept);
				Expedition.ITEMS.forEach(output::accept);
				Eras.BLOCKS.forEach(output::accept);
				Eras.ITEMS.forEach(output::accept);
				Deep.BLOCKS.forEach(output::accept);
				Deep.ITEMS.forEach(output::accept);
				Sky.BLOCKS.forEach(output::accept);
				Sky.ITEMS.forEach(output::accept);
				for (Item item : ITEMS) {
					output.accept(item);
				}
				for (com.lostworld.item.ArmorSets set : com.lostworld.item.ArmorSets.values()) {
					for (Item piece : set.items) {
						output.accept(piece);
					}
				}
				for (EntityType<?> type : FOSSILS) {
					output.accept(SpeciesItem.of(FOSSIL_SKULL, type));
				}
				for (EntityType<?> type : Traits.all()) {
					output.accept(SpeciesItem.of(TROPHY, type));
				}
				for (Item egg : EGGS) {
					output.accept(egg);
				}
			})
			.build());

		ServerLifecycleEvents.SERVER_STARTING.register(server -> {
			Registry<Biome> registry = server.registryAccess().registryOrThrow(Registries.BIOME);
			Map<ResourceKey<Biome>, Holder<Biome>> holders = new HashMap<>();
			for (ResourceKey<Biome> key : List.of(BIOME, MISTY_LAKES, LEANING_STONES, BONE_CHASM, SCORCHED_LANDS, ANCIENT_GLACIER)) {
				holders.put(key, registry.getHolderOrThrow(key));
			}
			biomeHolders = Map.copyOf(holders);
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			com.lostworld.world.Season.tick(server.overworld());
			if (server.getTickCount() % 40 == 0) {
				server.getPlayerList().getPlayers().forEach(LostWorld::pathfinderBonus);
				server.getPlayerList().getPlayers().forEach(SteamVentBlock::bathe);
				Pressure.tick(server.getPlayerList().getPlayers());
			}
			if (server.getTickCount() % 40 == 20) {
				SeaGate.tick(server.overworld());
			}
			if (server.getTickCount() % 10 == 0) {
				Naturalist.tick(server.getPlayerList().getPlayers());
				net.minecraft.server.level.ServerLevel song = server.getLevel(SEA_LEVEL);
				if (song != null) {
					com.lostworld.entity.SeaSong.tick(song);
				}
			}
			if (server.getTickCount() % Population.INTERVAL == 0) {
				Population.tick(server.overworld());
				net.minecraft.server.level.ServerLevel sea = server.getLevel(SEA_LEVEL);
				if (sea != null) {
					Population.sea(sea);
				}
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			biomeHolders = null;
			SeaGate.forget();
			com.lostworld.world.Season.forget();
			Naturalist.forget();
			com.lostworld.entity.SeaSong.forget();
		});
	}

	static AttributeSupplier.Builder stats(double health, double damage, double speed, double steady, double follow) {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, health).add(Attributes.ATTACK_DAMAGE, damage).add(Attributes.ATTACK_KNOCKBACK, damage * 0.12)
			.add(Attributes.MOVEMENT_SPEED, speed).add(Attributes.KNOCKBACK_RESISTANCE, steady).add(Attributes.FOLLOW_RANGE, follow).add(Attributes.STEP_HEIGHT, health > 60 ? 2.1 : 1.1);
	}

	static void settle(EntityType<? extends Mob> type, AttributeSupplier.Builder stats, Traits traits) {
		FabricDefaultAttributeRegistry.register(type, stats);
		Traits.put(type, traits);
	}

	/** The full set shrugs off fire and falls softer. */
	private static void pathfinderBonus(net.minecraft.server.level.ServerPlayer player) {
		if (player.getItemBySlot(EquipmentSlot.HEAD).is(PATHFINDER_HELMET) && player.getItemBySlot(EquipmentSlot.CHEST).is(PATHFINDER_CHESTPLATE)
			&& player.getItemBySlot(EquipmentSlot.LEGS).is(PATHFINDER_LEGGINGS) && player.getItemBySlot(EquipmentSlot.FEET).is(PATHFINDER_BOOTS)) {
			player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100, 0, true, false, true));
			player.addEffect(new MobEffectInstance(MobEffects.JUMP, 100, 0, true, false, true));
		}
	}
}
