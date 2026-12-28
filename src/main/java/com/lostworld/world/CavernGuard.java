package com.lostworld.world;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.OreFeature;
import net.minecraft.world.level.levelgen.feature.ScatteredOreFeature;
import net.minecraft.world.level.levelgen.feature.SnowAndFreezeFeature;

/**
 * Keeps decorations out of the cavern that are not its own: those which mods add to every biome of the overworld,
 * and those of cave biomes right below or beside it that would spill over. Ores of any mod are welcome in its rock.
 */
public final class CavernGuard {
	private final Cavern cavern;
	private final Map<Long, Cavern.Column> columns = new HashMap<>();

	public CavernGuard(Cavern cavern) {
		this.cavern = cavern;
	}

	public static boolean welcome(Feature<?> feature) {
		return feature instanceof OreFeature || feature instanceof ScatteredOreFeature || feature instanceof SnowAndFreezeFeature;
	}

	public boolean covers(BlockPos pos) {
		if (pos.getY() < Cavern.BOTTOM - 8) {
			return false;
		}
		Cavern.Column c = columns.computeIfAbsent((long) pos.getX() << 32 | pos.getZ() & 0xFFFFFFFFL, key -> cavern.column(pos.getX(), pos.getZ()));
		if (c.shaftDist < 24) {
			return pos.getY() > c.floor - 7 && pos.getY() <= c.roof;
		}
		return c.d < 1 && pos.getY() > c.floor - 7 && pos.getY() < c.ceil + 7;
	}

	/** Implemented by the region a chunk is decorated in, through a mixin. */
	public interface Region {
		void lostworld$guard(CavernGuard guard);

		CavernGuard lostworld$guard();
	}
}
