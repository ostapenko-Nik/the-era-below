package com.lostworld.client;

import com.lostworld.LostWorld;
import com.lostworld.entity.BoneBoat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.model.BoatModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.vehicle.Boat;

import org.joml.Quaternionf;

/** The shape of an ordinary boat, in bone and hide. */
class BoneBoatRenderer extends EntityRenderer<BoneBoat> {
	private static final ResourceLocation TEXTURE = LostWorld.id("textures/entity/bone_boat.png");
	private final BoatModel model;

	BoneBoatRenderer(EntityRendererProvider.Context context) {
		super(context);
		shadowRadius = 0.8F;
		model = new BoatModel(context.bakeLayer(ModelLayers.createBoatModelName(Boat.Type.OAK)));
	}

	@Override
	public void render(BoneBoat boat, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		pose.pushPose();
		pose.translate(0, 0.375F, 0);
		pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
		float hurt = boat.getHurtTime() - partial;
		float damage = Math.max(0, boat.getDamage() - partial);
		if (hurt > 0) {
			pose.mulPose(Axis.XP.rotationDegrees(Mth.sin(hurt) * hurt * damage / 10 * boat.getHurtDir()));
		}
		float bubble = boat.getBubbleAngle(partial);
		if (!Mth.equal(bubble, 0)) {
			pose.mulPose(new Quaternionf().setAngleAxis(bubble * Mth.DEG_TO_RAD, 1, 0, 1));
		}
		pose.scale(-1.1F, -1, 1.1F);
		pose.mulPose(Axis.YP.rotationDegrees(90));
		model.setupAnim(boat, partial, 0, -0.1F, 0, 0);
		model.renderToBuffer(pose, buffers.getBuffer(model.renderType(TEXTURE)), light, OverlayTexture.NO_OVERLAY);
		if (!boat.isUnderWater()) {
			model.waterPatch().render(pose, buffers.getBuffer(RenderType.waterMask()), light, OverlayTexture.NO_OVERLAY);
		}
		pose.popPose();
		super.render(boat, yaw, partial, pose, buffers, light);
	}

	@Override
	public ResourceLocation getTextureLocation(BoneBoat boat) {
		return TEXTURE;
	}
}
