package com.lostworld.client;

import java.lang.reflect.Method;

import com.lostworld.LostWorld;

import net.fabricmc.loader.api.FabricLoader;

/**
 * Distant Horizons draws the land beyond the render distance and turns the haze of the game off for that. Inside of a cavern there is no such land,
 * only its underside, so both are put back while the player is down there. Goes through the public API of that mod, which never touches its settings file.
 */
final class DistantLand {
	private static final String API = "com.seibel.distanthorizons.api.";
	private static boolean present = FabricLoader.getInstance().isModLoaded("distanthorizons");
	private static boolean hidden;

	private DistantLand() {
	}

	static void tick() {
		boolean hide = Atmosphere.strength(1) > (hidden ? 0.3F : 0.5F);
		if (!present || hide == hidden) {
			return;
		}
		try {
			Object configs = Class.forName(API + "DhApi$Delayed").getField("configs").get(null);
			if (configs == null) {
				return;
			}
			Object graphics = call(API + "interfaces.config.IDhApiConfig", configs, "graphics");
			set(call(API + "interfaces.config.client.IDhApiGraphicsConfig", graphics, "renderingEnabled"), hide ? Boolean.FALSE : null);
			Object fog = call(API + "interfaces.config.client.IDhApiGraphicsConfig", graphics, "fog");
			set(call(API + "interfaces.config.client.IDhApiFogConfig", fog, "enableVanillaFog"), hide ? Boolean.TRUE : null);
			hidden = hide;
		} catch (ReflectiveOperationException | LinkageError e) {
			present = false;
			LostWorld.LOGGER.warn("Could not talk to Distant Horizons, its land may show inside of caverns", e);
		}
	}

	private static Object call(String type, Object target, String name) throws ReflectiveOperationException {
		return Class.forName(type).getMethod(name).invoke(target);
	}

	/** Null gives the setting back to the player. */
	private static void set(Object setting, Object value) throws ReflectiveOperationException {
		Class<?> type = Class.forName(API + "interfaces.config.IDhApiConfigValue");
		Method method = value == null ? type.getMethod("clearValue") : type.getMethod("setValue", Object.class);
		if (value == null) {
			method.invoke(setting);
		} else {
			method.invoke(setting, value);
		}
	}
}
