package com.lostworld.client;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import com.lostworld.Deep;
import com.lostworld.LostWorld;
import com.lostworld.entity.Leviathan;
import com.lostworld.entity.LeviathanShape;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Too large for a model of boxes: a mesh made by tools/leviathan.py after {@link LeviathanShape}, of which the left half is kept and the right one mirrored. */
class LeviathanRenderer extends EntityRenderer<Leviathan> {
	private static final ResourceLocation HIDE = LostWorld.id("textures/entity/leviathan.png");
	private static final ResourceLocation LIGHTS = LostWorld.id("textures/entity/leviathan_lights.png");
	private static final ResourceLocation MESH = LostWorld.id("meshes/leviathan.json");
	/** What moves a corner besides the stroke of the tail. */
	private static final int JAW = 1;
	private static final int FLIPPER = 2;
	private static final int LID = 3;
	/** Light is looked up at slices of the water this far apart. */
	private static final int SLICE = 4;
	private static final int SLICES = 28;
	private static final int FROM = -58;

	private record Growth(BlockState state, double x, double z, float turn, float size, float sunk) {
	}

	/** Four corners of x y z, normal and weight, and of u v. */
	private record Quad(int bone, boolean lamp, boolean eye, float[] at, float[] uv) {
	}

	private final BlockRenderDispatcher blocks;
	private final List<Growth> garden = new ArrayList<>();
	private final List<Quad> quads = new ArrayList<>();
	private final float[] hinge;
	private final float[] flipper;
	private final float[] eye;
	private final float[] gaze;
	/** Of the animal being drawn: block and sky light over, under, left and right of each slice. */
	private final float[][] around = new float[SLICES][8];
	private final float[] spot = new float[3];

	LeviathanRenderer(EntityRendererProvider.Context context) {
		super(context);
		blocks = context.getBlockRenderDispatcher();
		JsonObject mesh = read(context.getResourceManager());
		hinge = floats(mesh, "hinge");
		flipper = floats(mesh, "flipper");
		eye = floats(mesh, "eye");
		gaze = floats(mesh, "gaze");
		float[] sheet = floats(mesh, "sheet");
		for (var element : mesh.getAsJsonArray("quads")) {
			JsonArray row = element.getAsJsonArray();
			float[] at = new float[28];
			for (int i = 0; i < 28; i++) {
				at[i] = row.get(6 + i).getAsInt() / 100F;
			}
			float u0 = row.get(2).getAsInt() / sheet[0];
			float v0 = row.get(3).getAsInt() / sheet[1];
			float u1 = row.get(4).getAsInt() / sheet[0];
			float v1 = row.get(5).getAsInt() / sheet[1];
			quads.add(new Quad(row.get(0).getAsInt(), row.get(1).getAsInt() == 1, row.get(1).getAsInt() == 2, at, new float[] {u0, v0, u1, v0, u1, v1, u0, v1}));
		}
		BlockState[] small = {Deep.GLOW_POLYP.defaultBlockState(), Deep.TUBE_WORMS.defaultBlockState(), Blocks.SHORT_GRASS.defaultBlockState(), Blocks.FERN.defaultBlockState(), LostWorld.GIANT_FERN.defaultBlockState()};
		Random random = new Random(8812);
		while (garden.size() < 72) {
			double z = -30 + random.nextDouble() * 68;
			double x = (random.nextDouble() - 0.5) * 1.5 * LeviathanShape.width(z);
			boolean free = !Double.isNaN(LeviathanShape.deck(x, z));
			// Not where the ridge of horn stands.
			free &= z > -21 || Math.abs(x) > 1.6;
			for (double[] spot : Leviathan.SPOTS) {
				free &= Math.hypot(spot[0] - x, spot[1] - z) > 2.4;
			}
			if (free) {
				BlockState state = small[random.nextInt(small.length)];
				garden.add(new Growth(state, x, z, random.nextFloat() * 360, 0.9F + random.nextFloat() * 0.5F, 0.1F));
			}
		}
	}

