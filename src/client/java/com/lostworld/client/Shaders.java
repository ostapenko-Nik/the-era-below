package com.lostworld.client;

import java.lang.reflect.Method;

import com.lostworld.LostWorld;

import net.fabricmc.loader.api.FabricLoader;

/** Asks Iris, if it is there, what it is drawing. Goes through reflection, so the mod neither needs nor ships it. */
final class Shaders {
	private static Object iris;
	private static Method shadows;

	static {
		if (FabricLoader.getInstance().isModLoaded("iris")) {
			try {
				Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
				iris = api.getMethod("getInstance").invoke(null);
				shadows = api.getMethod("isRenderingShadowPass");
			} catch (ReflectiveOperationException | LinkageError e) {
				LostWorld.LOGGER.warn("Iris is installed but its API is not the expected one, light shafts may cast shadows", e);
				iris = null;
			}
		}
	}

	private Shaders() {
	}

	/** Whether the world is being drawn from the sun's side, to find out what throws shadows. */
	static boolean shadowPass() {
		if (iris == null) {
			return false;
		}
		try {
			return (boolean) shadows.invoke(iris);
		} catch (ReflectiveOperationException e) {
			iris = null;
			return false;
		}
	}
}
