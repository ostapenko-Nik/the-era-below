package com.lostworld.world;

import com.lostworld.LostWorld;
import com.lostworld.world.Cavern.Column;
import com.lostworld.world.Cavern.Fluid;
import com.lostworld.world.Cavern.Point;
import com.lostworld.world.Cavern.Zone;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

/** The scorched lands: the cliff behind the lake, claws of rock, the bones in the lake, vents and charred trees. */
final class LavaBuilder {
	private static final BlockState LAVA = Blocks.LAVA.defaultBlockState();
	private static final BlockState AIR = Blocks.CAVE_AIR.defaultBlockState();
	private static final double CLIFF = 0.9;
	/** How far to both sides of the fall the cliff is carved, and how deep in front of and behind its edge. */
	private static final int WIDE = 96;
	private static final int FRONT = 17;
	private static final int BACK = 13;
	private static final int TOP = 24;

	private final CavernBuilder builder;
	private final Cavern cavern;
	private final long seed;

	LavaBuilder(CavernBuilder builder, Cavern cavern) {
		this.builder = builder;
		this.cavern = cavern;
		this.seed = cavern.seed;
	}

	void run() {
		Point centre = cavern.toWorld(cavern.plan.lava);
		if (builder.far(centre.x(), centre.z(), 330)) {
			return;
		}
		builder.columns((x, z, c) -> cliff(x, z, c));
		builder.columns(this::glow);
		claws(centre);
		bones();
		builder.columns(this::dress);
		trees();
	}

	/** Burnt rock for every slope and wall in here. */
	BlockState rock(int x, int y, int z) {
		double n = Noise.at(seed + 170, x * 0.06, y * 0.13, z * 0.06);
		double speck = Noise.rand(seed + 171, x, y, z);
		double vein = Math.abs(Noise.at(seed + 172, x * 0.045, y * 0.045, z * 0.045)) + 0.4 * Math.abs(Noise.at(seed + 173, x * 0.1, y * 0.1, z * 0.1));
		if (vein < 0.03) {
			return speck < 0.12 ? LostWorld.DEEPSLATE_AMBERITE_ORE.defaultBlockState() : Blocks.MAGMA_BLOCK.defaultBlockState();
		}
		if (n > 0.3) {
			return (speck < 0.15 ? Blocks.OBSIDIAN : Blocks.BLACKSTONE).defaultBlockState();
		}
		if (n > 0.02) {
			return (speck < 0.6 ? Blocks.BLACKSTONE : Blocks.BASALT).defaultBlockState();
		}
		return (n < -0.3 ? Blocks.TUFF : speck < 0.25 ? Blocks.BASALT : speck < 0.32 ? Blocks.COBBLED_DEEPSLATE : Blocks.SMOOTH_BASALT).defaultBlockState();
	}

	/** Where the rock face stands at this height, in blocks towards the lake: ribs, hollows and shelves, nowhere flat. */
	private double face(double t, double y) {
		double f = 7.5 * Noise.at(seed + 174, t * 0.05, y * 0.035, 0.5) + 4.2 * Noise.at(seed + 175, t * 0.13, y * 0.1, 0.5) + 2 * Noise.at(seed + 176, t * 0.34, y * 0.3, 0.5);
		// Shelves: the wall leans out slowly on the way down and then drops back.
		double shelf = y / 11 + 1.1 * Noise.at(seed + 177, t * 0.045, 2.5);
		f += 4.2 * (Math.ceil(shelf) - shelf) * (0.5 + Noise.at(seed + 178, t * 0.06, Math.floor(shelf) * 3.3));
		// A skirt of fallen rock at the foot.
		return f + 6 * Math.pow(Noise.smooth(Cavern.LAVA_LEVEL + 20, Cavern.LAVA_LEVEL, y), 2);
	}

