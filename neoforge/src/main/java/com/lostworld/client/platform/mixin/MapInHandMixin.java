package com.lostworld.client.platform.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.lostworld.item.CavernMapItem;

import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;

/** Maps of the caverns are held and drawn like any other map. */
@Mixin(ItemInHandRenderer.class)
abstract class MapInHandMixin {
	@WrapOperation(method = "renderArmWithItem", at = @At(value = "CONSTANT", args = "classValue=net/minecraft/world/item/MapItem"))
	private boolean lostworld$map(Object item, Operation<Boolean> original, @Local(argsOnly = true) ItemStack stack) {
		return original.call(item) || item instanceof CavernMapItem && stack.has(DataComponents.MAP_ID);
	}
}
