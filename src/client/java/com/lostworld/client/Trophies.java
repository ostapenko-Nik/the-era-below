package com.lostworld.client;

import java.util.HashMap;
import java.util.Map;

import com.lostworld.LostWorld;
import com.lostworld.client.LostWorldClient.Look;
import com.lostworld.client.model.DinoModel;
import com.lostworld.entity.Dinosaur;
import com.lostworld.item.SpeciesItem;
import com.mojang.blaze3d.vertex.PoseStack;

import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import org.joml.Vector3f;

/** Heads and small likenesses of every animal, on walls, on plinths and in the hand, made from the living models. */
final class Trophies {
	/** How long the mouth stays open, in ticks. */
	private static final float CALL = 26;
	private static final Map<ResourceLocation, Made> MADE = new HashMap<>();

	/** A model with the room it takes up at rest, whole and the head alone, in blocks before scaling. */
	private record Made(Look look, DinoModel<Dinosaur> model, Vector3f low, Vector3f high, Vector3f headLow, Vector3f headHigh) {
	}

	private Trophies() {
	}

	static void register() {
		BuiltinItemRendererRegistry.INSTANCE.register(LostWorld.TROPHY, (stack, mode, pose, buffers, light, overlay) -> {
			pose.pushPose();
			pose.translate(0.5, 0.5, 0.5);
			head(SpeciesItem.species(stack), 1, 1000, pose, buffers, light, overlay);
			pose.popPose();
		});
	}

	private static Made of(ResourceLocation species) {
		return MADE.computeIfAbsent(species, one -> {
			Look look = LostWorldClient.LOOKS.get(one);
			if (look == null) {
				return null;
			}
			DinoModel<Dinosaur> model = new DinoModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(look.layer()), look.pace());
			Vector3f[] all = room(model.root());
			unhang(model);
			Vector3f[] head = room(model.head());
			model.still();
			return new Made(look, model, all[0], all[1], head[0], head[1]);
		});
	}

	private static void unhang(DinoModel<Dinosaur> model) {
		model.head().getAllParts().forEach(ModelPart::resetPose);
		model.head().setPos(0, 0, 0);
		model.head().setRotation(0.12F, 0, 0);
	}

	private static Vector3f[] room(ModelPart part) {
		Vector3f low = new Vector3f(Float.MAX_VALUE);
		Vector3f high = new Vector3f(-Float.MAX_VALUE);
		part.visit(new PoseStack(), (pose, path, index, cube) -> {
			for (int i = 0; i < 8; i++) {
				Vector3f corner = pose.pose().transformPosition(new Vector3f((i & 1) == 0 ? cube.minX : cube.maxX, (i & 2) == 0 ? cube.minY : cube.maxY, (i & 4) == 0 ? cube.minZ : cube.maxZ).div(16));
				low.min(corner);
				high.max(corner);
			}
		});
		return new Vector3f[] {low, high};
	}

	private static void open(DinoModel<Dinosaur> model, float age) {
		if (model.jaw() != null && age >= 0 && age < CALL) {
			model.jaw().xRot += 0.45F * Mth.sin(age / CALL * Mth.PI);
		}
	}

	/** @param fit the largest side in blocks, or 0 for a head on a wall, which keeps something of the size it had */
	static void head(ResourceLocation species, float fit, float age, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
		Made made = of(species);
		if (made == null) {
			return;
		}
		made.model.still();
		unhang(made.model);
		open(made.model, age);
		Vector3f size = new Vector3f(made.headHigh).sub(made.headLow);
		float scale = fit > 0 ? fit / Math.max(size.x, Math.max(size.y, size.z)) : Math.clamp(made.look.size() * 0.42F, 0.62F, 1.45F);
		pose.pushPose();
		pose.scale(-scale, -scale, scale);
		if (fit > 0) {
			pose.translate(-(made.headLow.x + made.headHigh.x) / 2, -(made.headLow.y + made.headHigh.y) / 2, -(made.headLow.z + made.headHigh.z) / 2);
		}
		draw(made, made.model.head(), pose, buffers, light, overlay);
		pose.popPose();
	}

	/** The whole animal, standing at the origin and no longer or higher than this. */
	static void figure(ResourceLocation species, float length, float height, float age, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
		Made made = of(species);
		if (made == null) {
			return;
		}
		made.model.still();
		open(made.model, age);
		Vector3f size = new Vector3f(made.high).sub(made.low);
		float scale = Math.min(length / Math.max(size.x, size.z), height / size.y);
		pose.pushPose();
		pose.scale(-scale, -scale, scale);
		pose.translate(-(made.low.x + made.high.x) / 2, -made.high.y, -(made.low.z + made.high.z) / 2);
		draw(made, made.model.root(), pose, buffers, light, overlay);
		pose.popPose();
	}

	private static void draw(Made made, ModelPart part, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
		part.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(made.look.texture())), light, overlay);
		if (made.look.glows()) {
			part.render(pose, buffers.getBuffer(RenderType.eyes(made.look.texture().withPath(path -> path.replace(".png", "_glow.png")))), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
		}
	}
}
