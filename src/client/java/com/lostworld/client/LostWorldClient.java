package com.lostworld.client;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

import com.lostworld.LostWorld;
import com.lostworld.client.model.AnkylosaurusLayer;
import com.lostworld.client.model.CryolophosaurusLayer;
import com.lostworld.client.model.LeaellynasauraLayer;
import com.lostworld.client.model.RimecrestLayer;
import com.lostworld.client.model.DiplodocusLayer;
import com.lostworld.client.model.StegosaurusLayer;
import com.lostworld.client.model.KentrosaurusLayer;
import com.lostworld.client.model.IguanodonLayer;
import com.lostworld.client.model.ArchaeopteryxLayer;
import com.lostworld.client.model.GuanlongLayer;
import com.lostworld.client.model.DakotaraptorLayer;
import com.lostworld.client.model.TroodonLayer;
import com.lostworld.client.model.AshfangLayer;
import com.lostworld.client.model.BaryonyxLayer;
import com.lostworld.client.model.BrachiosaurusLayer;
import com.lostworld.client.model.DilophosaurusLayer;
import com.lostworld.client.model.DinoModel;
import com.lostworld.client.model.MammothLayer;
import com.lostworld.client.model.MossMatriarchLayer;
import com.lostworld.client.model.PachycephalosaurusLayer;
import com.lostworld.client.model.PteranodonLayer;
import com.lostworld.client.model.RootmawLayer;
import com.lostworld.client.model.TriceratopsLayer;
import com.lostworld.client.model.TyrannosaurLayer;
import com.lostworld.client.model.TyrannosaurBonesLayer;
import com.lostworld.client.model.TriceratopsBonesLayer;
import com.lostworld.client.model.StegosaurusBonesLayer;
import com.lostworld.client.model.BrachiosaurusBonesLayer;
import com.lostworld.client.model.AnkylosaurusBonesLayer;
import com.lostworld.client.model.DakotaraptorBonesLayer;
import com.lostworld.client.model.PteranodonBonesLayer;
import com.lostworld.client.model.MammothBonesLayer;
import com.lostworld.client.model.PlesiosaurBonesLayer;
import com.lostworld.client.model.MosasaurBonesLayer;
import com.lostworld.client.model.PlesiosaurLayer;
import com.lostworld.client.model.DunkleosteusLayer;
import com.lostworld.client.model.ArchelonLayer;
import com.lostworld.client.model.GiantSquidLayer;
import com.lostworld.client.model.AmmoniteLayer;
import com.lostworld.client.model.TrilobiteLayer;
import com.lostworld.client.model.IchthyosaurLayer;
import com.lostworld.client.model.MosasaurLayer;
import com.lostworld.client.model.HarkerLayer;
import com.lostworld.client.platform.ClientPlatform;
import com.lostworld.entity.Dinosaur;
import com.lostworld.entity.PetOrder;
import com.lostworld.entity.Pteranodon;
import com.lostworld.item.ArmorSets;
import com.lostworld.item.CavernMapItem;
import com.lostworld.item.GuideBookItem;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.world.entity.EntityType;

public final class LostWorldClient {
	/** How each animal is drawn, for whatever else shows one. */
	record Look(ModelLayerLocation layer, ResourceLocation texture, float size, float pace, boolean glows) {
	}

	static final Map<ResourceLocation, Look> LOOKS = new HashMap<>();
	static final Map<ResourceLocation, Look> BONES = new HashMap<>();

	private static void bones(EntityType<?> type, String name, Supplier<LayerDefinition> layer) {
		ModelLayerLocation location = new ModelLayerLocation(LostWorld.id(name + "_bones"), "main");
		ClientPlatform.layer(location, layer);
		Look alive = LOOKS.get(LostWorld.id(name));
		BONES.put(LostWorld.id(name), new Look(location, LostWorld.id("textures/entity/" + name + "_bones.png"), alive.size(), alive.pace(), false));
	}

