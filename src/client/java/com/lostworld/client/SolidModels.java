package com.lostworld.client;

import com.lostworld.LostWorld;
import com.mojang.blaze3d.vertex.PoseStack;

import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Vehicles that are built like block models, so that they can wear the textures of blocks. */
final class SolidModels {
	static final ResourceLocation CABIN = LostWorld.id("entity/cable_cabin");
	static final ResourceLocation CRAFT = LostWorld.id("entity/bathyscaphe");
	static final ResourceLocation GLASS = LostWorld.id("entity/bathyscaphe_glass");
	static final ResourceLocation SCREW = LostWorld.id("entity/bathyscaphe_screw");
	static final ResourceLocation INSIDE = LostWorld.id("entity/bathyscaphe_inside");
	static final ResourceLocation NEEDLE = LostWorld.id("entity/bathyscaphe_needle");
	static final ResourceLocation LEVER = LostWorld.id("entity/bathyscaphe_lever");

	static final ResourceLocation CHARIOT = LostWorld.id("entity/tide_chariot");
	static final ResourceLocation CHARIOT_GLASS = LostWorld.id("entity/tide_chariot_glass");

	/** A model may be three blocks wide at most; these are drawn larger than they are written. */
	private static final float SCALE = 1.5F;

	private SolidModels() {
	}

	static void register() {
		ModelLoadingPlugin.register(context -> context.addModels(CABIN, CRAFT, GLASS, SCREW, INSIDE, NEEDLE, LEVER, CHARIOT, CHARIOT_GLASS));
	}

	/** The middle of the model block stands at the origin. */
	static void render(ResourceLocation model, PoseStack pose, MultiBufferSource buffers, boolean clear, int light) {
		Minecraft client = Minecraft.getInstance();
		var baked = client.getModelManager().getModel(model);
		if (baked == null) {
			return;
		}
		pose.pushPose();
		pose.scale(SCALE, SCALE, SCALE);
		pose.translate(-0.5, 0, -0.5);
		RenderType type = clear ? Sheets.translucentCullBlockSheet() : Sheets.cutoutBlockSheet();
		client.getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(type), null, baked, 1, 1, 1, light, OverlayTexture.NO_OVERLAY);
		pose.popPose();
	}
}
