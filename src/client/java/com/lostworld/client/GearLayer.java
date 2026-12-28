package com.lostworld.client;

import com.lostworld.LostWorld;
import com.lostworld.client.model.DinoModel;
import com.lostworld.entity.Bond;
import com.lostworld.entity.Dinosaur;
import com.lostworld.entity.Seat;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Saddle, bags and barding of a tame animal. The barding is a second skin; the rest sits on the back wherever the species has room for it. */
class GearLayer<T extends Dinosaur> extends RenderLayer<T, DinoModel<T>> {
	private static final ResourceLocation TACK = LostWorld.id("textures/entity/tack.png");
	private static ModelPart saddle;
	private static ModelPart bags;
	private final ResourceLocation barding;

	GearLayer(RenderLayerParent<T, DinoModel<T>> parent, ResourceLocation barding) {
		super(parent);
		this.barding = barding;
	}

	/** Made for a back twelve pixels wide; the origin is the top of the back. */
	private static void build() {
		MeshDefinition mesh = new MeshDefinition();
		mesh.getRoot().addOrReplaceChild("saddle", CubeListBuilder.create()
			.texOffs(0, 0).addBox(-6.5F, -0.7F, -5, 13, 2, 11)
			.texOffs(0, 13).addBox(-3.5F, -2, -3.4F, 7, 2, 7)
			.texOffs(28, 13).addBox(-2.5F, -4.2F, -4.4F, 5, 3, 1)
			.texOffs(28, 17).addBox(-3.5F, -4.6F, 3.4F, 7, 4, 1)
			.texOffs(0, 22).addBox(-6.9F, 0.8F, -1.5F, 1, 9, 3)
			.texOffs(0, 22).mirror().addBox(5.9F, 0.8F, -1.5F, 1, 9, 3), PartPose.ZERO);
		mesh.getRoot().addOrReplaceChild("bags", CubeListBuilder.create()
			.texOffs(0, 36).addBox(-10, 1, 6, 4, 8, 7)
			.texOffs(0, 36).mirror().addBox(6, 1, 6, 4, 8, 7)
			.texOffs(22, 36).addBox(-7, -0.6F, 7.4F, 14, 1, 4)
			.texOffs(22, 41).addBox(-5, -3.4F, 7, 10, 3, 5), PartPose.ZERO);
		ModelPart root = LayerDefinition.create(mesh, 64, 64).bakeRoot();
		saddle = root.getChild("saddle");
		bags = root.getChild("bags");
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity, float walk, float speed, float partial, float age, float yaw, float pitch) {
		Bond bond = entity.bond();
		if (entity.isInvisible() || !bond.wears(Bond.SADDLE | Bond.BAGS | Bond.ARMOR)) {
			return;
		}
		if (bond.wears(Bond.ARMOR)) {
			getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(barding)), light, OverlayTexture.NO_OVERLAY);
		}
		Seat seat = Seat.of(entity.getType());
		if (seat == null || !bond.wears(Bond.SADDLE | Bond.BAGS)) {
			return;
		}
		if (saddle == null) {
			build();
		}
		pose.pushPose();
		getParentModel().root().translateAndRotate(pose);
		getParentModel().body().translateAndRotate(pose);
		pose.translate(0, seat.y() / 16, seat.z() / 16);
		// As wide as the back, but the seat keeps a size that fits a player.
		float wide = seat.width() / 12;
		float even = Math.max(Math.min(wide, 1.15F), 2.1F / seat.size());
		pose.scale(wide, even, even);
		var buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(TACK));
		if (bond.wears(Bond.SADDLE)) {
			saddle.render(pose, buffer, light, OverlayTexture.NO_OVERLAY);
		}
		if (bond.wears(Bond.BAGS)) {
			bags.render(pose, buffer, light, OverlayTexture.NO_OVERLAY);
		}
		pose.popPose();
	}
}
