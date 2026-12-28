package com.lostworld.world;

/** Implemented by every biome source through a mixin. */
public interface CavernHost {
	void lostworld$setLocator(CavernLocator locator);

	CavernLocator lostworld$getLocator();
}
