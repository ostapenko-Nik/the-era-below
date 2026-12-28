package com.lostworld.client;

/** Implemented by the light texture through a mixin. */
public interface CavernLight {
	/** Adds the glow of the cavern if the last update of the texture went without it, because another mod has done that update its own way. */
	void lostworld$catchUp(float partialTick);
}