	private static JsonObject read(ResourceManager resources) {
		try (Reader in = resources.openAsReader(MESH)) {
			return JsonParser.parseReader(in).getAsJsonObject();
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static float[] floats(JsonObject from, String name) {
		JsonArray list = from.getAsJsonArray(name);
		float[] all = new float[list.size()];
		for (int i = 0; i < all.length; i++) {
			all[i] = list.get(i).getAsFloat();
		}
		return all;
	}

	@Override
	public void render(Leviathan beast, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		double time = beast.tickCount + partial;
		pose.pushPose();
		pose.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(partial, beast.yRotO, beast.getYRot())));
		for (int i = 0; i < SLICES; i++) {
			double z = Mth.clamp(FROM + i * SLICE, LeviathanShape.TAIL, LeviathanShape.SNOUT - 2);
			double lift = LeviathanShape.stroke(z, time, beast.strength);
			double wide = LeviathanShape.width(z) + 1.5;
			slice(i, 0, light(beast, 0, LeviathanShape.height(z) + 1 + lift, FROM + i * SLICE));
			slice(i, 1, light(beast, 0, -LeviathanShape.depth(z) - 1 + lift, FROM + i * SLICE));
			slice(i, 2, light(beast, wide, lift, FROM + i * SLICE));
			slice(i, 3, light(beast, -wide, lift, FROM + i * SLICE));
		}
		// How far each part has turned.
		float jaw = 24 * Mth.DEG_TO_RAD * Mth.lerp(partial, beast.gapeO, beast.gape);
		float beat = (float) (Math.sin(time * 0.045) * (0.16 + 0.14 * beast.strength));
		// Heavy lids in its sleep, wide open in its fever, half closed in peace. Now and then it blinks.
		float open = beast.mode() == Leviathan.Mode.ASLEEP ? 0.08F : beast.free() ? 0.72F : 1;
		float blink = (float) Math.abs(time % 170 - 6);
		float lid = -0.6F + 1.3F * open * (blink < 5 ? blink / 5 : 1);
		VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(HIDE));
		for (Quad quad : quads) {
			draw(beast, pose, out, quad, time, jaw, beat, lid, 0, -1, quad.eye ? LightTexture.pack(11, 0) : -1);
		}
		VertexConsumer lamps = buffers.getBuffer(RenderType.entityCutoutNoCull(LIGHTS));
		for (Quad quad : quads) {
			if (quad.lamp) {
				// The glow wanders from head to tail.
				float glow = beast.free() ? 0.85F + 0.15F * Mth.sin((float) time * 0.06F + quad.at[2] * 0.12F) : 0.78F + 0.22F * Mth.sin((float) time * 0.05F + quad.at[2] * 0.12F);
				int shade = (int) (255 * glow);
				draw(beast, pose, lamps, quad, time, jaw, beat, lid, 0.03F, 0xFF000000 | shade << 16 | shade << 8 | shade, LightTexture.FULL_BRIGHT);
			}
		}
		for (Growth one : garden) {
			double y = LeviathanShape.deck(one.x, one.z) + LeviathanShape.stroke(one.z, time, beast.strength);
			int here = light(beast, one.x, y + 0.6, one.z);
			pose.pushPose();
			pose.translate(one.x, y - one.sunk, one.z);
			tilt(pose, one.x, one.z);
			pose.mulPose(Axis.YP.rotationDegrees(one.turn));
			pose.scale(one.size, Math.min(one.size, 1.4F), one.size);
			pose.translate(-0.5, 0, -0.5);
			blocks.renderSingleBlock(one.state, pose, buffers, here, OverlayTexture.NO_OVERLAY);
			pose.popPose();
		}
		pose.popPose();
		super.render(beast, yaw, partial, pose, buffers, light);
	}

	/** A quad and its mirror image. light -1 takes the light of the water around. */
	private void draw(Leviathan beast, PoseStack pose, VertexConsumer out, Quad quad, double time, float jaw, float beat, float lid, float off, int color, int light) {
		PoseStack.Pose last = pose.last();
		for (int side = 1; side >= -1; side -= 2) {
			for (int c = 0; c < 4; c++) {
				int i = c * 7;
				float nx = quad.at[i + 3];
				float ny = quad.at[i + 4];
				float nz = quad.at[i + 5];
				float weight = quad.at[i + 6];
				spot[0] = quad.at[i] + nx * off;
				spot[1] = quad.at[i + 1] + ny * off;
				spot[2] = quad.at[i + 2] + nz * off;
				if (weight > 0) {
					switch (quad.bone) {
						case JAW -> turn(0, hinge[0], hinge[1], 1, 0, jaw * weight);
						case FLIPPER -> turn(flipper[0], flipper[1], flipper[2], 0, 1, beat * weight);
						case LID -> turn(eye[0], eye[1], eye[2], -gaze[2], gaze[0], lid * weight);
						default -> {
						}
					}
				}
				float z = spot[2];
				int here = light == -1 ? shine(z, nx * side, ny) : light;
				out.addVertex(last, spot[0] * side, spot[1] + (float) LeviathanShape.stroke(z, time, beast.strength), z).setColor(color).setUv(quad.uv[c * 2], quad.uv[c * 2 + 1]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(here)
					.setNormal(last, nx * side, ny, nz);
			}
		}
	}

	/** Turns the spot around a level axis (ax, 0, az) through a point. */
	private void turn(float x, float y, float z, float ax, float az, float angle) {
		float dx = spot[0] - x;
		float dy = spot[1] - y;
		float dz = spot[2] - z;
		float cos = Mth.cos(angle);
		float sin = Mth.sin(angle);
		float along = (ax * dx + az * dz) * (1 - cos);
		spot[0] = x + dx * cos - az * dy * sin + ax * along;
		spot[1] = y + dy * cos + (az * dx - ax * dz) * sin;
		spot[2] = z + dz * cos + ax * dy * sin + az * along;
	}

	private void slice(int i, int side, int light) {
		around[i][side * 2] = LightTexture.block(light);
		around[i][side * 2 + 1] = LightTexture.sky(light);
	}

	private int shine(float z, float nx, float ny) {
		float at = Mth.clamp((z - FROM) / SLICE, 0, SLICES - 1.001F);
		int i = (int) at;
		float t = at - i;
		int upright = ny > 0 ? 0 : 2;
		int level = nx > 0 ? 4 : 6;
		float flat = Math.min(1, nx * nx);
		float block = Mth.lerp(flat, Mth.lerp(t, around[i][upright], around[i + 1][upright]), Mth.lerp(t, around[i][level], around[i + 1][level]));
		float sky = Mth.lerp(flat, Mth.lerp(t, around[i][upright + 1], around[i + 1][upright + 1]), Mth.lerp(t, around[i][level + 1], around[i + 1][level + 1]));
		return LightTexture.pack(Math.round(block), Math.round(sky));
	}

	/** Leans with the slope of the back. */
	static void tilt(PoseStack pose, double x, double z) {
		double left = LeviathanShape.deck(x + 0.5, z);
		double right = LeviathanShape.deck(x - 0.5, z);
		if (!Double.isNaN(left) && !Double.isNaN(right)) {
			pose.mulPose(Axis.ZP.rotation((float) Mth.clamp(Math.atan(left - right), -0.7, 0.7)));
		}
		pose.mulPose(Axis.XP.rotation((float) -Math.atan(LeviathanShape.height(z + 0.5) - LeviathanShape.height(z - 0.5))));
	}

	private static int light(Leviathan beast, double x, double y, double z) {
		// Its own lights lie on it: so large a thing must not be a hole in the water.
		int here = LevelRenderer.getLightColor(beast.level(), BlockPos.containing(beast.out(x, y, z)));
		return LightTexture.pack(Math.max(7, LightTexture.block(here)), LightTexture.sky(here));
	}

	@Override
	public ResourceLocation getTextureLocation(Leviathan beast) {
		return HIDE;
	}
}
