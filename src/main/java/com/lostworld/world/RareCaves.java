package com.lostworld.world;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.lostworld.LostWorld;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Room for the cave biomes of Alex's Caves. That mod scatters them over the overworld, six hundred blocks wide and hollowed out by
 * structures as big. One that reaches into a cavern would lose the part inside and be left with a wall cut through it, so
 * it is called off as a whole. Its own maps and /locate ask the same question and lead to those that remain.
 */
public final class RareCaves {
	private static final String RARITY = "com.github.alexmodguy.alexscaves.server.level.biome.ACBiomeRarity";
	private static final String INFO = "com.github.alexmodguy.alexscaves.server.misc.VoronoiGenerator$VoronoiInfo";
	/** Blocks left between the two. */
	private static final int GAP = 48;
	/** Steps in which the outline is followed, in quarts. */
	private static final int STEP = 8;
	private static final int LARGEST = 40000;
	/** (long seed, int x, int z) to what is known about the cave biome there, and that to the place in the pattern it belongs to. */
	private static final MethodHandle ASK;
	private static final MethodHandle PLACE;
	private static final ThreadLocal<Boolean> MEASURING = ThreadLocal.withInitial(() -> false);
	private static volatile Watch watch;

	static {
		MethodHandle ask = null;
		MethodHandle place = null;
		boolean there = FabricLoader.getInstance().isModLoaded("alexscaves");
		try {
			ClassLoader loader = RareCaves.class.getClassLoader();
			Class<?> info = Class.forName(INFO, false, loader);
			MethodHandles.Lookup lookup = MethodHandles.publicLookup();
			ask = lookup.findStatic(Class.forName(RARITY, false, loader), "getRareBiomeInfoForQuad", MethodType.methodType(info, long.class, int.class, int.class))
				.asType(MethodType.methodType(Object.class, long.class, int.class, int.class));
			place = lookup.unreflect(info.getMethod("cellPos")).asType(MethodType.methodType(Object.class, Object.class));
		} catch (ReflectiveOperationException e) {
			ask = null;
			if (there) {
				LostWorld.LOGGER.warn("This version of Alex's Caves is unknown, its cave biomes may run into the caverns of The Era Below", e);
			}
		}
		ASK = ask;
		PLACE = place;
	}

	private record Watch(CavernLocator locator, long seed, Map<Object, Boolean> verdicts) {
	}

	private RareCaves() {
	}

	/** Called for every overworld that is opened, with null if there are no caverns in it. */
	public static void watch(CavernLocator locator, long seed) {
		watch = locator == null ? null : new Watch(locator, seed, new ConcurrentHashMap<>());
	}

	/** Whether this cave biome would come too close to a cavern. Asked for each quart of each chunk. */
	public static boolean crowded(Object info, long seed, int x, int z) {
		Watch now = watch;
		if (now == null || now.seed != seed || ASK == null) {
			return false;
		}
		try {
			Object place = (Object) PLACE.invokeExact(info);
			Boolean known = now.verdicts.get(place);
			if (known == null) {
				if (MEASURING.get()) {
					return false;
				}
				MEASURING.set(true);
				try {
					known = measure(now, place, x, z);
				} finally {
					MEASURING.set(false);
				}
				now.verdicts.put(place, known);
			}
			return known;
		} catch (RuntimeException | Error e) {
			throw e;
		} catch (Throwable e) {
			throw new IllegalStateException(e);
		}
	}

	/** Whether this structure belongs to Alex's Caves, whose caves are made of nothing else. */
	public static boolean carves(Structure structure) {
		ResourceLocation type = BuiltInRegistries.STRUCTURE_TYPE.getKey(structure.type());
		return type != null && type.getNamespace().equals("alexscaves");
	}

	/** Walks over the whole biome, starting from any place in it. */
	private static boolean measure(Watch now, Object place, int startX, int startZ) throws Throwable {
		// The same grid whichever chunk came first.
		int x0 = Math.floorDiv(startX, STEP) * STEP;
		int z0 = Math.floorDiv(startZ, STEP) * STEP;
		Set<Long> seen = new HashSet<>();
		ArrayDeque<int[]> open = new ArrayDeque<>();
		for (int i = -1; i <= 1; i++) {
			for (int j = -1; j <= 1; j++) {
				reach(seen, open, x0 + i * STEP, z0 + j * STEP);
			}
		}
		while (!open.isEmpty() && seen.size() < LARGEST) {
			int[] at = open.poll();
			Object info = (Object) ASK.invokeExact(now.seed, at[0], at[1]);
			if (info == null || !place.equals((Object) PLACE.invokeExact(info))) {
				continue;
			}
			if (now.locator.within(QuartPos.toBlock(at[0]), QuartPos.toBlock(at[1]), GAP)) {
				return true;
			}
			reach(seen, open, at[0] + STEP, at[1]);
			reach(seen, open, at[0] - STEP, at[1]);
			reach(seen, open, at[0], at[1] + STEP);
			reach(seen, open, at[0], at[1] - STEP);
		}
		return false;
	}

	private static void reach(Set<Long> seen, ArrayDeque<int[]> open, int x, int z) {
		if (seen.add((long) x << 32 | z & 0xFFFFFFFFL)) {
			open.add(new int[] {x, z});
		}
	}
}
