package com.lostworld.shots;

import java.util.Map;
import java.util.TreeMap;

import com.lostworld.world.Cavern;
import com.lostworld.world.CavernHost;
import com.lostworld.world.CavernLocator;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.LevelChunk;

/** Asks the biome source, without generating anything, which biomes of other mods lie how close to the walls of the caverns. */
final class Neighbours {
	private Neighbours() {
	}

	static void scan(ServerLevel level, int cells) {
		BiomeSource source = level.getChunkSource().getGenerator().getBiomeSource();
		CavernLocator locator = ((CavernHost) source).lostworld$getLocator();
		Climate.Sampler sampler = level.getChunkSource().randomState().sampler();
		int crowded = 0;
		int all = 0;
		long columns = 0;
		long foreign = 0;
		long begun = System.nanoTime();
		for (int i = -cells; i <= cells; i++) {
			for (int j = -cells; j <= cells; j++) {
				Cavern cavern = locator.cellAt(i * 3072 + 1500, j * 3072 + 1500);
				Map<String, double[]> found = new TreeMap<>();
				for (int x = -1500; x <= 1500; x += 24) {
					for (int z = -1500; z <= 1500; z += 24) {
						int bx = cavern.centerX + x;
						int bz = cavern.centerZ + z;
						ResourceLocation biome = source.getNoiseBiome(bx >> 2, -10 >> 2, bz >> 2, sampler).unwrapKey().orElseThrow().location();
						columns++;
						if (biome.getNamespace().equals("minecraft") || biome.getNamespace().equals("lostworld")) {
							continue;
						}
						foreign++;
						double wall = cavern.wallDistance(bx, bz);
						double[] at = found.computeIfAbsent(biome.toString(), k -> new double[] {99, 0, 0, 0});
						at[3]++;
						if (wall < at[0]) {
							at[0] = wall;
							at[1] = bx;
							at[2] = bz;
						}
					}
				}
				all++;
				boolean close = found.values().stream().anyMatch(at -> at[0] < 1.06);
				crowded += close ? 1 : 0;
				StringBuilder text = new StringBuilder();
				found.forEach((name, at) -> text.append(String.format(java.util.Locale.ROOT, " %s wall %.2f at %.0f %.0f (%.0f);", name, at[0], at[1], at[2], at[3])));
				System.out.println("SHOT NEIGHBOURS " + (close ? "TOUCH " : "      ") + i + " " + j + " centre " + cavern.centerX + " " + cavern.centerZ + text);
			}
		}
		System.out.printf(java.util.Locale.ROOT, "SHOT NEIGHBOURS touching %d of %d, foreign share %.4f, %.0f ns per question%n", crowded, all, foreign / (double) columns, (System.nanoTime() - begun) / (double) columns);
	}

	static void border(ServerLevel level, int cx, int cz, int radius) {
		CavernLocator locator = ((CavernHost) level.getChunkSource().getGenerator().getBiomeSource()).lostworld$getLocator();
		Cavern cavern = locator.cellAt(cx, cz);
		Map<String, Integer> blocks = new TreeMap<>();
		Map<String, Integer> biomes = new TreeMap<>();
		Map<String, Integer> outside = new TreeMap<>();
		Map<String, Integer> starts = new TreeMap<>();
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int i = -radius; i <= radius; i++) {
			for (int j = -radius; j <= radius; j++) {
				LevelChunk chunk = level.getChunk((cx >> 4) + i, (cz >> 4) + j);
				chunk.getAllStarts().forEach((structure, start) -> {
					if (start.isValid()) {
						starts.merge(level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getKey(structure).toString(), 1, Integer::sum);
					}
				});
				for (int x = 0; x < 16; x += 2) {
					for (int z = 0; z < 16; z += 2) {
						int bx = chunk.getPos().getMinBlockX() + x;
						int bz = chunk.getPos().getMinBlockZ() + z;
						boolean inside = cavern.wallDistance(bx, bz) < 1;
						Cavern.Column c = inside ? cavern.column(bx, bz) : null;
						for (int y = -62; y < 100; y += 2) {
							pos.set(bx, y, bz);
							ResourceLocation block = BuiltInRegistries.BLOCK.getKey(chunk.getBlockState(pos).getBlock());
							if (block.getNamespace().equals("alexscaves")) {
								(inside && y > c.floor - 7 ? blocks : outside).merge(block.getPath(), 1, Integer::sum);
							}
							if (inside) {
								Holder<Biome> wanted = locator.biomeAt((bx & ~3) + 2, (y & ~3) + 2, (bz & ~3) + 2);
								Holder<Biome> real = chunk.getNoiseBiome(bx >> 2, y >> 2, bz >> 2);
								if (wanted != null && wanted != real) {
									biomes.merge(real.unwrapKey().orElseThrow().location().toString(), 1, Integer::sum);
								}
							}
						}
					}
				}
			}
		}
		System.out.println("SHOT BORDER " + cx + " " + cz + " foreign blocks inside " + blocks + " wrong biomes " + biomes);
		System.out.println("SHOT BORDER outside " + outside);
		System.out.println("SHOT BORDER structures " + starts);
	}

	/** What the two mods know of each other's animals, food and armour. */
	static void links(ServerLevel level, net.minecraft.server.level.ServerPlayer player) {
		for (String tag : new String[] {"dinosaurs", "vallumraptor_targets", "subterranodon_flees", "resists_tremorsaurus_roar", "seafloor_denizens"}) {
			var key = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("alexscaves", tag));
			System.out.println("SHOT LINKS " + tag + " " + BuiltInRegistries.ENTITY_TYPE.getTag(key).map(set -> set.stream().map(one -> one.unwrapKey().orElseThrow().location().toString()).toList()).orElse(null));
		}
		for (String tag : new String[] {"unmovable", "nuke_proof", "stops_dinosaur_eggs", "grottoceratops_food_blocks"}) {
			var key = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("alexscaves", tag));
			System.out.println("SHOT LINKS " + tag + " " + BuiltInRegistries.BLOCK.getTag(key).map(set -> set.stream().map(one -> one.unwrapKey().orElseThrow().location().toString()).filter(one -> one.startsWith("lostworld")).toList()).orElse(null));
		}
		var hunter = com.lostworld.LostWorld.TYRANNOSAUR.create(level);
		var grazer = com.lostworld.LostWorld.TRICERATOPS.create(level);
		for (String food : new String[] {"alexscaves:dinosaur_chop", "alexscaves:cooked_dinosaur_chop", "alexscaves:dinosaur_nugget", "alexscaves:tree_star", "alexscaves:curly_fern", "alexscaves:fiddlehead", "minecraft:beef", "minecraft:wheat", "minecraft:oak_leaves", "lostworld:horsetail"}) {
			var stack = new net.minecraft.world.item.ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(food)));
			System.out.println("SHOT LINKS food " + food + " there " + !stack.isEmpty() + " hunter " + hunter.eats(stack) + " grazer " + grazer.eats(stack));
		}
	}
}
