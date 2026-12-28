package com.lostworld.world;

/** Implemented by chunks through a mixin. */
public interface CavernChunk {
	/** True for the first call only: a cavern is built into a chunk once, whichever hook comes first. */
	boolean lostworld$begin();
}
