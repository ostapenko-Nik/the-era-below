package com.lostworld.client;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

import com.lostworld.LostWorld;
import com.lostworld.entity.Genes;
import com.mojang.blaze3d.platform.NativeImage;

import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;

/** Skins in inherited colours, dyed from the ordinary one the first time somebody wears them. Resource packs are dyed just the same. */
final class Coats {
	/** Red, green and blue to lean towards, and how far. The first one is the coat of the wild. */
	private static final float[][] DYES = {null, {1.25F, 0.62F, 0.38F, 0.55F}, {1.3F, 1.12F, 0.78F, 0.6F}, {0.72F, 0.84F, 1.0F, 0.62F}, {0.66F, 0.98F, 0.5F, 0.55F}, {0.7F, 0.5F, 0.4F, 0.6F}, {1.1F, 1.22F, 1.34F, 0.6F}, {0.92F, 0.6F, 0.96F, 0.5F}};
	/** Fur comes in browns and greys only. */
	private static final float[][] FURS = {null, {1.3F, 0.8F, 0.5F, 0.5F}, {1.28F, 1.12F, 0.84F, 0.6F}, {0.84F, 0.9F, 0.98F, 0.62F}, {0.86F, 0.8F, 0.6F, 0.6F}, {0.62F, 0.5F, 0.42F, 0.6F}, {1.2F, 1.22F, 1.26F, 0.6F}, {0.72F, 0.66F, 0.66F, 0.65F}};
	private static final java.util.regex.Pattern FURRY = java.util.regex.Pattern.compile("mammoth|smilodon|cave_lion|woolly_rhino|giant_sloth");
	private static final Map<ResourceLocation, ResourceLocation> MADE = new HashMap<>();

	private Coats() {
	}

	static void register() {
		ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
			@Override
			public ResourceLocation getFabricId() {
				return LostWorld.id("coats");
			}

			@Override
			public void onResourceManagerReload(ResourceManager manager) {
				MADE.values().forEach(Minecraft.getInstance().getTextureManager()::release);
				MADE.clear();
			}
		});
	}

	static ResourceLocation dyed(ResourceLocation plain, Genes genes) {
		Genes.Mutation mutation = genes.mutation() == Genes.Mutation.GIANT ? Genes.Mutation.NONE : genes.mutation();
		if (mutation == Genes.Mutation.NONE && genes.coat() == 0) {
			return plain;
		}
		String kind = mutation == Genes.Mutation.NONE ? "coat" + genes.coat() : mutation.id();
		return MADE.computeIfAbsent(plain.withPath(path -> path.replace(".png", "") + "/" + kind), name -> make(plain, name, genes.coat(), mutation, false));
	}

	/** Only the markings that shine in the dark. */
	static ResourceLocation glow(ResourceLocation plain) {
		return MADE.computeIfAbsent(plain.withPath(path -> path.replace(".png", "") + "/glow"), name -> make(plain, name, 0, Genes.Mutation.LUMINOUS, true));
	}

	private static ResourceLocation make(ResourceLocation plain, ResourceLocation name, int coat, Genes.Mutation mutation, boolean glow) {
		Minecraft client = Minecraft.getInstance();
		try (InputStream in = client.getResourceManager().open(plain)) {
			NativeImage image = NativeImage.read(in);
			float[][] dyes = FURRY.matcher(plain.getPath()).find() ? FURS : DYES;
			float line = glow || mutation == Genes.Mutation.LUMINOUS ? darkest(image) : 0;
			for (int y = 0; y < image.getHeight(); y++) {
				for (int x = 0; x < image.getWidth(); x++) {
					int pixel = image.getPixelRGBA(x, y);
					int a = pixel >>> 24;
					if (a == 0) {
						continue;
					}
					float r = (pixel & 255) / 255F;
					float g = (pixel >> 8 & 255) / 255F;
					float b = (pixel >> 16 & 255) / 255F;
					float light = light(r, g, b);
					if (glow) {
						// The dark stripes of the ordinary coat are the ones that light up.
						float shine = Mth.clamp((line - light) / Math.max(0.02F, line) * 2.2F, 0, 1);
						r = 0.15F * shine;
						g = 0.95F * shine;
						b = 0.85F * shine;
					} else if (mutation == Genes.Mutation.ALBINO) {
						float pale = Mth.clamp(0.52F + light * 0.72F, 0, 1);
						r = Mth.lerp(0.85F, r, pale);
						g = Mth.lerp(0.88F, g, pale * 0.96F);
						b = Mth.lerp(0.88F, b, pale * 0.93F);
					} else if (mutation == Genes.Mutation.MELANIST) {
						r = Mth.lerp(0.85F, r, light * 0.36F + 0.02F);
						g = Mth.lerp(0.85F, g, light * 0.35F + 0.02F);
						b = Mth.lerp(0.85F, b, light * 0.42F + 0.035F);
					} else if (mutation == Genes.Mutation.LUMINOUS) {
						r = Mth.lerp(0.8F, r, light * 0.42F);
						g = Mth.lerp(0.8F, g, light * 0.58F);
						b = Mth.lerp(0.8F, b, light * 0.8F + 0.03F);
					} else {
						float[] dye = dyes[coat];
						r = Mth.lerp(dye[3], r, light * dye[0]);
						g = Mth.lerp(dye[3], g, light * dye[1]);
						b = Mth.lerp(dye[3], b, light * dye[2]);
					}
					image.setPixelRGBA(x, y, a << 24 | part(b) << 16 | part(g) << 8 | part(r));
				}
			}
			client.getTextureManager().register(name, new DynamicTexture(image));
			return name;
		} catch (IOException e) {
			LostWorld.LOGGER.warn("Cannot dye {}", plain, e);
			return plain;
		}
	}

	private static float light(float r, float g, float b) {
		return r * 0.35F + g * 0.5F + b * 0.15F;
	}

	/** The brightness below which a sixth of the skin lies. */
	private static float darkest(NativeImage image) {
		int[] count = new int[64];
		int all = 0;
		for (int y = 0; y < image.getHeight(); y++) {
			for (int x = 0; x < image.getWidth(); x++) {
				int pixel = image.getPixelRGBA(x, y);
				if (pixel >>> 24 != 0) {
					count[Math.min(63, (int) (light((pixel & 255) / 255F, (pixel >> 8 & 255) / 255F, (pixel >> 16 & 255) / 255F) * 64))]++;
					all++;
				}
			}
		}
		int seen = 0;
		for (int i = 0; i < 64; i++) {
			seen += count[i];
			if (seen * 6 > all) {
				return (i + 1) / 64F;
			}
		}
		return 0.2F;
	}

	private static int part(float value) {
		return Mth.clamp((int) (value * 255), 0, 255);
	}
}
