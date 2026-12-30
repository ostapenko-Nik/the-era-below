package com.lostworld;

import java.util.List;

import com.lostworld.block.RaceBellBlock;
import com.lostworld.block.RootHairBlock;
import com.lostworld.block.WindVentBlock;
import com.lostworld.entity.Dimorphodon;
import com.lostworld.entity.Dinosaur.Action;
import com.lostworld.entity.Quetzalcoatlus;
import com.lostworld.entity.RingRace;
import com.lostworld.entity.Stormcrest;
import com.lostworld.entity.Traits;
import com.lostworld.entity.WindRing;
import com.lostworld.item.AmberiteTier;
import com.lostworld.item.StormLanceItem;
import com.lostworld.item.WindHornItem;
import com.lostworld.world.Cavern;
import com.lostworld.world.Season;
import com.lostworld.world.SkyBuilder;
import com.lostworld.world.SkyShape;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** The sky under the vault: islands, roots, springs of wind, the great flyers and the races between them. */
public final class Sky {
	public static final Block VAULT_ROOT = LostWorld.block("vault_root", new RotatedPillarBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.DARK_OAK_WOOD)));
	public static final Block ROOT_HAIR = LostWorld.block("root_hair", new RootHairBlock(BlockBehaviour.Properties.of().mapColor(MapColor.PODZOL).noCollission().instabreak().sound(SoundType.HANGING_ROOTS).noOcclusion().ignitedByLava().pushReaction(PushReaction.DESTROY)));
	public static final Block WIND_VENT = LostWorld.block("wind_vent", new WindVentBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY).requiresCorrectToolForDrops().strength(1.5F).sound(SoundType.CALCITE)));
	public static final Block RACE_BELL = LostWorld.block("race_bell", new RaceBellBlock(BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(3F).sound(SoundType.COPPER).noOcclusion().lightLevel(s -> 7)));

	public static final EntityType<Quetzalcoatlus> QUETZALCOATLUS = LostWorld.entity("quetzalcoatlus", EntityType.Builder.of(Quetzalcoatlus::new, MobCategory.AMBIENT).sized(4.4F, 4F).clientTrackingRange(14).updateInterval(2));
	public static final EntityType<Dimorphodon> DIMORPHODON = LostWorld.entity("dimorphodon", EntityType.Builder.of(Dimorphodon::new, MobCategory.AMBIENT).sized(1.2F, 1F).clientTrackingRange(10).updateInterval(2));
	public static final EntityType<Stormcrest> STORMCREST = LostWorld.entity("stormcrest", EntityType.Builder.of(Stormcrest::new, MobCategory.MONSTER).sized(4.8F, 4.6F).clientTrackingRange(16).updateInterval(2));
	public static final EntityType<WindRing> WIND_RING = LostWorld.entity("wind_ring", EntityType.Builder.<WindRing>of(WindRing::new, MobCategory.MISC).sized(1F, 1F).noSave().fireImmune().clientTrackingRange(16).updateInterval(20));

	public static final Item STORM_CREST = LostWorld.item("storm_crest", new Item(new Item.Properties().rarity(Rarity.EPIC).fireResistant()));
	public static final Item WIND_HORN = LostWorld.item("wind_horn", new WindHornItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
	public static final Item STORM_LANCE = LostWorld.item("storm_lance", new StormLanceItem(AmberiteTier.INSTANCE, new Item.Properties().rarity(Rarity.EPIC).fireResistant().attributes(SwordItem.createAttributes(AmberiteTier.INSTANCE, 4, -2.8F)
		.withModifierAdded(Attributes.ENTITY_INTERACTION_RANGE, new AttributeModifier(LostWorld.id("lance_reach"), 3, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND))));

	static final List<Block> BLOCKS = List.of(VAULT_ROOT, ROOT_HAIR, WIND_VENT, RACE_BELL);
	static final List<Item> ITEMS = List.of(WIND_HORN, STORM_LANCE, STORM_CREST, LostWorld.egg("quetzalcoatlus", QUETZALCOATLUS, 0xD8CDB4, 0x9A4B2C), LostWorld.egg("dimorphodon", DIMORPHODON, 0x3F4A3A, 0xE0A030), LostWorld.egg("stormcrest", STORMCREST, 0x2A2A44, 0x8CE0FF));

	private Sky() {
	}

	static void register() {
		FabricDefaultAttributeRegistry.register(QUETZALCOATLUS, Quetzalcoatlus.attributes());
		Traits.put(QUETZALCOATLUS, new Traits(SoundEvents.PHANTOM_AMBIENT, SoundEvents.PHANTOM_HURT, SoundEvents.PHANTOM_DEATH, 0.45F, Action.BITE, Action.BITE, 0, 0));
		LostWorld.settle(DIMORPHODON, LostWorld.stats(14, 3, 0.4, 0, 40), new Traits(SoundEvents.PHANTOM_AMBIENT, SoundEvents.PHANTOM_HURT, SoundEvents.PHANTOM_DEATH, 1.7F, Action.BITE, Action.BITE, 0.5, 0));
		LostWorld.settle(STORMCREST, LostWorld.stats(420, 15, 0.3, 1, 90).add(Attributes.ARMOR, 6), new Traits(SoundEvents.PHANTOM_AMBIENT, SoundEvents.ENDER_DRAGON_HURT, SoundEvents.ENDER_DRAGON_GROWL, 0.8F, Action.BITE, Action.BITE, 1, 0));
		ServerTickEvents.END_SERVER_TICK.register(Sky::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			SkyShape.forget();
			SkyBuilder.forget();
			RingRace.forget();
		});
	}

	private static void tick(MinecraftServer server) {
		RingRace.tick(server);
		SkyBuilder.work(server.overworld());
		int now = server.getTickCount();
		if (now % 20 == 5) {
			SkyBuilder.look(server.overworld());
		}
		if (now % 40 == 15) {
			for (ServerPlayer player : server.overworld().players()) {
				visit(player);
			}
		}
	}

	/** Set foot on an island. */
	private static void visit(ServerPlayer player) {
		Cavern cavern = player.onGround() && player.getY() < 90 ? Season.cavern(player.serverLevel(), player.getX(), player.getZ()) : null;
		if (cavern == null) {
			return;
		}
		for (SkyShape.Isle isle : SkyShape.of(cavern).isles) {
			if (isle.to(player.getX(), player.getZ()) < isle.radius && Math.abs(player.getY() - isle.y) < 9) {
				Homestead.award(player, "sky_isle", "done");
			}
		}
	}
}
