package com.lostworld.platform;

import java.util.List;
import java.util.Objects;

import com.lostworld.LostWorld;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.registries.ForgeRegistry;
import net.minecraftforge.registries.IForgeRegistry;
import net.minecraftforge.registries.RegisterEvent;
import net.minecraftforge.registries.RegistryManager;

@Mod(LostWorld.ID)
public final class ForgeEntry {
	public ForgeEntry(FMLJavaModLoadingContext context) {
		IEventBus bus = context.getModEventBus();
		Platform.attach(bus);
		Platform.listen(bus, RegisterEvent.class, event -> {
			// Forge has added its own stats by now, and creatures need them.
			if (event.getRegistryKey().equals(Registries.ATTRIBUTE)) {
				register(event.getForgeRegistry());
			}
		});
		if (FMLEnvironment.dist == Dist.CLIENT) {
			com.lostworld.client.platform.ClientPlatform.attach(bus);
		}
	}

	/** Forge opens its registries one after the other. The things of the mod know each other, so all of them are opened at once. */
	private static void register(IForgeRegistry<?> open) {
		List<ForgeRegistry<?>> others = BuiltInRegistries.REGISTRY.keySet().stream().<ForgeRegistry<?>>map(RegistryManager.ACTIVE::getRegistry).filter(Objects::nonNull).filter(one -> one != open).toList();
		others.forEach(ForgeRegistry::unfreeze);
		LostWorld.register();
		Platform.openChannel();
		if (FMLEnvironment.dist == Dist.CLIENT) {
			com.lostworld.client.LostWorldClient.register();
		}
		others.forEach(ForgeRegistry::freeze);
	}
}
