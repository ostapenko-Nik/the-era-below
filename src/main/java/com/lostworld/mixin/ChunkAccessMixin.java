package com.lostworld.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import com.lostworld.world.CavernChunk;

import net.minecraft.world.level.chunk.ChunkAccess;

@Mixin(ChunkAccess.class)
abstract class ChunkAccessMixin implements CavernChunk {
	@Unique
	private boolean lostworld$built;

	@Override
	public boolean lostworld$begin() {
		boolean first = !lostworld$built;
		lostworld$built = true;
		return first;
	}
}
