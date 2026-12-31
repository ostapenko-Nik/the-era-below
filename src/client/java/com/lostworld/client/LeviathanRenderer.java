package com.lostworld.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import com.lostworld.Deep;
import com.lostworld.LostWorld;
import com.lostworld.entity.Leviathan;
import com.lostworld.entity.LeviathanShape;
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
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Too large for a model of boxes: the hull is spun from rings after {@link LeviathanShape}, its hide laid on at the grain of the blocks around it. */
class LeviathanRenderer extends EntityRenderer<Leviathan> {
	private static final ResourceLocation HIDE = LostWorld.id("textures/entity/leviathan.png");
	private static final ResourceLocation LIGHTS = LostWorld.id("textures/entity/leviathan_lights.png");
	private static final ResourceLocation EYE = LostWorld.id("textures/entity/leviathan_eye.png");
	private static final ResourceLocation BALEEN = LostWorld.id("textures/entity/leviathan_baleen.png");
	private static final int SEGMENTS = 28;
	/** Where the jaws part. */
	private static final double HINGE = 27;
	/** The line of the mouth, as an angle below the middle of the flank. */
	private static final double LIP = 0.32;
	private static final double PI = Math.PI;

	private record Growth(BlockState state, double x, double z, float turn, float size, float sunk) {
	}

	private final BlockRenderDispatcher blocks;
	private final List<Growth> garden = new ArrayList<>();
	/** Set for the ring being drawn. */
	private final int[] lit = new int[64];

	LeviathanRenderer(EntityRendererProvider.Context context) {
		super(context);
		blocks = context.getBlockRenderDispatcher();
		BlockState[] small = {Deep.GLOW_POLYP.defaultBlockState(), Deep.TUBE_WORMS.defaultBlockState(), Blocks.SHORT_GRASS.defaultBlockState(), Blocks.FERN.defaultBlockState(), LostWorld.GIANT_FERN.defaultBlockState(), Blocks.MOSS_CARPET.defaultBlockState(), Blocks.MOSS_CARPET.defaultBlockState()};
		Random random = new Random(8812);
		while (garden.size() < 96) {
			double z = -30 + random.nextDouble() * 68;
			double x = (random.nextDouble() - 0.5) * 1.5 * LeviathanShape.width(z);
			boolean free = !Double.isNaN(LeviathanShape.deck(x, z));
			for (double[] spot : Leviathan.SPOTS) {
				free &= Math.hypot(spot[0] - x, spot[1] - z) > 2.4;
			}
			if (free) {
				BlockState state = small[random.nextInt(small.length)];
				boolean mat = state.is(Blocks.MOSS_CARPET);
				garden.add(new Growth(state, x, z, random.nextFloat() * 360, mat ? 1.6F + random.nextFloat() * 1.6F : 0.9F + random.nextFloat() * 0.5F, mat ? 0.02F : 0.1F));
			}
		}
	}

