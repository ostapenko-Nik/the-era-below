package com.lostworld.client;

import com.lostworld.LostWorld;
import com.lostworld.client.model.DinoModel;
import com.lostworld.entity.Boss;
import com.lostworld.entity.Dinosaur;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

public class DinosaurRenderer<T extends Dinosaur> extends MobRenderer<T, DinoModel<T>> {
	/** Those whose eyes catch the last light. */
	private static final java.util.Set<String> NIGHT_EYES = java.util.Set.of("troodon", "dakotaraptor", "guanlong", "dilophosaurus", "tyrannosaur", "baryonyx");
	private final ResourceLocation texture;
	private final ResourceLocation alpha;
	private final ResourceLocation barding;
	private final float scale;

	public DinosaurRenderer(EntityRendererProvider.Context context, DinoModel<T> model, String name, float scale, float shadow, boolean glows) {
		super(context, model, shadow);
		this.texture = LostWorld.id("textures/entity/" + name + ".png");
		this.alpha = LostWorld.id("textures/entity/" + name + "_alpha.png");
		this.barding = LostWorld.id("textures/entity/" + name + "_armor.png");
		this.scale = scale;
		addLayer(new RenderLayer<T, DinoModel<T>>(this) {
			@Override
			public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity, float walk, float speed, float partial, float age, float yaw, float pitch) {
				if (entity.breeds() && entity.genes().mutation() == com.lostworld.entity.Genes.Mutation.LUMINOUS && !entity.isInvisible()) {
					int level = (int) (255 * (0.7F + 0.25F * Mth.sin(age * 0.07F)));
					getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(Coats.glow(plain(entity)))), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.color(255, level, level, level));
				}
			}
		});
		if (NIGHT_EYES.contains(name)) {
			RenderType shine = RenderType.eyes(LostWorld.id("textures/entity/" + name + "_eyes.png"));
			addLayer(new RenderLayer<T, DinoModel<T>>(this) {
				@Override
				public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity, float walk, float speed, float partial, float age, float yaw, float pitch) {
					int level = (int) (255 * Weather.night(partial));
					if (level > 8 && !entity.isInvisible() && entity.isAlive() && entity.action() != com.lostworld.entity.Dinosaur.Action.SLEEP) {
						getParentModel().renderToBuffer(pose, buffers.getBuffer(shine), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.color(255, level, level, level));
					}
				}
			});
		}
		addLayer(new GearLayer<>(this, barding));
		if (glows) {
			RenderType glow = RenderType.eyes(LostWorld.id("textures/entity/" + name + "_glow.png"));
			addLayer(new RenderLayer<T, DinoModel<T>>(this) {
				@Override
				public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity, float walk, float speed, float partial, float age, float yaw, float pitch) {
					// Embers and spores pulse, faster when the beast is angry.
					boolean angry = entity instanceof Boss boss && boss.enraged();
					if (entity instanceof com.lostworld.entity.Ashfang lord && lord.hidden()) {
						angry = false;
					}
					int level = (int) (255 * (angry ? 0.85F + 0.15F * Mth.sin(age * 0.4F) : 0.6F + 0.2F * Mth.sin(age * 0.09F)));
					getParentModel().renderToBuffer(pose, buffers.getBuffer(glow), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.color(255, level, level, level));
				}
			});
		}
	}

	@Override
	public void render(T entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
		// Beyond this a tooth is smaller than a pixel. Large heads keep theirs for longer.
		double reach = 40 + 6 * entity.getBbWidth();
		getModel().detail(entityRenderDispatcher.distanceToSqr(entity) < reach * reach);
		super.render(entity, yaw, partialTick, pose, buffers, light);
	}

	@Override
	protected void scale(T entity, PoseStack pose, float partialTick) {
		pose.scale(scale, scale, scale);
	}

	@Override
	public ResourceLocation getTextureLocation(T entity) {
		return entity.breeds() ? Coats.dyed(plain(entity), entity.genes()) : plain(entity);
	}

	private ResourceLocation plain(T entity) {
		return entity.alpha() ? alpha : texture;
	}

	/** Under its ash storm the lord of fire is hardly more than a shape. */
	@Override
	protected RenderType getRenderType(T entity, boolean visible, boolean ghost, boolean outline) {
		return entity instanceof com.lostworld.entity.Ashfang lord && lord.hidden() && visible ? RenderType.entityTranslucent(texture) : super.getRenderType(entity, visible, ghost, outline);
	}
}
