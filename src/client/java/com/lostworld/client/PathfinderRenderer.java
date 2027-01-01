package com.lostworld.client;

import com.lostworld.client.platform.ClientPlatform;
import com.lostworld.LostWorld;
import com.lostworld.client.model.ArmourShapes;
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

/** Draws a set of armour in its own shape on whoever wears it, then all that shines on it once more at full brightness. */
public class PathfinderRenderer implements ClientPlatform.Armour {
	private final ResourceLocation[] skin;
	private final ResourceLocation[] glow;
	private HumanoidModel<LivingEntity> outer;
	private HumanoidModel<LivingEntity> inner;
	private final String set;

	public PathfinderRenderer(String name) {
		set = name;
		skin = new ResourceLocation[] {LostWorld.id("textures/entity/" + name + "_1.png"), LostWorld.id("textures/entity/" + name + "_2.png")};
		glow = new ResourceLocation[] {LostWorld.id("textures/entity/" + name + "_1_glow.png"), LostWorld.id("textures/entity/" + name + "_2_glow.png")};
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, ItemStack stack, LivingEntity entity, EquipmentSlot slot, int light, HumanoidModel<LivingEntity> wearer) {
		if (outer == null) {
			boolean amber = set.equals("pathfinder");
			outer = amber ? PathfinderModel.outer() : ArmourShapes.bake(set, false);
			inner = amber ? PathfinderModel.inner() : ArmourShapes.bake(set, true);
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
