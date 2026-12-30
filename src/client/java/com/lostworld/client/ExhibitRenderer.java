package com.lostworld.client;

import java.util.HashMap;
import java.util.Map;

import com.lostworld.LostWorld;
import com.lostworld.block.Exhibit;
import com.lostworld.block.TrophyBlock;
import com.lostworld.client.LostWorldClient.Look;
import com.lostworld.client.model.DinoModel;
import com.lostworld.entity.Dinosaur;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.AABB;

/** Heads on walls, skeletons on stands and things under glass. */
class ExhibitRenderer implements BlockEntityRenderer<Exhibit> {
	/** Of life size. */
	private static final float[] SIZES = {0.28F, 0.55F, 1};
	private final BlockEntityRendererProvider.Context context;
	private final Map<ResourceLocation, DinoModel<Dinosaur>> bones = new HashMap<>();

	ExhibitRenderer(BlockEntityRendererProvider.Context context) {
		this.context = context;
	}

	private DinoModel<Dinosaur> model(Map<ResourceLocation, DinoModel<Dinosaur>> made, ResourceLocation species, Look look) {
		return made.computeIfAbsent(species, one -> new DinoModel<>(context.bakeLayer(look.layer()), look.pace()));
	}

	@Override
	public void render(Exhibit exhibit, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
		if (exhibit.getType() == LostWorld.DISPLAY_CASE_ENTITY) {
			if (!exhibit.item.isEmpty() && exhibit.getLevel() != null) {
				pose.pushPose();
				pose.translate(0.5, 0.5, 0.5);
				pose.mulPose(Axis.YP.rotationDegrees((exhibit.getLevel().getGameTime() % 360 + partial) * 1.2F));
				pose.scale(0.62F, 0.62F, 0.62F);
				Minecraft.getInstance().getItemRenderer().renderStatic(exhibit.item, ItemDisplayContext.FIXED, light, overlay, pose, buffers, exhibit.getLevel(), 0);
				pose.popPose();
			}
			return;
		}
		if (exhibit.species == null) {
			return;
		}
		if (exhibit.getType() == LostWorld.TROPHY_ENTITY) {
			var state = exhibit.getBlockState();
			float age = exhibit.getLevel() == null ? 1000 : exhibit.getLevel().getGameTime() - exhibit.voice + partial;
			pose.pushPose();
			pose.translate(0.5, 0, 0.5);
			pose.mulPose(Axis.YP.rotationDegrees(180 - state.getValue(TrophyBlock.FACING).toYRot()));
			if (state.getValue(TrophyBlock.STANDING)) {
				pose.mulPose(Axis.YP.rotationDegrees(-exhibit.turn * 45));
				pose.translate(0, 3 / 16F, 0);
				Trophies.figure(exhibit.species, 1.15F, 0.95F, age, pose, buffers, light, overlay);
			} else {
				pose.translate(0, 0.55, 0.3);
				Trophies.head(exhibit.species, 0, age, pose, buffers, light, overlay);
			}
			pose.popPose();
			return;
		}
		Look look = LostWorldClient.BONES.get(exhibit.species);
		if (look == null) {
			return;
		}
		DinoModel<Dinosaur> model = model(bones, exhibit.species, look);
		var buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(look.texture()));
		pose.pushPose();
		float size = SIZES[Math.floorMod(exhibit.size, 3)] * look.size();
		pose.translate(0.5, 0.375, 0.5);
		pose.mulPose(Axis.YP.rotationDegrees(-exhibit.turn * 45));
		pose.scale(-size, -size, size);
		pose.translate(0, -1.501, 0);
		model.mount(exhibit.bones);
		model.renderToBuffer(pose, buffer, light, overlay);
		pose.popPose();
	}

	@Override
	public boolean shouldRenderOffScreen(Exhibit exhibit) {
		return true;
	}

	@Override
	public int getViewDistance() {
		return 128;
	}

	/** For renderers that cull by box. */
	public AABB getRenderBoundingBox(Exhibit exhibit) {
		return new AABB(exhibit.getBlockPos()).inflate(24);
	}
}
