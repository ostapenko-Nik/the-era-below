package com.lostworld.client.model;

import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.world.entity.LivingEntity;

/** The Pathfinder set: the usual armour shell with raised amberite plates and crystals. Its skins are painted by tools/content.py. */
public final class PathfinderModel {
	private PathfinderModel() {
	}

	public static HumanoidModel<LivingEntity> outer() {
		MeshDefinition mesh = HumanoidArmorModel.createBodyLayer(new CubeDeformation(1));
		PartDefinition root = mesh.getRoot();
		PartDefinition head = root.getChild("head");
		head.addOrReplaceChild("brow", CubeListBuilder.create().texOffs(0, 32).addBox(-4.5F, -7.4F, -5.8F, 9, 2, 1), PartPose.ZERO);
		CubeListBuilder small = CubeListBuilder.create().texOffs(20, 32).addBox(-0.5F, -3, -1, 1, 3, 2);
		CubeListBuilder tall = CubeListBuilder.create().texOffs(26, 32).addBox(-0.5F, -4, -1, 1, 4, 2);
		head.addOrReplaceChild("crest1", small, PartPose.offsetAndRotation(0, -8.6F, -3.6F, -0.3F, 0, 0));
		head.addOrReplaceChild("crest2", tall, PartPose.offsetAndRotation(0, -8.6F, -0.6F, -0.5F, 0, 0));
		head.addOrReplaceChild("crest3", small, PartPose.offsetAndRotation(0, -8.4F, 2.4F, -0.8F, 0, 0));
		head.addOrReplaceChild("cheek_r", CubeListBuilder.create().texOffs(32, 32).addBox(-5.7F, -3.6F, -4.2F, 1, 4, 4), PartPose.ZERO);
		head.addOrReplaceChild("cheek_l", CubeListBuilder.create().texOffs(32, 32).mirror().addBox(4.7F, -3.6F, -4.2F, 1, 4, 4), PartPose.ZERO);

		PartDefinition body = root.getChild("body");
		body.addOrReplaceChild("breast", CubeListBuilder.create().texOffs(0, 40).addBox(-4.5F, 0, -3.8F, 9, 6, 1), PartPose.ZERO);
		body.addOrReplaceChild("gem", CubeListBuilder.create().texOffs(42, 32).addBox(-1.5F, -1.5F, 0, 3, 3, 1), PartPose.offsetAndRotation(0, 2.6F, -4.4F, 0, 0, (float) Math.PI / 4));
		for (int i = 0; i < 3; i++) {
			body.addOrReplaceChild("spine" + i, i == 1 ? tall : small, PartPose.offsetAndRotation(0, 0.8F + i * 3.2F, 2.9F, -1.15F, 0, 0));
		}

		for (int s = -1; s <= 1; s += 2) {
			boolean left = s > 0;
			PartDefinition arm = root.getChild(left ? "left_arm" : "right_arm");
			arm.addOrReplaceChild("pauldron", side(0, 48, left).addBox(left ? -1.4F : -4.6F, -3.9F, -3.5F, 6, 4, 7), PartPose.rotation(0, 0, s * 0.1F));
			arm.addOrReplaceChild("lame", side(26, 48, left).addBox(left ? -0.7F : -4.3F, -0.2F, -3, 5, 2, 6, new CubeDeformation(0.3F)), PartPose.rotation(0, 0, s * -0.04F));
			arm.addOrReplaceChild("spike1", side(50, 32, left).addBox(-1, -3, -1, 2, 3, 2), PartPose.offsetAndRotation(s * 2.8F, -3.6F, -1.4F, 0.2F, 0, s * 0.45F));
			arm.addOrReplaceChild("spike2", side(50, 32, left).addBox(-1, -2.4F, -1, 2, 3, 2), PartPose.offsetAndRotation(s * 2.4F, -3.6F, 1.6F, -0.3F, 0, s * 0.3F));
			arm.addOrReplaceChild("bracer", side(20, 38, left).addBox(left ? 3.5F : -4.5F, 4, -2.5F, 1, 5, 5), PartPose.ZERO);
			PartDefinition leg = root.getChild(left ? "left_leg" : "right_leg");
			leg.addOrReplaceChild("toe", side(34, 42, left).addBox(-2.5F, 9.8F, -4.3F, 5, 3, 2), PartPose.ZERO);
			leg.addOrReplaceChild("shin", side(48, 42, left).addBox(-1.5F, 4.9F, -3.5F, 3, 5, 1), PartPose.ZERO);
		}
		return new HumanoidModel<>(bake(mesh));
	}

	public static HumanoidModel<LivingEntity> inner() {
		MeshDefinition mesh = HumanoidArmorModel.createBodyLayer(new CubeDeformation(0.5F));
		for (int s = -1; s <= 1; s += 2) {
			boolean left = s > 0;
			PartDefinition leg = mesh.getRoot().getChild(left ? "left_leg" : "right_leg");
			leg.addOrReplaceChild("knee", side(0, 32, left).addBox(-1.5F, 3.4F, -3.1F, 3, 3, 1), PartPose.ZERO);
			leg.addOrReplaceChild("tasset", side(8, 32, left).addBox(left ? 1.9F : -2.9F, 0.2F, -2, 1, 5, 4), PartPose.rotation(0, 0, s * -0.06F));
		}
		return new HumanoidModel<>(bake(mesh));
	}

	private static CubeListBuilder side(int u, int v, boolean left) {
		return CubeListBuilder.create().texOffs(u, v).mirror(left);
	}

	private static ModelPart bake(MeshDefinition mesh) {
		return LayerDefinition.create(mesh, 64, 64).bakeRoot();
	}
}
