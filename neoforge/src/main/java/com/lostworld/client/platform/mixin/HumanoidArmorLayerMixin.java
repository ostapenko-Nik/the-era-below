package com.lostworld.client.platform.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.lostworld.client.platform.ClientPlatform;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** Sets of the mod are drawn by their own renderer. */
@Mixin(HumanoidArmorLayer.class)
abstract class HumanoidArmorLayerMixin<T extends LivingEntity, M extends HumanoidModel<T>, A extends HumanoidModel<T>> extends RenderLayer<T, M> {
	private HumanoidArmorLayerMixin(RenderLayerParent<T, M> parent) {
		super(parent);
	}

	@SuppressWarnings("unchecked")
	@Inject(method = "renderArmorPiece(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;ILnet/minecraft/client/model/HumanoidModel;FFFFFF)V",
		at = @At("HEAD"), cancellable = true)
	private void lostworld$armour(PoseStack pose, MultiBufferSource buffers, T wearer, EquipmentSlot slot, int light, A model, float walk, float speed, float partial, float age, float yaw, float pitch, CallbackInfo info) {
		ItemStack stack = wearer.getItemBySlot(slot);
		ClientPlatform.Armour armour = ClientPlatform.ARMOUR.get(stack.getItem());
		if (armour != null) {
			armour.render(pose, buffers, stack, wearer, slot, light, (HumanoidModel<LivingEntity>) getParentModel());
			info.cancel();
		}
	}
}