	/** Size is blocks per 16 model pixels; pace slows the legs of big animals down. */
	private static <T extends Dinosaur> void animal(EntityType<T> type, String name, Supplier<LayerDefinition> layer, float size, float pace, boolean glows) {
		ModelLayerLocation location = new ModelLayerLocation(LostWorld.id(name), "main");
		ClientPlatform.layer(location, layer);
		LOOKS.put(LostWorld.id(name), new Look(location, LostWorld.id("textures/entity/" + name + ".png"), size, pace, glows));
		ClientPlatform.renderer(type, context -> new DinosaurRenderer<>(context, new DinoModel<>(context.bakeLayer(location), pace), name, size, type.getWidth() * 0.6F, glows));
	}

	private LostWorldClient() {
	}

	public static void register() {
		Coats.register();
		ClientPlatform.blocks(RenderType.cutout(), com.lostworld.Homestead.NEST, com.lostworld.Homestead.TROUGH, com.lostworld.Homestead.GONG);
		ClientPlatform.blocks(RenderType.cutout(),
			LostWorld.GIANT_FERN, LostWorld.HORSETAIL, LostWorld.DAWN_BLOOM, LostWorld.SNAPPER_PLANT);
		ClientPlatform.blocks(RenderType.translucent(), LostWorld.CLEAR_ICE);
		BlockEntityRenderers.register(LostWorld.SUNBEAM_ICE_ENTITY, context -> new SunbeamRenderer());

		animal(LostWorld.BRACHIOSAURUS, "brachiosaurus", BrachiosaurusLayer::create, 4.6F, 0.36F, false);
		animal(LostWorld.TRICERATOPS, "triceratops", TriceratopsLayer::create, 2.8F, 0.6F, false);
		animal(LostWorld.ANKYLOSAURUS, "ankylosaurus", AnkylosaurusLayer::create, 2.6F, 0.68F, false);
		animal(LostWorld.PACHYCEPHALOSAURUS, "pachycephalosaurus", PachycephalosaurusLayer::create, 1.9F, 0.7F, false);
		animal(LostWorld.TYRANNOSAUR, "tyrannosaur", TyrannosaurLayer::create, 3.0F, 0.48F, false);
		animal(LostWorld.BARYONYX, "baryonyx", BaryonyxLayer::create, 2.5F, 0.56F, false);
		animal(LostWorld.DILOPHOSAURUS, "dilophosaurus", DilophosaurusLayer::create, 1.8F, 0.7F, false);
		animal(LostWorld.PTERANODON, "pteranodon", PteranodonLayer::create, 3.6F, 1F, false);
		animal(LostWorld.MAMMOTH, "mammoth", MammothLayer::create, 3.0F, 0.6F, false);
		animal(LostWorld.DIPLODOCUS, "diplodocus", DiplodocusLayer::create, 4.2F, 0.36F, false);
		animal(LostWorld.STEGOSAURUS, "stegosaurus", StegosaurusLayer::create, 2.6F, 0.6F, false);
		animal(LostWorld.KENTROSAURUS, "kentrosaurus", KentrosaurusLayer::create, 1.8F, 0.7F, false);
		animal(LostWorld.IGUANODON, "iguanodon", IguanodonLayer::create, 2.4F, 0.56F, false);
		animal(LostWorld.ARCHAEOPTERYX, "archaeopteryx", ArchaeopteryxLayer::create, 0.62F, 1F, false);
		animal(LostWorld.GUANLONG, "guanlong", GuanlongLayer::create, 1.35F, 0.75F, false);
		animal(LostWorld.DAKOTARAPTOR, "dakotaraptor", DakotaraptorLayer::create, 1.7F, 0.7F, false);
		animal(LostWorld.TROODON, "troodon", TroodonLayer::create, 1.1F, 0.85F, false);
		animal(LostWorld.CRYOLOPHOSAURUS, "cryolophosaurus", CryolophosaurusLayer::create, 2.1F, 0.62F, false);
		animal(LostWorld.LEAELLYNASAURA, "leaellynasaura", LeaellynasauraLayer::create, 0.95F, 0.85F, false);
		animal(com.lostworld.Eras.SMILODON, "smilodon", com.lostworld.client.model.SmilodonLayer::create, 1.9F, 0.7F, false);
		animal(com.lostworld.Eras.CAVE_LION, "cave_lion", com.lostworld.client.model.CaveLionLayer::create, 2F, 0.68F, false);
		animal(com.lostworld.Eras.WOOLLY_RHINO, "woolly_rhino", com.lostworld.client.model.WoollyRhinoLayer::create, 2.6F, 0.62F, false);
		animal(com.lostworld.Eras.GIANT_SLOTH, "giant_sloth", com.lostworld.client.model.GiantSlothLayer::create, 2.9F, 0.5F, false);
		animal(com.lostworld.Eras.MEGANEURA, "meganeura", com.lostworld.client.model.MeganeuraLayer::create, 1.2F, 1F, false);
		animal(com.lostworld.Eras.ARTHROPLEURA, "arthropleura", com.lostworld.client.model.ArthropleuraLayer::create, 2.2F, 1F, false);
		animal(com.lostworld.Sky.QUETZALCOATLUS, "quetzalcoatlus", com.lostworld.client.model.QuetzalcoatlusLayer::create, 3.4F, 0.7F, false);
		animal(com.lostworld.Sky.DIMORPHODON, "dimorphodon", com.lostworld.client.model.DimorphodonLayer::create, 1.1F, 1F, false);
		animal(com.lostworld.Sky.STORMCREST, "stormcrest", com.lostworld.client.model.StormcrestLayer::create, 5.6F, 0.6F, true);
		ClientPlatform.renderer(com.lostworld.Sky.WIND_RING, WindRingRenderer::new);
		animal(com.lostworld.Deep.HELICOPRION, "helicoprion", com.lostworld.client.model.HelicoprionLayer::create, 2.4F, 1F, false);
		animal(com.lostworld.Deep.BASILOSAURUS, "basilosaurus", com.lostworld.client.model.BasilosaurusLayer::create, 3F, 1F, false);
		animal(com.lostworld.Deep.ANOMALOCARIS, "anomalocaris", com.lostworld.client.model.AnomalocarisLayer::create, 1.1F, 1F, false);
		ClientPlatform.blocks(RenderType.cutout(), com.lostworld.Sky.ROOT_HAIR, com.lostworld.Sky.RACE_BELL);
		animal(LostWorld.RIMECREST, "rimecrest", RimecrestLayer::create, 4F, 0.44F, true);
		animal(LostWorld.ASHFANG, "ashfang", AshfangLayer::create, 3.4F, 0.45F, true);
		animal(LostWorld.MOSS_MATRIARCH, "moss_matriarch", MossMatriarchLayer::create, 3.2F, 0.48F, true);
		animal(LostWorld.ROOTMAW, "rootmaw", RootmawLayer::create, 2.6F, 1F, true);
		animal(LostWorld.PLESIOSAUR, "plesiosaur", PlesiosaurLayer::create, 2.6F, 1F, false);
		animal(LostWorld.ICHTHYOSAUR, "ichthyosaur", IchthyosaurLayer::create, 1.2F, 1F, false);
		animal(LostWorld.MOSASAUR, "mosasaur", MosasaurLayer::create, 4.2F, 1F, true);
		animal(LostWorld.HARKER, "harker", HarkerLayer::create, 1.9F, 0.7F, false);
		animal(LostWorld.DUNKLEOSTEUS, "dunkleosteus", DunkleosteusLayer::create, 2.6F, 1F, false);
		animal(LostWorld.ARCHELON, "archelon", ArchelonLayer::create, 3.4F, 1F, false);
		animal(LostWorld.GIANT_SQUID, "giant_squid", GiantSquidLayer::create, 4F, 1F, true);
		animal(LostWorld.AMMONITE, "ammonite", AmmoniteLayer::create, 0.9F, 1F, false);
		animal(LostWorld.TRILOBITE, "trilobite", TrilobiteLayer::create, 0.8F, 1.6F, false);
		bones(LostWorld.TYRANNOSAUR, "tyrannosaur", TyrannosaurBonesLayer::create);
		bones(LostWorld.TRICERATOPS, "triceratops", TriceratopsBonesLayer::create);
		bones(LostWorld.STEGOSAURUS, "stegosaurus", StegosaurusBonesLayer::create);
		bones(LostWorld.BRACHIOSAURUS, "brachiosaurus", BrachiosaurusBonesLayer::create);
		bones(LostWorld.ANKYLOSAURUS, "ankylosaurus", AnkylosaurusBonesLayer::create);
		bones(LostWorld.DAKOTARAPTOR, "dakotaraptor", DakotaraptorBonesLayer::create);
		bones(LostWorld.PTERANODON, "pteranodon", PteranodonBonesLayer::create);
		bones(LostWorld.MAMMOTH, "mammoth", MammothBonesLayer::create);
		bones(LostWorld.PLESIOSAUR, "plesiosaur", PlesiosaurBonesLayer::create);
		bones(LostWorld.MOSASAUR, "mosasaur", MosasaurBonesLayer::create);
		ClientPlatform.blocks(RenderType.cutout(), LostWorld.SPORE_TUFT, LostWorld.BEAST_TRAP, LostWorld.DISPLAY_CASE, LostWorld.PEARL_CLAM, LostWorld.BRONZE_MIRROR);
		BlockEntityRenderers.register(LostWorld.BEAM_LENS_ENTITY, context -> new BeamRenderer());
		ClientPlatform.hear(com.lostworld.item.PageNote.TYPE, note -> PageScreen.open(note.page(), note.way()));
		ClientPlatform.blocks(RenderType.translucent(), LostWorld.UNDERTOW);
		BlockEntityRenderers.register(LostWorld.MAELSTROM_ENTITY, context -> new MaelstromRenderer());
		Trophies.register();
		BlockEntityRenderers.register(LostWorld.TROPHY_ENTITY, ExhibitRenderer::new);
		BlockEntityRenderers.register(LostWorld.SKELETON_STAND_ENTITY, ExhibitRenderer::new);
		BlockEntityRenderers.register(LostWorld.DISPLAY_CASE_ENTITY, ExhibitRenderer::new);
		ClientPlatform.renderer(LostWorld.SMOKE_BOMB_ENTITY, ThrownItemRenderer::new);
		ClientPlatform.renderer(LostWorld.SMOKE_CLOUD, NoopRenderer::new);
		ClientPlatform.renderer(LostWorld.BONE_BOAT_ENTITY, BoneBoatRenderer::new);
		for (ArmorSets set : ArmorSets.values()) {
			ClientPlatform.armour(new PathfinderRenderer(set.id), set.items);
		}
		ClientPlatform.onPlayers(GliderLayer::new);
		ClientPlatform.effects(LostWorld.id("hushed_sea"), new Vault());
		ClientPlatform.effects(LostWorld.id("heart"), new Vault());
		ClientPlatform.effects(LostWorld.id("below_abyss"), new Vault());
		ClientPlatform.blocks(RenderType.cutout(), com.lostworld.Deep.TUBE_WORMS, com.lostworld.Deep.GLOW_POLYP);
		ClientPlatform.blocks(RenderType.translucent(), com.lostworld.Deep.RIFT_GATE);
		ClientPlatform.renderer(com.lostworld.Deep.LEVIATHAN, LeviathanRenderer::new);
		ClientPlatform.renderer(com.lostworld.Deep.LEECH, LeechRenderer::new);
		ClientPlatform.renderer(com.lostworld.Deep.CHARIOT, TideChariotRenderer::new);
		ClientPlatform.eachWorldTick(world -> {
			// Everything has moved: whoever stands on a Leviathan goes along with it.
			var player = Minecraft.getInstance().player;
			com.lostworld.entity.Leviathan.SEEN.removeIf(beast -> beast.isRemoved() || beast.level() != world);
			if (player != null) {
				for (var beast : com.lostworld.entity.Leviathan.SEEN) {
					com.lostworld.entity.LeviathanDeck.carry(beast, player);
				}
			}
		});
		ClientPlatform.effects(LostWorld.id("eras"), new Vault());
		ClientPlatform.blocks(RenderType.cutout(), com.lostworld.Eras.CALAMITE);
		ClientPlatform.blocks(RenderType.translucent(), com.lostworld.Eras.GATE);
		ClientPlatform.blocks(RenderType.translucent(), com.lostworld.Glacier.GATE);
		ClientPlatform.blocks(RenderType.cutout(), com.lostworld.Glacier.BRAZIER, com.lostworld.Glacier.HEART_BLOCK);
		ClientPlatform.hear(com.lostworld.world.FateNote.TYPE, note -> Minecraft.getInstance().setScreen(new FateScreen(note.heart())));
		SolidModels.register();
		ClientPlatform.blocks(RenderType.cutout(), com.lostworld.Expedition.BOARD, com.lostworld.Expedition.PYLON);
		BlockEntityRenderers.register(com.lostworld.Expedition.PYLON_ENTITY, context -> new CableRenderer());
		ClientPlatform.renderer(com.lostworld.Expedition.SETTLER, SettlerRenderer::new);
		ClientPlatform.renderer(com.lostworld.Expedition.CABIN, CableCabinRenderer::new);
		ClientPlatform.renderer(com.lostworld.Expedition.BATHYSCAPHE, BathyscapheRenderer::new);
		ClientPlatform.hear(com.lostworld.world.StationNote.TYPE, note -> StationScreen.show(note.data()));
		com.lostworld.entity.Bathyscaphe.helm = () -> {
			var player = Minecraft.getInstance().player;
			if (player == null) {
				return 0;
			}
			return (player.input.jumping ? 1 : 0) | (Minecraft.getInstance().options.keySprint.isDown() ? 2 : 0) | (player.input.up ? 4 : 0) | (player.input.down ? 8 : 0);
		};
		Dinosaur.petScreen = dino -> Minecraft.getInstance().setScreen(new PetScreen(dino));
		Dinosaur.footfall = (dino, weight) -> {
			if (Minecraft.getInstance().player != null) {
				Quake.footfall(dino.distanceTo(Minecraft.getInstance().player), weight);
			}
		};
		ClientPlatform.armour(new PathfinderRenderer("pathfinder"), LostWorld.PATHFINDER_HELMET, LostWorld.PATHFINDER_CHESTPLATE, LostWorld.PATHFINDER_LEGGINGS, LostWorld.PATHFINDER_BOOTS);
		ClientPlatform.renderer(LostWorld.ROPE_ANCHOR, NoopRenderer::new);
		ClientPlatform.renderer(LostWorld.RISING_CHEST, RisingChestRenderer::new);
		ClientPlatform.afterEntities(RopeRenderer::render);
		ClientPlatform.eachTick(Quake::tick);
		Pteranodon.climbing = () -> Minecraft.getInstance().player != null && Minecraft.getInstance().player.input.jumping;
		ClientPlatform.renderer(LostWorld.SPORE_BOMB_ENTITY, ThrownItemRenderer::new);
		GuideBookItem.opener = GuideScreen::open;
		CavernMapItem.opener = MapScreen::open;
		ClientPlatform.hud(Tracker::render);
		ClientPlatform.left(Tracker::clear);
		ClientPlatform.eachTick(Tracker::tick);

		ClientPlatform.eachTick(Weather::tick);
		ClientPlatform.eachTick(Atmosphere::tick);
		ClientPlatform.hear(com.lostworld.world.SeasonNote.TYPE, note -> Weather.hear(note));
		ClientPlatform.eachTick(client -> DistantLand.tick());
	}

	/** No sun, no clouds, and the fog keeps the colour it is given. */
	private static final class Vault extends DimensionSpecialEffects {
		Vault() {
			super(Float.NaN, true, SkyType.NONE, false, false);
		}

		@Override
		public Vec3 getBrightnessDependentFogColor(Vec3 color, float brightness) {
			return color;
		}

		@Override
		public boolean isFoggyAt(int x, int z) {
			return false;
		}
	}
}
