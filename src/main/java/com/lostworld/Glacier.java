package com.lostworld;

import java.util.List;
import java.util.Map;

import com.lostworld.block.GlacierBrazierBlock;
import com.lostworld.block.GlacierGateBlock;
import com.lostworld.block.GlacierHeartBlock;
import com.lostworld.block.RimeMawBlock;
import com.lostworld.block.RimeMawEntity;
import com.lostworld.block.RimeSealBlock;
import com.lostworld.block.SignReliefBlock;
import com.lostworld.block.SignTileBlock;
import com.lostworld.block.TabletBlock;
import com.lostworld.item.GlacierKeyItem;
import com.lostworld.item.LivingEmberItem;
import com.lostworld.item.WinterHeartItem;
import com.lostworld.world.Fate;
import com.lostworld.world.FateNote;
import com.lostworld.world.HeartGenerator;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** Everything that belongs to the temple under the ice: its key, its stones, and what becomes of the cavern afterwards. */
public final class Glacier {
	public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION, LostWorld.id("heart"));
	public static final ResourceKey<Biome> HEART = ResourceKey.create(Registries.BIOME, LostWorld.id("heart_of_ice"));
	public static final ResourceKey<Biome> THAW = ResourceKey.create(Registries.BIOME, LostWorld.id("thawed_vale"));

	public static final Block BRICKS = LostWorld.block("rime_bricks", new Block(stone()));
	public static final Block TILES = LostWorld.block("rime_tiles", new Block(stone()));
	public static final Block LAMP = LostWorld.block("rime_lamp", new Block(stone().lightLevel(s -> 14)));
	public static final Block SEAL = LostWorld.block("rime_seal", new RimeSealBlock(eternal().lightLevel(s -> 5)));
	public static final Block RELIEF = LostWorld.block("sign_relief", new SignReliefBlock(stone().lightLevel(s -> 8)));
	public static final Block SIGN_TILE = LostWorld.block("sign_tile", new SignTileBlock(eternal().lightLevel(s -> s.getValue(SignTileBlock.OPEN) ? 0 : 4).noOcclusion().dynamicShape()));
	public static final Block MAW = LostWorld.block("rime_maw", new RimeMawBlock(eternal().lightLevel(s -> 6)));
	public static final Block BRAZIER = LostWorld.block("glacier_brazier", new GlacierBrazierBlock(stone().noOcclusion().lightLevel(s -> s.getValue(GlacierBrazierBlock.LIT) ? 15 : 0)));
	public static final Block TABLET = LostWorld.block("rime_tablet", new TabletBlock(eternal().lightLevel(s -> 7)));
	public static final Block HEART_BLOCK = LostWorld.block("glacier_heart", new GlacierHeartBlock(eternal().noOcclusion().lightLevel(s -> 15)));
	public static final Block GATE = LostWorld.bare("glacier_gate", new GlacierGateBlock(BlockBehaviour.Properties.of().mapColor(MapColor.ICE).noCollission().strength(-1, 3600000).noLootTable().noOcclusion()
		.lightLevel(s -> 12).pushReaction(PushReaction.BLOCK).sound(SoundType.GLASS)));
	public static final BlockEntityType<RimeMawEntity> MAW_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, LostWorld.id("rime_maw"), BlockEntityType.Builder.of(RimeMawEntity::new, MAW).build(null));

	public static final Item ROOT_SHARD = shard("root_shard");
	public static final Item MOSS_SHARD = shard("moss_shard");
	public static final Item EMBER_SHARD = shard("ember_shard");
	public static final Item TIDE_SHARD = shard("tide_shard");
	public static final Item KEY = LostWorld.item("glacier_key", new GlacierKeyItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
	public static final Item WINTER_HEART = LostWorld.item("winter_heart", new WinterHeartItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
	public static final Item LIVING_EMBER = LostWorld.item("living_ember", new LivingEmberItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));

	/** For the creative tab. */
	static final List<Block> BLOCKS = List.of(BRICKS, TILES, LAMP, RELIEF, BRAZIER, SEAL, SIGN_TILE, MAW, TABLET, HEART_BLOCK);
	static final List<Item> ITEMS = List.of(ROOT_SHARD, MOSS_SHARD, EMBER_SHARD, TIDE_SHARD, KEY, WINTER_HEART, LIVING_EMBER);
	/** Which victory brings which part of the key: the advancement, its criterion in ours, the part. */
	private static final Map<String, Item> PARTS = Map.of("rootmaw", ROOT_SHARD, "matriarch", MOSS_SHARD, "ashfang", EMBER_SHARD, "mosasaur", TIDE_SHARD);

	private Glacier() {
	}

	private static Item shard(String name) {
		return LostWorld.item(name, new Item(new Item.Properties().stacksTo(16).rarity(Rarity.RARE).fireResistant()));
	}

	private static BlockBehaviour.Properties stone() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.ICE).requiresCorrectToolForDrops().strength(28F, 1200F).sound(SoundType.DEEPSLATE_TILES);
	}

	private static BlockBehaviour.Properties eternal() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.ICE).strength(-1, 3600000).noLootTable().sound(SoundType.DEEPSLATE_TILES).pushReaction(PushReaction.BLOCK);
	}

	static void register() {
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, LostWorld.id("heart"), HeartGenerator.CODEC);
		PayloadTypeRegistry.playS2C().register(FateNote.TYPE, FateNote.CODEC);
		PayloadTypeRegistry.playC2S().register(FateNote.TYPE, FateNote.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(FateNote.TYPE, (note, context) -> Fate.choose(context.player(), note));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			Fate.tick(server.overworld());
			if (server.getTickCount() % 40 == 13) {
				server.getPlayerList().getPlayers().forEach(Glacier::parts);
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> Fate.forget());
	}

	/** Whoever has beaten one of the four lords holds a part of the key, also for victories from before the temple was known. */
	private static void parts(ServerPlayer player) {
		PARTS.forEach((lord, part) -> {
			AdvancementHolder won = player.server.getAdvancements().get(LostWorld.id(lord));
			AdvancementHolder own = player.server.getAdvancements().get(LostWorld.id("glacier_key"));
			if (won != null && own != null && player.getAdvancements().getOrStartProgress(won).isDone() && player.getAdvancements().award(own, lord)) {
				ItemStack stack = new ItemStack(part);
				if (!player.getInventory().add(stack)) {
					player.drop(stack, false);
				}
				player.displayClientMessage(Component.translatable("gui.lostworld.shard", part.getDescription()), true);
				player.playNotifySound(SoundEvents.AMETHYST_BLOCK_RESONATE, player.getSoundSource(), 1.4F, 0.7F);
			}
		});
	}
}
