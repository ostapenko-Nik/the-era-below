package com.lostworld.client.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.lostworld.item.GliderItem;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;

/** Both hands on the bar of the bone glider, legs trailing. Runs inside the player model, before it lines up the sleeves. */
@Mixin(HumanoidModel.class)
abstract class HumanoidModelMixin {
	@Shadow
	@Final
	public ModelPart rightArm;
	@Shadow
	@Final
	public ModelPart leftArm;
	@Shadow
	@Final
	public ModelPart rightLeg;
	@Shadow
	@Final
	public ModelPart leftLeg;

	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void lostworld$glide(LivingEntity entity, float walk, float speed, float age, float yaw, float pitch, CallbackInfo info) {
		if (GliderItem.gliding(entity)) {
			rightArm.xRot = leftArm.xRot = -2.95F;
			rightArm.yRot = leftArm.yRot = 0;
			rightArm.zRot = -0.22F;
			leftArm.zRot = 0.22F;
			rightLeg.xRot = 0.45F + 0.08F * (float) Math.sin(age * 0.15F);
			leftLeg.xRot = 0.55F - 0.08F * (float) Math.sin(age * 0.15F);
		}
	}
}
