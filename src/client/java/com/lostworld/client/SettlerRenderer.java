package com.lostworld.client;

import com.lostworld.LostWorld;
import com.lostworld.entity.Settler;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/** People of flesh and blood in furs, one skin for each trade. */
class SettlerRenderer extends HumanoidMobRenderer<Settler, PlayerModel<Settler>> {
	private static final ResourceLocation[] SKINS = {LostWorld.id("textures/entity/settler_hunter.png"), LostWorld.id("textures/entity/settler_biologist.png"), LostWorld.id("textures/entity/settler_cartographer.png"),
		LostWorld.id("textures/entity/settler_mechanic.png")};

	SettlerRenderer(EntityRendererProvider.Context context) {
		super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
	}

	@Override
	public ResourceLocation getTextureLocation(Settler settler) {
		return SKINS[Math.clamp(settler.role(), 0, SKINS.length - 1)];
	}
}
