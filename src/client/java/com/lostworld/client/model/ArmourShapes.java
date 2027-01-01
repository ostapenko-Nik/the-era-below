package com.lostworld.client.model;

import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.world.entity.LivingEntity;

/** The usual armour shell with the plates, horns, hoods and shells of each set on it. Written by tools/armour.py, which paints the skins as well. */
public final class ArmourShapes {
	private ArmourShapes() {
	}

	public static HumanoidModel<LivingEntity> bake(String set, boolean inner) {
		MeshDefinition mesh = HumanoidArmorModel.createBodyLayer(new CubeDeformation(inner ? 0.5F : 1));
		PartDefinition root = mesh.getRoot();
		if (!inner) {
			// A hair thinner than the body, so that sleeve and coat never fight for the same plane.
			CubeDeformation sleeve = new CubeDeformation(0.96F);
			root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(40, 16).addBox(-3, -2, -2, 4, 12, 4, sleeve), PartPose.offset(-5, 2, 0));
			root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(40, 16).mirror().addBox(-1, -2, -2, 4, 12, 4, sleeve), PartPose.offset(5, 2, 0));
		}
		switch (set) {
			case "chitin" -> {
				if (!inner) {
					pair(root, "head", 56, 32, -0.5F, -5, -0.5F, 1, 5, 1, -2.5F, -8.6F, -4, 0.35F, 0, -0.45F);
					pair(root, "head", 46, 32, -5.6F, -4.4F, -4.6F, 1, 5, 4, 0, 0, 0, 0, 0, 0);
					one(root, "body", 26, 32, -4, 0, 0, 8, 9, 2, 0, -0.4F, 2.9F, 0, 0, 0);
					pair(root, "arm", 0, 32, -5, -4, -3.5F, 6, 5, 7, 0, 0, 0, 0, 0, -0.06F);
				} else {
				}
			}
			case "firewalker" -> {
				if (!inner) {
					pair(root, "head", 34, 32, -3, -1, -1, 3, 2, 2, -4.6F, -6.6F, -1, 0, 0, 0.3F);
					pair(root, "head", 26, 32, -1, -4, -1, 2, 4, 2, -7, -7, -1, 0, 0, 0.1F);
					pair(root, "arm", 0, 32, -5, -4, -3.5F, 6, 5, 7, 0, 0, 0, 0, 0, -0.1F);
				} else {
				}
			}
			case "rider" -> {
				if (!inner) {
					one(root, "head", 8, 43, -4, -8, -6, 8, 3, 1, 0, 0, 0, 0, 0, 0);
					one(root, "head", 56, 32, -0.5F, -7, -1, 1, 7, 2, 5, -6, 1, -0.6F, 0, 0.25F);
					one(root, "body", 26, 32, -4, -1.4F, -3.6F, 8, 3, 7, 0, 0, 0, 0, 0, 0);
					one(root, "body", 0, 43, -1.5F, 0, 0, 3, 7, 1, 1.5F, 0.6F, 3, 0.14F, 0, 0);
					pair(root, "arm", 0, 32, -5, -4, -3.5F, 6, 4, 7, 0, 0, 0, 0, 0, -0.06F);
				} else {
					pair(root, "leg", 0, 32, -3, 1, -3, 5, 5, 6, 0, 0, 0, 0, 0, 0);
				}
			}
			case "shadow" -> {
				if (!inner) {
					one(root, "head", 0, 47, -3, -2, 0, 6, 5, 3, 0, -6.6F, 4, -0.5F, 0, 0);
					one(root, "body", 0, 32, -5, 0, 0, 10, 14, 1, 0, -0.6F, 3, 0.08F, 0, 0);
					pair(root, "arm", 22, 32, -5, -4, -3.5F, 6, 5, 7, 0, 0, 0, 0, 0, -0.05F);
				} else {
				}
			}
			case "shellguard" -> {
				if (!inner) {
					one(root, "head", 0, 43, -4, -5, 0, 8, 5, 1, 0, -8.7F, -5, -0.15F, 0, 0);
					pair(root, "head", 46, 32, -5.6F, -4.4F, -4.6F, 1, 5, 4, 0, 0, 0, 0, 0, 0);
					one(root, "body", 0, 32, -4, 0, 0, 8, 9, 2, 0, -0.4F, 2.9F, 0, 0, 0);
					pair(root, "arm", 20, 32, -5, -4, -3.5F, 6, 4, 7, 0, 0, 0, 0, 0, -0.1F);
				} else {
					pair(root, "leg", 0, 32, -3, 1, -3, 5, 4, 6, 0, 0, 0, 0, 0, 0);
				}
			}
			default -> throw new IllegalArgumentException(set);
		}
		return new HumanoidModel<>(LayerDefinition.create(mesh, 64, 64).bakeRoot());
	}

	private static void one(PartDefinition root, String on, int u, int v, float x, float y, float z, float w, float h, float d, float px, float py, float pz, float rx, float ry, float rz) {
		root.getChild(on).addOrReplaceChild("p" + u + "_" + v, CubeListBuilder.create().texOffs(u, v).addBox(x, y, z, w, h, d), PartPose.offsetAndRotation(px, py, pz, rx, ry, rz));
	}

	/** The same on both sides: arms and legs have a part each, head and body carry both. */
	private static void pair(PartDefinition root, String on, int u, int v, float x, float y, float z, float w, float h, float d, float px, float py, float pz, float rx, float ry, float rz) {
		boolean limb = on.equals("arm") || on.equals("leg");
		one(root, limb ? "right_" + on : on, u, v, x, y, z, w, h, d, px, py, pz, rx, ry, rz);
		root.getChild(limb ? "left_" + on : on).addOrReplaceChild("m" + u + "_" + v, CubeListBuilder.create().texOffs(u, v).mirror().addBox(-x - w, y, z, w, h, d), PartPose.offsetAndRotation(-px, py, pz, rx, -ry, -rz));
	}
}