	private void cliff(int x, int z, Column c) {
		if (c.d < 0.78 || c.d > 0.99 || c.notch < 2) {
			return;
		}
		double u = cavern.u(x, z);
		double v = cavern.v(x, z);
		double t = cavern.sideways(u, v);
		double along = u * cavern.plan.lava.u() + v * cavern.plan.lava.v();
		if (along < 0.25 || Math.abs(t) > WIDE || c.zone != Zone.LAVA && c.zone != Zone.ASH) {
			return;
		}
		double gradient = Noise.hypot(cavern.wallDistance(x + 2, z) - cavern.wallDistance(x - 2, z), cavern.wallDistance(x, z + 2) - cavern.wallDistance(x, z - 2)) / 4;
		double b = (c.d - CLIFF) / Math.max(0.0012, gradient);
		if (b < -FRONT || b > BACK) {
			return;
		}
		// The rock runs out smoothly at both ends and next to the lava falls, which have cut their own way.
		double calm = (1 - Noise.smooth(WIDE - 24, WIDE, Math.abs(t))) * Noise.smooth(2, 12, c.notch);
		// The height of the cliff here, taken from its top a little way in.
		double crest = b >= 0 ? c.floor : TOP + 5 + 6 * Noise.at(seed + 10, x * 0.05, z * 0.05) - Math.max(0, Math.abs(t) - 24 - 9 * Noise.at(seed + 131, x * 0.03, z * 0.03)) * 1.5;
		crest = Math.min(crest, c.ceil - 3);
		int bottom = Cavern.LAVA_LEVEL - 5;
		for (int y = bottom; y <= Math.max(crest, TOP); y++) {
			double f = calm * face(t, Math.min(y, TOP + 2));
			if (b + f > 0 && y <= crest) {
				if (b < 4) {
					builder.set(x, y, z, rock(x, y, z));
				}
			} else if (b >= 0 && y <= TOP) {
				builder.set(x, y, z, y <= Cavern.LAVA_LEVEL ? LAVA : AIR);
			}
		}
	}

	/** The banks of the lava falls glow. */
	private void glow(int x, int z, Column c) {
		if (c.notch < 0 || c.notch > 3 || !c.open()) {
			return;
		}
		for (int y = Cavern.LAVA_LEVEL; y <= Math.min(c.floor, c.notchTop + 1); y++) {
			if (Noise.at(seed + 180, x * 0.21, y * 0.27, z * 0.21) > 0.08 + 0.14 * c.notch) {
				builder.set(x, y, z, Blocks.MAGMA_BLOCK.defaultBlockState());
			}
		}
	}

	/** Curved horns of black rock that reach out of the lake, alone and in groups like fingers. */
	private void claws(Point centre) {
		for (int i = 0; i < 26; i++) {
			double a = Noise.rand(seed, i, 183, 0) * Math.PI * 2;
			double r = 46 + 62 * Noise.rand(seed, i, 184, 0);
			int fingers = Noise.rand(seed, i, 185, 0) < 0.3 ? 5 : 1;
			double turn = Noise.rand(seed, i, 186, 0) * Math.PI * 2;
			double px = centre.x() + Math.cos(a) * r;
			double pz = centre.z() + Math.sin(a) * r;
			if (builder.far(px, pz, 30)) {
				continue;
			}
			boolean free = true;
			for (int k = 0; k < 3; k++) {
				double[] fall = cavern.fall(cavern.lavaFalls() + k, 14);
				free &= Noise.hypot(px - fall[2], pz - fall[3]) > 48;
			}
			if (!free) {
				continue;
			}
			for (int k = 0; k < fingers; k++) {
				double spread = (k - (fingers - 1) / 2.0) * 0.5;
				double bx = px + Math.cos(turn + spread) * (fingers > 1 ? 9 : 0);
				double bz = pz + Math.sin(turn + spread) * (fingers > 1 ? 9 : 0);
				Column c = cavern.column((int) Math.floor(bx), (int) Math.floor(bz));
				if (c.zone != Zone.LAVA || c.floor > Cavern.LAVA_LEVEL + 4 || c.d > 0.86) {
					continue;
				}
				double height = (fingers > 1 ? 15 : 12) + 16 * Noise.rand(seed, i, 187, k);
				double hook = height * (0.45 + 0.3 * Noise.rand(seed, i, 188, k));
				double way = fingers > 1 ? turn + spread + Math.PI : turn;
				for (double t = 0; t <= 1; t += 0.4 / height) {
					double lean = hook * t * t;
					double thick = 3.1 * Math.pow(1 - t, 0.75) + 0.35;
					builder.ball(bx + Math.cos(way) * lean, Cavern.LAVA_LEVEL - 5 + (height + 5) * Math.sin(t * 1.35) / Math.sin(1.35), bz + Math.sin(way) * lean, thick, this::rock);
				}
			}
		}
	}

