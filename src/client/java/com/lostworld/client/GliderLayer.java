package com.lostworld.client;

import com.lostworld.LostWorld;
import com.lostworld.item.GliderItem;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** The bone glider spread over a player who hangs from it. */
class GliderLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	private static final ResourceLocation TEXTURE = LostWorld.id("textures/entity/glider.png");
	private final ModelPart wings;

	GliderLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		root.addOrReplaceChild("spine", CubeListBuilder.create().texOffs(0, 40).addBox(-1, -1, -9, 2, 2, 20), PartPose.ZERO);
		for (int s = -1; s <= 1; s += 2) {
			boolean left = s > 0;
			PartDefinition inner = root.addOrReplaceChild(left ? "left" : "right", CubeListBuilder.create().mirror(left)
				.texOffs(0, 0).addBox(left ? 0 : -22, 0, -7, 22, 0, 17)
				.texOffs(44, 40).addBox(left ? 0 : -22, -1, -8, 22, 2, 2), PartPose.rotation(0, s * -0.12F, s * -0.2F));
			inner.addOrReplaceChild("tip", CubeListBuilder.create().mirror(left)
				.texOffs(0, 18).addBox(left ? 0 : -20, 0, -7, 20, 0, 14)
				.texOffs(44, 45).addBox(left ? 0 : -20, -1, -8, 20, 2, 2), PartPose.offsetAndRotation(s * 22, 0, 0, 0, s * -0.35F, s * 0.3F));
		}
		wings = LayerDefinition.create(mesh, 128, 64).bakeRoot();
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float walk, float speed, float partial, float age, float yaw, float pitch) {
		if (!GliderItem.gliding(player)) {
			return;
		}
		pose.pushPose();
		pose.translate(0, -0.82, 0);
		pose.mulPose(com.mojang.math.Axis.XP.rotation(-0.08F + 0.03F * Mth.sin(age * 0.12F)));
		pose.mulPose(com.mojang.math.Axis.ZP.rotation(0.04F * Mth.sin(age * 0.07F)));
		wings.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light, OverlayTexture.NO_OVERLAY);
		pose.popPose();
	}
}
