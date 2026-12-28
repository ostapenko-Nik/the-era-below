package com.lostworld.shots;

import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayDeque;

import javax.imageio.ImageIO;

import com.lostworld.world.Cavern;

/** Draws caverns from above without starting the game, and checks the water. Arguments: output file, seeds. */
public final class CavernMap {
	private CavernMap() {
	}

	public static void main(String[] args) throws Exception {
		int size = Cavern.MAX_REACH * 2;
		int count = args.length - 1;
		BufferedImage image = new BufferedImage(size * Math.min(3, count), size * ((count + 2) / 3), BufferedImage.TYPE_INT_RGB);
		for (int n = 0; n < count; n++) {
			long start = System.nanoTime();
			Cavern cavern = new Cavern(Long.parseLong(args[n + 1]) * 7919, 0, 0, 80);
			double ms = (System.nanoTime() - start) / 1e6;
			Cavern.Column[][] map = new Cavern.Column[size][size];
			for (int x = 0; x < size; x++) {
				for (int z = 0; z < size; z++) {
					map[x][z] = cavern.column(x - size / 2, z - size / 2);
				}
			}
			int water = 0;
			int leaks = 0;
			for (int x = 1; x < size - 1; x++) {
				for (int z = 1; z < size - 1; z++) {
					Cavern.Column c = map[x][z];
					int rgb = 0x101014;
					if (c.open()) {
						int shade = Math.clamp((c.floor + 58) * 5, 20, 255);
						int relief = Math.clamp((c.floor - map[x - 1][z - 1].floor) * 14, -50, 50);
						int g = Math.clamp(shade + relief, 0, 255);
						rgb = switch (c.zone) {
							case CHASM -> 0x401050 + (g / 4 << 8);
							case LAVA -> g / 2 << 16 | g / 3 << 8 | g / 3;
							case PLATES -> c.plate > c.floor ? 0xA0A0A0 : 0x504030;
							case ASH -> g / 2 << 16 | g / 2 << 8 | g / 2;
							case NEST -> 0xC09030;
							case ARENA -> 0xB03020;
							case SHAFT -> 0xA0E0FF;
							default -> g / 2 << 16 | g << 8 | g / 3;
						};
						boolean wet = c.fluid == Cavern.Fluid.WATER && c.floor < c.fluidLevel;
						if (wet) {
							water++;
							rgb = c.zone == Cavern.Zone.LAKE ? 0x2060C0 - Math.min(80, (c.fluidLevel - c.floor) * 12) : 0x40A0FF;
							for (int[] o : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
								Cavern.Column b = map[x + o[0]][z + o[1]];
								boolean holds = b.floor >= c.fluidLevel || b.fluid == Cavern.Fluid.WATER || b.fallTop > Integer.MIN_VALUE;
								if (!holds) {
									leaks++;
									rgb = 0xFF0000;
									break;
								}
							}
						}
						if (c.fallTop > Integer.MIN_VALUE) {
							rgb = c.fluid == Cavern.Fluid.LAVA ? 0xFF8000 : 0xFFFFFF;
						} else if (c.fluid == Cavern.Fluid.LAVA) {
							rgb = 0xE05010;
						}
					}
					image.setRGB(n % 3 * size + x, n / 3 * size + z, rgb);
				}
			}
			System.out.printf("seed %s: built in %.0f ms, water %d, leaks %d, lakes %s%n", args[n + 1], ms, water, leaks, lakes(map));
		}
		ImageIO.write(image, "png", new File(args[0]));
	}

	private static String lakes(Cavern.Column[][] map) {
		StringBuilder out = new StringBuilder();
		boolean[][] seen = new boolean[map.length][map.length];
		for (int x = 0; x < map.length; x++) {
			for (int z = 0; z < map.length; z++) {
				if (seen[x][z] || map[x][z].zone != Cavern.Zone.LAKE || map[x][z].fluid != Cavern.Fluid.WATER) {
					continue;
				}
				int area = 0;
				int level = map[x][z].fluidLevel;
				ArrayDeque<int[]> open = new ArrayDeque<>();
				open.add(new int[] {x, z});
				seen[x][z] = true;
				while (!open.isEmpty()) {
					int[] p = open.poll();
					area++;
					for (int[] o : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
						int a = p[0] + o[0];
						int b = p[1] + o[1];
						if (a >= 0 && b >= 0 && a < map.length && b < map.length && !seen[a][b]
							&& map[a][b].zone == Cavern.Zone.LAKE && map[a][b].fluid == Cavern.Fluid.WATER) {
							seen[a][b] = true;
							open.add(new int[] {a, b});
						}
					}
				}
				if (area > 40) {
					out.append(area).append('@').append(level).append(' ');
				}
			}
		}
		return out.toString();
	}
}
