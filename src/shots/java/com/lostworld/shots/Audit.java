package com.lostworld.shots;

import java.util.Map;
import java.util.TreeMap;

import com.lostworld.LostWorld;
import com.lostworld.world.Cavern;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/** Generates a sample of a cavern and says what in it is not of this mod: blocks, biomes, structures, animals, features. */
final class Audit {
	private Audit() {
	}

	static void run(ServerLevel level, Cavern cavern, int step) {
		Map<String, Integer> air = new TreeMap<>();
		Map<String, String> where = new TreeMap<>();
		Map<String, Integer> rock = new TreeMap<>();
		Map<String, Integer> ice = new TreeMap<>();
		Map<String, Integer> biomes = new TreeMap<>();
		Map<String, Integer> structures = new TreeMap<>();
		int chunks = 0;
		int wrong = 0;
		long time = System.nanoTime();
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int dx = -624; dx <= 624; dx += step) {
			for (int dz = -624; dz <= 624; dz += step) {
				int x0 = cavern.centerX + dx;
				int z0 = cavern.centerZ + dz;
				if (cavern.wallDistance(x0, z0) > 0.9) {
					continue;
				}
				LevelChunk chunk = level.getChunk(x0 >> 4, z0 >> 4);
				chunks++;
				for (Map.Entry<net.minecraft.world.level.levelgen.structure.Structure, it.unimi.dsi.fastutil.longs.LongSet> reference : chunk.getAllReferences().entrySet()) {
					for (long at : reference.getValue()) {
						StructureStart start = level.getChunk(net.minecraft.world.level.ChunkPos.getX(at), net.minecraft.world.level.ChunkPos.getZ(at), ChunkStatus.STRUCTURE_STARTS).getStartForStructure(reference.getKey());
						if (start != null && start.isValid() && start.getBoundingBox().intersects(chunk.getPos().getMinBlockX(), chunk.getPos().getMinBlockZ(), chunk.getPos().getMaxBlockX(), chunk.getPos().getMaxBlockZ())) {
							structures.merge(level.registryAccess().registryOrThrow(Registries.STRUCTURE).getKey(reference.getKey()) + " at " + start.getChunkPos().getMiddleBlockX() + " " + start.getChunkPos().getMiddleBlockZ(), 1, Integer::sum);
						}
					}
				}
				for (int x = chunk.getPos().getMinBlockX(); x <= chunk.getPos().getMaxBlockX(); x++) {
					for (int z = chunk.getPos().getMinBlockZ(); z <= chunk.getPos().getMaxBlockZ(); z++) {
						Cavern.Column c = cavern.column(x, z);
						if (c.d > 0.9) {
							continue;
						}
						for (int y = Cavern.BOTTOM - 4; y < c.roof + 40; y++) {
							String id = BuiltInRegistries.BLOCK.getKey(chunk.getBlockState(pos.set(x, y, z)).getBlock()).toString();
							Map<String, Integer> part = y > c.floor + 1 && y < c.ceil - 1 ? air : y <= c.floor + 1 ? rock : ice;
							part.merge(id, 1, Integer::sum);
							if (part != rock && !id.startsWith("lostworld")) {
								where.putIfAbsent((part == air ? "air " : "ice ") + id, x + " " + y + " " + z);
							}
						}
						int y = (int) (c.floor + c.ceil) / 2;
						if (y > c.floor + 4 && y < c.ceil - 4) {
							Holder<Biome> stored = level.getBiome(pos.set(x, y, z));
							biomes.merge(stored.unwrapKey().orElseThrow().location().toString(), 1, Integer::sum);
							Holder<Biome> asked = level.getUncachedNoiseBiome(x >> 2, y >> 2, z >> 2);
							if (!asked.is(LostWorld.CAVERN)) {
								wrong++;
							}
						}
					}
				}
			}
		}
		System.out.println("SHOT AUDIT chunks " + chunks + " ms each " + (System.nanoTime() - time) / 1000000 / Math.max(1, chunks));
		print("air", air, where);
		print("ice", ice, where);
		print("rock", rock, where);
		System.out.println("SHOT AUDIT biomes " + biomes + " source disagrees " + wrong);
		System.out.println("SHOT AUDIT structures " + structures);
		for (Holder<Biome> biome : level.registryAccess().registryOrThrow(Registries.BIOME).getTagOrEmpty(LostWorld.CAVERN)) {
			StringBuilder foreign = new StringBuilder();
			biome.value().getGenerationSettings().features().forEach(set -> set.forEach(feature -> feature.unwrapKey().ifPresent(key -> {
				if (!key.location().getPath().startsWith("ore_") || !key.location().getNamespace().equals("minecraft")) {
					foreign.append(' ').append(key.location());
				}
			})));
			StringBuilder mobs = new StringBuilder();
			for (net.minecraft.world.entity.MobCategory category : net.minecraft.world.entity.MobCategory.values()) {
				biome.value().getMobSettings().getMobs(category).unwrap().forEach(spawn -> mobs.append(' ').append(BuiltInRegistries.ENTITY_TYPE.getKey(spawn.type)).append(':').append(spawn.getWeight()));
			}
			System.out.println("SHOT AUDIT " + biome.unwrapKey().orElseThrow().location() + " features" + foreign + " | mobs" + mobs);
		}
		Map<String, Integer> alive = new TreeMap<>();
		for (Entity entity : level.getAllEntities()) {
			if (cavern.wallDistance(entity.getBlockX(), entity.getBlockZ()) < 1) {
				alive.merge(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString(), 1, Integer::sum);
			}
		}
		System.out.println("SHOT AUDIT alive " + alive);
	}

	private static void print(String name, Map<String, Integer> found, Map<String, String> where) {
		StringBuilder own = new StringBuilder();
		StringBuilder other = new StringBuilder();
		found.forEach((id, count) -> {
			if (id.startsWith("lostworld") || id.startsWith("minecraft")) {
				own.append(' ').append(id.substring(id.indexOf(':') + 1)).append('=').append(count);
			} else {
				other.append(' ').append(id).append('=').append(count).append('@').append(where.getOrDefault(name + " " + id, ""));
			}
		});
		System.out.println("SHOT AUDIT " + name + " FOREIGN" + other);
		System.out.println("SHOT AUDIT " + name + " known" + own);
	}
}
