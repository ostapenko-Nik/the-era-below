package com.lostworld.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

/** Pitches camps where the robot asks for them. */
public final class CampShow {
	private CampShow() {
	}

	public static void show(ServerLevel level, BlockPos at, int n) {
		Camp.Style[] styles = Camp.Style.values();
		ChunkPos.rangeClosed(new ChunkPos(at), 1).forEach(pos -> {
			Camp camp = new Camp(level.getChunk(pos.x, pos.z), 40 + n * 7L, at.getX(), at.getY(), at.getZ(), Direction.SOUTH, styles[n % styles.length]);
			if (n % 5 == 4) {
				camp.bivouac("explorer_camp", true);
			} else {
				camp.pitch("explorer_camp");
			}
		});
		for (BlockPos pos : BlockPos.betweenClosed(at.offset(-9, -5, -9), at.offset(9, 9, 9))) {
			level.getChunkSource().blockChanged(pos.immutable());
		}
	}
}