	/** Something huge once walked into the lake. */
	private void bones() {
		for (int i = 0; i < 2; i++) {
			double a = 2.1 + i * 2.6 + Noise.rand(seed, i, 189, 0);
			Point from = cavern.toWorld(cavern.plan.lava.u() + Math.cos(a) * 0.145, cavern.plan.lava.v() + Math.sin(a) * 0.145);
			Point to = cavern.toWorld(cavern.plan.lava.u() + Math.cos(a + 0.5) * 0.09, cavern.plan.lava.v() + Math.sin(a + 0.5) * 0.09);
			if (!builder.far((from.x() + to.x()) / 2, (from.z() + to.z()) / 2, 60) && cavern.wallDistance(from.x(), from.z()) < 0.84) {
				builder.skeleton(from.x(), Cavern.LAVA_LEVEL + 9, from.z(), to.x(), Cavern.LAVA_LEVEL + 5, to.z(), 13, false);
			}
		}
	}

	private void dress(int x, int z, Column c) {
		if (c.zone != Zone.LAVA && c.zone != Zone.ASH && c.zone != Zone.ARENA || !c.open() || c.fluid != Fluid.NONE) {
			return;
		}
		int y = c.floor + 1;
		if (!CavernBuilder.isEmpty(builder.get(x, y, z)) || !CavernBuilder.isEmpty(builder.get(x, y + 1, z))) {
			return;
		}
		double roll = Noise.rand(seed, x, 190, z);
		if (c.zone == Zone.ARENA) {
			return;
		}
		if (roll < (c.zone == Zone.LAVA ? 0.004 : 0.0012) && !c.crust) {
			builder.set(x, c.floor, z, LostWorld.FIRE_VENT.defaultBlockState());
		} else if (c.zone == Zone.ASH) {
			if (roll < 0.02) {
				builder.set(x, y, z, Blocks.DEAD_BUSH.defaultBlockState());
			} else if (roll < 0.022) {
				builder.set(x, c.floor, z, Blocks.SOUL_SOIL.defaultBlockState());
				builder.set(x, y, z, Blocks.SOUL_FIRE.defaultBlockState());
			}
		}
	}

	private void trees() {
		int size = 13;
		for (int i = Math.floorDiv(builder.minX() - 8, size); i <= Math.floorDiv(builder.minX() + 24, size); i++) {
			for (int j = Math.floorDiv(builder.minZ() - 8, size); j <= Math.floorDiv(builder.minZ() + 24, size); j++) {
				if (Noise.rand(seed, i, 196, j) > 0.55) {
					continue;
				}
				int x = (int) ((i + Noise.rand(seed, i, 197, j)) * size);
				int z = (int) ((j + Noise.rand(seed, i, 198, j)) * size);
				Column c = cavern.column(x, z);
				if (c.zone == Zone.ASH && c.open() && c.ceil - c.floor > 18) {
					charred(x, c.floor + 1, z);
				}
			}
		}
	}

	/** What is left of a tree: a black trunk with a few bare arms. */
	private void charred(int x, int y, int z) {
		int height = 5 + (int) (9 * Noise.rand(seed, x, 191, z));
		BlockState wood = Blocks.POLISHED_BASALT.defaultBlockState();
		for (int k = 0; k < height; k++) {
			builder.set(x, y + k, z, wood);
		}
		for (int i = 0; i < 4; i++) {
			double a = Noise.rand(seed, x, 192 + i, z) * Math.PI * 2;
			double start = height * (0.45 + 0.13 * i);
			for (double t = 1; t < 2 + height * 0.25; t += 0.5) {
				builder.setIfEmpty((int) Math.floor(x + 0.5 + Math.cos(a) * t), (int) (y + start + t * 0.7), (int) Math.floor(z + 0.5 + Math.sin(a) * t),
					Blocks.BASALT.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Math.abs(Math.cos(a)) > 0.7 ? Direction.Axis.X : Direction.Axis.Z));
			}
		}
	}
}