	@Override
	public void render(Leviathan beast, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		double time = beast.tickCount + partial;
		float gape = Mth.lerp(partial, beast.gapeO, beast.gape);
		pose.pushPose();
		pose.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(partial, beast.yRotO, beast.getYRot())));
		VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(HIDE));
		// The trunk, then the upper head, then the jaw on its hinge.
		hull(beast, pose, out, time, LeviathanShape.TAIL, HINGE, 0, 2 * PI, 0);
		hull(beast, pose, out, time, HINGE, LeviathanShape.SNOUT, -LIP, PI + LIP, 0);
		lid(beast, pose, out, -0.05, 1);
		pose.pushPose();
		pose.translate(0, lip(HINGE), HINGE);
		pose.mulPose(Axis.XP.rotationDegrees(26 * gape));
		pose.translate(0, -lip(HINGE), -HINGE);
		hull(beast, pose, out, time, HINGE, LeviathanShape.SNOUT, PI + LIP, 2 * PI - LIP, 0);
		lid(beast, pose, out, -0.12, -1);
		pose.popPose();

		double beat = Math.sin(time * 0.045) * (0.18 + 0.12 * beast.strength);
		for (int side = -1; side <= 1; side += 2) {
			// Flippers row, the flukes follow the tail.
			fin(beast, pose, out, side, side * LeviathanShape.width(15) * 0.86, -5.5, 15, 17, 7.5, 9, -0.35 + beat, 1.5);
			double end = LeviathanShape.TAIL + 1.5;
			fin(beast, pose, out, side, 0, LeviathanShape.stroke(end, time, beast.strength), end, 11, 7, 6.5, 0.12 * Math.sin(time * 0.07 + end * 0.06 - 0.8) * beast.strength, 1);
		}
		VertexConsumer teeth = buffers.getBuffer(RenderType.entityCutoutNoCull(BALEEN));
		baleen(beast, pose, teeth);
		eyes(beast, pose, buffers.getBuffer(RenderType.entityCutoutNoCull(EYE)));
		VertexConsumer lamps = buffers.getBuffer(RenderType.entityCutoutNoCull(LIGHTS));
		float glow = beast.free() ? 1 : 0.55F + 0.35F * Mth.sin((float) time * 0.05F);
		for (int side = -1; side <= 1; side += 2) {
			for (int i = 0; i < 6; i++) {
				double z = -26 + i * 9;
				patch(beast, pose, lamps, z, z + 8, side > 0 ? 0.05 : PI - 0.05, side > 0 ? 0.28 : PI - 0.28, time, 0.06, glow, LightTexture.FULL_BRIGHT, i % 2 * 0.5F);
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

	/** Leans with the slope of the back. */
	static void tilt(PoseStack pose, double x, double z) {
		double left = LeviathanShape.deck(x + 0.5, z);
		double right = LeviathanShape.deck(x - 0.5, z);
		if (!Double.isNaN(left) && !Double.isNaN(right)) {
			pose.mulPose(Axis.ZP.rotation((float) Mth.clamp(Math.atan(left - right), -0.7, 0.7)));
		}
		pose.mulPose(Axis.XP.rotation((float) -Math.atan(LeviathanShape.height(z + 0.5) - LeviathanShape.height(z - 0.5))));
	}

	private static double lip(double z) {
		return LeviathanShape.skin(z, -LIP)[1];
	}

	private static int light(Leviathan beast, double x, double y, double z) {
		// Its own lights lie on it: so large a thing must not be a hole in the water.
		int here = LevelRenderer.getLightColor(beast.level(), BlockPos.containing(beast.out(x, y, z)));
		return LightTexture.pack(Math.max(5, LightTexture.block(here)), LightTexture.sky(here));
	}

	/** Slate above, lighter along the flank, pale and warm below. */
	private static int color(double z, double angle, double shade) {
		double up = Math.sin(angle);
		double patch = 0.5 + 0.5 * Math.sin(z * 0.37 + 2.2 * Math.sin(angle * 2 + z * 0.11));
		double r;
		double g;
		double b;
		if (up > 0) {
			r = Mth.lerp(up, 0.46, 0.34 + 0.08 * patch);
			g = Mth.lerp(up, 0.64, 0.54 + 0.14 * patch);
			b = Mth.lerp(up, 0.78, 0.58 - 0.08 * patch);
		} else {
			double t = Math.min(1, -up * 1.6);
			r = Mth.lerp(t, 0.46, 0.96);
			g = Mth.lerp(t, 0.64, 0.95);
			b = Mth.lerp(t, 0.78, 0.88);
			// Grooves under the throat.
			if (z > 0 && t > 0.4) {
				shade *= Math.floorMod((int) Math.round(angle * 14), 2) == 0 ? 0.72 : 1;
			}
		}
		return 0xFF000000 | channel(r * shade) << 16 | channel(g * shade) << 8 | channel(b * shade);
	}

	private static int channel(double v) {
		return (int) (255 * Math.clamp(v, 0.0, 1.0));
	}

	private void hull(Leviathan beast, PoseStack pose, VertexConsumer out, double time, double from, double to, double a0, double a1, double grow) {
		int rings = (int) Math.ceil((to - from) / 1.5);
		int parts = Math.max(6, (int) Math.round(SEGMENTS * (a1 - a0) / (2 * PI)));
		double[][] last = new double[parts + 1][];
		int[] lastLight = new int[parts + 1];
		for (int i = 0; i <= rings; i++) {
			double z = from + (to - from) * i / rings;
			double lift = LeviathanShape.stroke(z, time, beast.strength);
			int top = light(beast, 0, LeviathanShape.height(z) + 1 + lift, z);
			int low = light(beast, 0, -LeviathanShape.depth(z) - 1 + lift, z);
			int left = light(beast, LeviathanShape.width(z) + 1, lift, z);
			int right = light(beast, -LeviathanShape.width(z) - 1, lift, z);
			double[][] ring = new double[parts + 1][];
			for (int k = 0; k <= parts; k++) {
				double a = a0 + (a1 - a0) * k / parts;
				double[] at = LeviathanShape.skin(z, a);
				ring[k] = new double[] {at[0], at[1] + lift, z, a};
				double c = Math.cos(a);
				double s = Math.sin(a);
				lit[k] = mix(s > 0 ? top : low, c > 0 ? left : right, (float) (c * c));
				if (i > 0 && k > 0) {
					corner(pose, out, last[k - 1], lastLight[k - 1]);
					corner(pose, out, last[k], lastLight[k]);
					corner(pose, out, ring[k], lit[k]);
					corner(pose, out, ring[k - 1], lit[k - 1]);
				}
			}
			System.arraycopy(lit, 0, lastLight, 0, parts + 1);
			last = ring;
		}
		if (to == LeviathanShape.SNOUT) {
			// The tip of the snout.
			double middle = a0 == -LIP ? 0.4 : lip(to) - 0.4;
			for (int k = 1; k <= parts; k++) {
				double[] tip = {0, middle, to + 0.9, last[k][3]};
				corner(pose, out, last[k - 1], lastLight[k - 1]);
				corner(pose, out, last[k], lastLight[k]);
				corner(pose, out, tip, lastLight[k]);
				corner(pose, out, tip, lastLight[k - 1]);
			}
		}
	}

	private static int mix(int a, int b, float t) {
		return LightTexture.pack(Math.round(Mth.lerp(t, LightTexture.block(a), LightTexture.block(b))), Math.round(Mth.lerp(t, LightTexture.sky(a), LightTexture.sky(b))));
	}

	private static void corner(PoseStack pose, VertexConsumer out, double[] at, int light) {
		double z = at[2];
		double a = at[3];
		float nx = (float) Math.cos(a);
		float ny = (float) Math.sin(a);
		// The hide runs around the body without a seam: a whole number of times.
		double around = a / (2 * PI) * 7;
		out.addVertex(pose.last(), (float) at[0], (float) at[1], (float) z).setColor(color(z, a, 1)).setUv((float) (z / 8), (float) around).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose.last(), nx, ny, 0);
	}

	/** Palate and tongue. */
	private void lid(Leviathan beast, PoseStack pose, VertexConsumer out, double lift, int side) {
		int light = light(beast, 0, 0, 47);
		int red = side > 0 ? 0xFF6A2A34 : 0xFF8A3E44;
		for (double z = HINGE; z < LeviathanShape.SNOUT - 0.1; z += 1.5) {
			double to = Math.min(LeviathanShape.SNOUT, z + 1.5);
			for (int k = -2; k < 2; k++) {
				for (int c = 0; c < 4; c++) {
					double at = c == 0 || c == 3 ? z : to;
					double share = (c < 2 ? k : k + 1) / 2.0;
					double x = share * LeviathanShape.skin(at, -LIP)[0];
					// The palate arches, the tongue swells.
					double y = lip(at) + lift + (side > 0 ? 1.1 : 0.5) * (1 - share * share) * Math.min(1, (LeviathanShape.SNOUT - at) / 6);
					out.addVertex(pose.last(), (float) x, (float) y, (float) at).setColor(red).setUv((float) (at / 8), (float) (x / 8)).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose.last(), 0, -side, 0);
				}
			}
		}
	}

	/** Plates of horn hanging from the upper jaw. */
	private void baleen(Leviathan beast, PoseStack pose, VertexConsumer out) {
		int light = light(beast, 0, 0, 47);
		for (int side = -1; side <= 1; side += 2) {
			for (double z = HINGE + 2; z < LeviathanShape.SNOUT - 1; z += 2) {
				for (int c = 0; c < 4; c++) {
					double at = Math.min(LeviathanShape.SNOUT - 0.6, c == 0 || c == 3 ? z : z + 2);
					boolean low = c > 1;
					double x = side * LeviathanShape.skin(at, -LIP)[0] * (low ? 0.8 : 0.9);
					double y = lip(at) + (low ? -2.4 * Math.min(1, (LeviathanShape.SNOUT - at) / 5 + 0.2) : 0.1);
					out.addVertex(pose.last(), (float) x, (float) y, (float) at).setColor(-1).setUv((float) (at / 2), low ? 1 : 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose.last(), side, 0, 0);
				}
			}
		}
	}

	/** A flat limb with an edge: from its root outwards, swept back and bending. */
	private void fin(Leviathan beast, PoseStack pose, VertexConsumer out, int side, double x, double y, double z, double span, double chord, double sweep, double bend, double thick) {
		int parts = 8;
		double[][] last = null;
		for (int i = 0; i <= parts; i++) {
			double t = (double) i / parts;
			double a = bend * (0.4 + t);
			double px = x + side * span * t * Math.cos(a);
			double py = y + span * t * Math.sin(a);
			double wide = chord * (1 - 0.86 * Math.pow(t, 1.7));
			double front = z + wide * 0.5 - sweep * t * t;
			double h = thick * (1 - 0.8 * t);
			double[][] rim = {{px, py, front}, {px, py + h * 0.5, front - wide * 0.35}, {px, py, front - wide}, {px, py - h * 0.5, front - wide * 0.35}};
			if (last != null) {
				int light = light(beast, px, py, front - wide * 0.4);
				for (int k = 0; k < 4; k++) {
					int n = (k + 1) % 4;
					float up = k < 2 ? 1 : -1;
					for (double[] at : new double[][] {last[k], last[n], rim[n], rim[k]}) {
						out.addVertex(pose.last(), (float) at[0], (float) at[1], (float) at[2]).setColor(k < 2 ? color(at[2], 1.2, 0.95) : color(-10, -0.5, 0.95)).setUv((float) (at[2] / 8), (float) (at[0] / 8)).setOverlay(OverlayTexture.NO_OVERLAY)
							.setLight(light).setNormal(pose.last(), 0, up, 0);
					}
				}
			}
			last = rim;
		}
	}

	private void eyes(Leviathan beast, PoseStack pose, VertexConsumer out) {
		// Heavy lids in its sleep, wide open in its fever, half closed in peace.
		double open = beast.mode() == Leviathan.Mode.ASLEEP ? 0.1 : beast.free() ? 0.7 : 1;
		for (int side = -1; side <= 1; side += 2) {
			double low = 0.16 - 0.17 * open;
			double high = 0.16 + 0.17 * open;
			patch(beast, pose, out, 30.2, 33.6, side > 0 ? low : PI - low, side > 0 ? high : PI - high, 0, 0.12, 1, LightTexture.pack(11, 0), 0);
		}
	}

	/** A picture that lies on the skin. */
	private void patch(Leviathan beast, PoseStack pose, VertexConsumer out, double z0, double z1, double a0, double a1, double time, double off, float shade, int light, float shift) {
		int n = 3;
		int color = 0xFF000000 | channel(shade) << 16 | channel(shade) << 8 | channel(shade);
		for (int i = 0; i < n; i++) {
			for (int k = 0; k < n; k++) {
				for (int c = 0; c < 4; c++) {
					double u = (i + (c == 1 || c == 2 ? 1 : 0)) / (double) n;
					double v = (k + (c > 1 ? 1 : 0)) / (double) n;
					double z = z0 + (z1 - z0) * u;
					double a = a0 + (a1 - a0) * v;
					double[] at = LeviathanShape.skin(z, a);
					float x = (float) (at[0] + off * Math.signum(at[0]));
					float y = (float) (at[1] + LeviathanShape.stroke(z, time, beast.strength));
					float wide = z1 - z0 > 5 ? 0.5F : 1;
					out.addVertex(pose.last(), x, y, (float) z).setColor(color).setUv(shift + (float) u * wide, 1 - (float) v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose.last(), Math.signum(x), 0, 0);
				}
			}
		}
	}

	@Override
	public ResourceLocation getTextureLocation(Leviathan beast) {
		return HIDE;
	}
}
