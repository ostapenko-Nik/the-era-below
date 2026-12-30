package com.lostworld.entity;

/** Anything that flies on skin stretched from a finger. */
public interface Winged {
	Wings wings();

	/** How much higher the body stands on its legs than it hangs in the air, in pixels of the model. */
	default float rise() {
		return 3.4F;
	}
}
