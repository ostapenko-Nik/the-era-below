package com.lostworld.client;

import com.lostworld.client.platform.ClientPlatform;
import com.lostworld.LostWorld;
import com.lostworld.client.model.PathfinderModel;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** Draws the Pathfinder set, or one cut to the same pattern, on whoever wears it, then its crystals once more at full brightness. */
public class PathfinderRenderer implements ClientPlatform.Armour {
	private final ResourceLocation[] skin;
	private final ResourceLocation[] glow;
	private HumanoidModel<LivingEntity> outer;
	private HumanoidModel<LivingEntity> inner;

	/** What a set leaves out of the common pattern: a rider wears no spikes, a shadow hardly any metal. */
	private final java.util.List<String> without;

	public PathfinderRenderer(String name) {
		without = switch (name) {
			case "shadow" -> java.util.List.of("crest1", "crest2", "crest3", "brow", "gem", "breast", "spine0", "spine1", "spine2", "spike1", "spike2", "lame", "toe", "tasset", "bracer");
			case "rider" -> java.util.List.of("crest1", "crest2", "crest3", "spine0", "spine1", "spine2", "spike1", "spike2", "lame", "cheek_r", "cheek_l", "gem");
			case "firewalker" -> java.util.List.of("crest1", "crest3", "spine0", "spine2");
			default -> java.util.List.of();
		};
		skin = new ResourceLocation[] {LostWorld.id("textures/entity/" + name + "_1.png"), LostWorld.id("textures/entity/" + name + "_2.png")};
		glow = new ResourceLocation[] {LostWorld.id("textures/entity/" + name + "_1_glow.png"), LostWorld.id("textures/entity/" + name + "_2_glow.png")};
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, ItemStack stack, LivingEntity entity, EquipmentSlot slot, int light, HumanoidModel<LivingEntity> wearer) {
		if (outer == null) {
			outer = PathfinderModel.outer();
			inner = PathfinderModel.inner();
			for (HumanoidModel<LivingEntity> one : java.util.List.of(outer, inner)) {
				for (var part : java.util.List.of(one.head, one.body, one.rightArm, one.leftArm, one.rightLeg, one.leftLeg)) {
					for (String name : without) {
						if (part.hasChild(name)) {
							part.getChild(name).visible = false;
						}
					}
				}
			}
		}
		int layer = slot == EquipmentSlot.LEGS ? 1 : 0;
		HumanoidModel<LivingEntity> model = layer == 1 ? inner : outer;
		wearer.copyPropertiesTo(model);
		model.setAllVisible(false);
		model.head.visible = slot == EquipmentSlot.HEAD;
		model.body.visible = slot == EquipmentSlot.CHEST || slot == EquipmentSlot.LEGS;
		model.rightArm.visible = model.leftArm.visible = slot == EquipmentSlot.CHEST;
		model.rightLeg.visible = model.leftLeg.visible = slot == EquipmentSlot.LEGS || slot == EquipmentSlot.FEET;
		model.renderToBuffer(pose, ItemRenderer.getArmorFoilBuffer(buffers, RenderType.armorCutoutNoCull(skin[layer]), stack.hasFoil()), light, OverlayTexture.NO_OVERLAY);
		model.renderToBuffer(pose, buffers.getBuffer(RenderType.armorCutoutNoCull(glow[layer])), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
	}
}
