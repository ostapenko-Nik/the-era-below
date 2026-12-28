package com.lostworld.world;

import com.lostworld.LostWorld;
import com.lostworld.block.BeamLensBlock;
import com.lostworld.block.MirrorBlock;
import com.lostworld.block.StoneEyeBlock;
import com.lostworld.block.TideLockBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.entity.DecoratedPotBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.ChunkAccess;

/**
 * The city of those who lived here before the water rose: an avenue, houses, two bell towers and a great temple. Under the temple's roof
 * the air has stayed. One gate opens to levers, the next to light, and behind them lies what the city could not take along.
 * Places are written as (a, h, c): a to the east, h above the pavement, c to the south, where the gate is.
 */
final class SunkenCity {
	static final int REACH = 56;
	private static final BlockState WATER = Blocks.WATER.defaultBlockState();
	private static final BlockState AIR = Blocks.CAVE_AIR.defaultBlockState();
	private static final BlockState BRICK = LostWorld.SUNKEN_BRICKS.defaultBlockState();
	private static final BlockState TILE = LostWorld.SUNKEN_TILES.defaultBlockState();
	private static final BlockState RELIEF = LostWorld.SUNKEN_RELIEF.defaultBlockState();
	private static final BlockState SEAL = LostWorld.SEAL_STONE.defaultBlockState();
	private static final BlockState LAMP = Blocks.SEA_LANTERN.defaultBlockState();
	private static final BlockState COPPER = Blocks.OXIDIZED_CUT_COPPER.defaultBlockState();
	private static final BlockState TUFF = Blocks.TUFF_BRICKS.defaultBlockState();
	/** Mirrors of the hall of light and how each has to stand: place a, place c, turned. */
	private static final int[][] MIRRORS = {{5, -9, 0}, {5, -16, 1}, {-5, -16, 0}, {-5, -12, 1}, {0, -12, 0}, {8, -13, 0}, {-8, -18, 1}};
	/** Houses: middle a, middle c, half the width, half the depth. */
	private static final int[][] HOUSES = {{24, 16, 4, 5}, {-25, 17, 5, 4}, {23, 33, 4, 4}, {-22, 34, 5, 5}, {40, 24, 5, 4}, {-41, 22, 4, 5}, {27, -22, 5, 5}, {-28, -23, 4, 5}, {42, -20, 4, 4}, {-42, -18, 5, 4},
		{13, -42, 5, 4}, {-14, -43, 5, 5}, {30, -38, 4, 4}, {-31, -38, 4, 4}};

	private final ChunkAccess chunk;
	private final long seed;
	private final int x;
	private final int y;
	private final int z;
	/** Which of the five eyes are open. */
	private final int code;

	/** @param y the pavement */
	SunkenCity(ChunkAccess chunk, long seed, int x, int y, int z) {
		this.chunk = chunk;
		this.seed = Noise.hash(seed, x, 700, z);
		this.x = x;
		this.y = y;
		this.z = z;
		// Neither all of them nor none.
		code = 1 + (int) (rand(1, 1, 1) * 30);
	}

	private double rand(int a, int b, int c) {
		return Noise.rand(seed, a, b, c);
	}

	private boolean mine(int a, int c) {
		return x + a >> 4 == chunk.getPos().x && z + c >> 4 == chunk.getPos().z;
	}

	private void put(int a, int h, int c, BlockState state) {
		if (!mine(a, c)) {
			return;
		}
		BlockPos pos = new BlockPos(x + a, y + h, z + c);
		if (chunk.getBlockEntity(pos) != null) {
			chunk.removeBlockEntity(pos);
		}
		chunk.setBlockState(pos, state, false);
		if (state.getBlock() instanceof EntityBlock block) {
			BlockEntity entity = block.newBlockEntity(pos, state);
			if (entity != null) {
				chunk.setBlockEntity(entity);
			}
		}
	}

	private BlockEntity at(int a, int h, int c) {
		return mine(a, c) ? chunk.getBlockEntity(new BlockPos(x + a, y + h, z + c)) : null;
	}

	private void chest(int a, int h, int c, Direction facing, String table, boolean wet) {
		put(a, h, c, Blocks.CHEST.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing).setValue(BlockStateProperties.WATERLOGGED, wet));
		if (at(a, h, c) instanceof RandomizableContainerBlockEntity box) {
			box.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, LostWorld.id("chests/" + table)), Noise.hash(seed, a, h, c));
		}
	}

	private void pot(int a, int h, int c, boolean wet) {
		put(a, h, c, Blocks.DECORATED_POT.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, wet));
		if (at(a, h, c) instanceof DecoratedPotBlockEntity pot) {
			pot.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, LostWorld.id("pots/city")), Noise.hash(seed, a, h, c));
		}
	}

	void build() {
		int minX = chunk.getPos().getMinBlockX() - x;
		int minZ = chunk.getPos().getMinBlockZ() - z;
		if (minX > REACH || minX < -REACH - 16 || minZ > REACH || minZ < -REACH - 16) {
			return;
		}
		for (int a = minX; a < minX + 16; a++) {
			for (int c = minZ; c < minZ + 16; c++) {
				pavement(a, c);
			}
		}
		colonnade();
		for (int i = 0; i < HOUSES.length; i++) {
			house(HOUSES[i][0], HOUSES[i][1], HOUSES[i][2], HOUSES[i][3], i);
		}
		tower(33, -3);
		tower(-33, -3);
		for (int a = Math.max(minX, -16); a < Math.min(minX + 16, 17); a++) {
			for (int c = Math.max(minZ, -31); c < Math.min(minZ + 16, 24); c++) {
				for (int h = -5; h <= 26; h++) {
					BlockState state = temple(a, h, c);
					if (state != null) {
						put(a, h, c, state);
					}
				}
			}
		}
		furnish();
	}

	// ---- streets -----------------------------------------------------------------------------------------------

	private void pavement(int a, int c) {
		double r = Noise.hypot(a, c);
		if (r > SeaShape.CITY_RADIUS) {
			return;
		}
		boolean avenue = Math.abs(a) <= 3 && c > 20;
		boolean cross = Math.abs(c + 3) <= 2 && Math.abs(a) > 15 && Math.abs(a) < 46;
		boolean ring = Math.abs(r - 21) < 0 || Math.abs(a) <= 19 && c > -35 && c <= 24;
		double worn = Noise.at(seed + 1, a / 7.0, c / 7.0);
		if (avenue || cross || ring ? worn < 0.42 : worn < -0.22) {
			put(a, 0, c, avenue && Math.abs(a) == 3 || cross && Math.abs(c + 3) == 2 ? COPPER : rand(a, 2, c) < 0.7 ? TILE : (rand(a, 3, c) < 0.5 ? Blocks.POLISHED_TUFF : Blocks.TUFF_BRICKS).defaultBlockState());
			for (int h = 1; h < 4; h++) {
				put(a, h, c, WATER);
			}
		}
	}

	private void colonnade() {
		for (int i = 0; i < 5; i++) {
			int c = 26 + i * 6;
			int[] tall = new int[2];
			for (int s = 0; s < 2; s++) {
				int a = s == 0 ? -6 : 6;
				tall[s] = rand(i, 10 + s, 4) < 0.35 ? 2 + (int) (rand(i, 12, s) * 3) : 8;
				column(a, c, tall[s], tall[s] == 8);
			}
			if (tall[0] == 8 && tall[1] == 8 && rand(i, 14, 1) < 0.75) {
				for (int a = -7; a <= 7; a++) {
					put(a, 10, c, a % 3 == 0 ? RELIEF : BRICK);
					put(a, 11, c, COPPER);
				}
				put(0, 9, c, LAMP);
			}
		}
	}

	private void column(int a, int c, int tall, boolean whole) {
		for (int i = -1; i <= 1; i++) {
			for (int j = -1; j <= 1; j++) {
				put(a + i, 1, c + j, Blocks.POLISHED_TUFF.defaultBlockState());
				if (whole) {
					put(a + i, tall + 1, c + j, i == 0 && j == 0 ? LAMP : Blocks.CHISELED_TUFF.defaultBlockState());
				}
			}
		}
		for (int h = 2; h <= tall; h++) {
			put(a, h, c, h == tall / 2 ? RELIEF : Blocks.POLISHED_TUFF.defaultBlockState());
		}
	}

	/** Four walls and what is left of a roof. */
	private void house(int ma, int mc, int wa, int wc, int n) {
		if (Math.abs(x + ma - chunk.getPos().getMiddleBlockX()) > wa + 12 || Math.abs(z + mc - chunk.getPos().getMiddleBlockZ()) > wc + 12) {
			return;
		}
		int tall = 5 + (int) (rand(n, 20, 0) * 3);
		// The door looks to the middle of the city.
		boolean along = Math.abs(ma) > Math.abs(mc);
		int door = along ? -Integer.signum(ma) : -Integer.signum(mc);
		for (int i = -wa; i <= wa; i++) {
			for (int j = -wc; j <= wc; j++) {
				put(ma + i, 0, mc + j, TILE);
				boolean wall = Math.abs(i) == wa || Math.abs(j) == wc;
				boolean corner = Math.abs(i) == wa && Math.abs(j) == wc;
				double left = tall + 4.5 * Noise.at(seed + 30 + n, (ma + i) / 5.0, (mc + j) / 5.0) - 1;
				for (int h = 1; h <= tall + 2; h++) {
					BlockState state = WATER;
					if (wall && h <= (corner ? Math.max(left + 1, 3) : left) && h <= tall) {
						boolean opening = along ? i == door * wa && Math.abs(j) <= 1 && h <= 3 : j == door * wc && Math.abs(i) <= 1 && h <= 3;
						boolean window = !corner && h == 3 && (Math.abs(i) == wa ? Math.abs(j) == 2 : Math.abs(i) == 2);
						state = opening || window ? WATER : corner ? Blocks.POLISHED_TUFF.defaultBlockState() : h == tall ? COPPER : rand(ma + i, h, mc + j) < 0.12 ? Blocks.MOSS_BLOCK.defaultBlockState() : TUFF;
					} else if (h == tall + 1 && left > tall + 0.4) {
						state = COPPER;
					}
					put(ma + i, h, mc + j, state);
				}
			}
		}
		int back = along ? 0 : 1;
		int ca = along ? ma - door * (wa - 1) : ma;
		int cc = along ? mc : mc - door * (wc - 1);
		if (rand(n, 21, 0) < 0.6) {
			chest(ca, 1, cc, along ? door > 0 ? Direction.EAST : Direction.WEST : door > 0 ? Direction.SOUTH : Direction.NORTH, "sunken_house", true);
		} else {
			put(ca, 1, cc, LAMP);
		}
		for (int k = 0; k < 3; k++) {
			int side = k == 0 ? -1 : 1;
			pot(ca + (back == 1 ? side * (k == 2 ? wa - 1 : 2) : 0), 1, cc + (back == 1 ? 0 : side * (k == 2 ? wc - 1 : 2)), true);
		}
	}

	/** A bell tower. Its bell is gone, but under the dome there is still something to breathe. */
	private void tower(int ma, int mc) {
		for (int i = -7; i <= 7; i++) {
			for (int j = -7; j <= 7; j++) {
				double r = Noise.hypot(i, j);
				if (r > 6.6) {
					continue;
				}
				for (int h = 0; h <= 27; h++) {
					double wide = h <= 1 ? 6.6 : h < 19 ? 5.6 : 5.6 * Math.sqrt(Math.max(0, 1 - Math.pow((h - 19) / 6.6, 2)));
					if (r > wide) {
						if (h > 0 && h < 19) {
							put(ma + i, h, mc + j, WATER);
						}
						continue;
					}
					boolean shell = r > wide - 1.4 || h > 19 && r > 5.6 * Math.sqrt(Math.max(0, 1 - Math.pow((h - 18) / 6.6, 2))) - 0.9;
					BlockState state;
					if (h == 0) {
						state = TILE;
					} else if (shell) {
						boolean window = h > 3 && h < 13 && h % 5 < 2 && (Math.abs(i) < 1 || Math.abs(j) < 1);
						boolean gate = h <= 4 && h > 0 && Math.abs(j) <= 1 && i * ma < 0;
						state = gate || window ? WATER : h >= 19 ? COPPER : h == 14 || h == 18 ? RELIEF : BRICK;
					} else if (h == 14) {
						state = r < 1.8 ? WATER : TILE;
					} else {
						state = h > 14 ? AIR : WATER;
					}
					put(ma + i, h, mc + j, state);
				}
			}
		}
		put(ma, 24, mc, LAMP);
		put(ma + 3, 15, mc, LAMP);
		chest(ma - 3, 15, mc, Direction.EAST, "bell_tower", false);
		pot(ma, 15, mc + 3, false);
		pot(ma, 15, mc - 3, false);
	}

	// ---- the temple --------------------------------------------------------------------------------------------

	private static boolean in(int a, int h, int c, int wa, int h0, int h1, int c0, int c1) {
		return Math.abs(a) <= wa && h >= h0 && h <= h1 && c >= c0 && c <= c1;
	}

	/** The solid of the building, tier upon tier. */
	private static boolean body(int a, int h, int c) {
		return in(a, h, c, 15, 0, 10, -31, 20) || in(a, h, c, 12, 11, 14, -28, 17) || in(a, h, c, 8, 15, 18, -23, 12) || in(a, h, c, 4, 19, 20, -14, 3);
	}

	/** Air and water inside; null where there is stone. */
	private static BlockState hollow(int a, int h, int c) {
		if (in(a, h, c, 11, 1, 8, 9, 18) || in(a, h, c, 3, 1, 7, 19, 20) || in(a, h, c, 2, 8, 8, 19, 20)) {
			return WATER;
		}
		// From the flooded hall one dives under the wall and comes up in the dry.
		if (in(a, h, c, 2, -4, 0, 10, 12) || in(a, h, c, 2, -4, -2, 3, 12) || in(a, h, c, 2, -4, 0, 3, 5)) {
			return WATER;
		}
		if (in(a, h, c, 10, 1, 7, -5, 6) || in(a, h, c, 1, 1, 4, -7, -6) || in(a, h, c, 10, 1, 7, -19, -8) || in(a, h, c, 1, 1, 4, -21, -20) || in(a, h, c, 8, 1, 6, -28, -22)) {
			return AIR;
		}
		return null;
	}

	private BlockState temple(int a, int h, int c) {
		BlockState inside = hollow(a, h, c);
		if (inside != null) {
			return inside;
		}
		if (h < 1) {
			// Lined all around, so that neither sand nor sea gets in.
			return in(a, h, c, 15, h, h, -31, 20) ? h == 0 ? TILE : BRICK : null;
		}
		if (body(a, h, c)) {
			boolean skin = !body(a + 1, h, c) || !body(a - 1, h, c) || !body(a, h, c + 1) || !body(a, h, c - 1);
			boolean top = !body(a, h + 1, c);
			if (h > 8 && skin && Noise.at(seed + 3, a / 4.0, h / 4.0, c / 4.0) > 0.42) {
				return WATER;
			}
			if (h == 8 && !skin && Math.floorMod(a, 5) == 0 && Math.floorMod(c, 5) == 0 && hollow(a, 7, c) != null) {
				return LAMP;
			}
			if (hollow(a, 6, c) != null && h == 7 || top && skin) {
				return COPPER;
			}
			if (skin) {
				int run = Math.abs(a) == 15 || Math.abs(a) == 12 || Math.abs(a) == 8 ? c : a;
				if (h == 1) {
					return Blocks.POLISHED_TUFF.defaultBlockState();
				}
				if (Math.floorMod(run, 6) == 0) {
					return h == 5 || h == 9 ? LAMP : Blocks.POLISHED_TUFF.defaultBlockState();
				}
				return h == 6 ? RELIEF : BRICK;
			}
			return h == 5 && (hollow(a + 1, h, c) != null || hollow(a - 1, h, c) != null || hollow(a, h, c + 1) != null || hollow(a, h, c - 1) != null) ? RELIEF : BRICK;
		}
		// A light on the roof that is seen from far off.
		if (h > 20 && h < 26 && Math.abs(a) <= 2 && Math.abs(c + 5) <= 2) {
			boolean post = Math.abs(a) == 2 && Math.abs(c + 5) == 2;
			return h == 25 ? COPPER : post ? Blocks.POLISHED_TUFF.defaultBlockState() : Math.abs(a) <= 1 && Math.abs(c + 5) <= 1 && h < 25 ? LAMP : WATER;
		}
		return h < 24 && Math.abs(a) <= 16 && c >= -31 && c < 24 ? WATER : null;
	}

	private void furnish() {
		// Two watchers beside the gate.
		for (int s = -1; s <= 1; s += 2) {
			int a = s * 7;
			for (int i = -1; i <= 1; i++) {
				for (int j = -1; j <= 1; j++) {
					for (int h = 1; h <= 9; h++) {
						boolean head = h > 6;
						put(a + i, h, 23 + j, h == 1 || h == 6 ? COPPER : head ? j == 1 && h == 8 && i != 0 ? eye(true) : BRICK : i == 0 && j == 1 ? RELIEF : BRICK);
					}
				}
			}
			put(a, 10, 23, COPPER);
			for (int c = 12; c <= 16; c += 4) {
				for (int h = 1; h <= 8; h++) {
					put(s * 7, h, c, h == 4 ? RELIEF : Blocks.POLISHED_TUFF.defaultBlockState());
				}
			}
			pot(s * 10, 1, 17, true);
			pot(s * 10, 1, 10, true);
		}
		// What the eyes in the first hall say, the levers in the second have to repeat.
		BlockPos[] levers = new BlockPos[5];
		for (int i = 0; i < 5; i++) {
			put(-6 + 3 * i, 5, 8, eye((code >> i & 1) == 1));
			int a = -6 + 3 * i;
			put(a, 1, 0, Blocks.REDSTONE_LAMP.defaultBlockState());
			put(a, 2, 0, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR).setValue(LeverBlock.FACING, Direction.NORTH));
			levers[i] = new BlockPos(x + a, y + 2, z);
		}
		for (int a = -1; a <= 1; a++) {
			for (int h = 1; h <= 4; h++) {
				put(a, h, -6, SEAL);
				put(a, h, -20, SEAL);
			}
		}
		put(0, 5, -6, LostWorld.TIDE_LOCK.defaultBlockState());
		if (at(0, 5, -6) instanceof TideLockBlockEntity lock) {
			lock.set(code, levers);
		}
		// The hall of light: a lens, mirrors, and the eye in the middle of the last gate.
		put(-11, 2, -9, LostWorld.BEAM_LENS.defaultBlockState().setValue(BeamLensBlock.FACING, Direction.EAST));
		put(0, 2, -20, eye(false));
		int wrong = 1 | 1 + (int) (rand(5, 5, 5) * 30);
		for (int i = 0; i < MIRRORS.length; i++) {
			boolean turned = MIRRORS[i][2] == 1 ^ (wrong >> i & 1) == 1;
			put(MIRRORS[i][0], 1, MIRRORS[i][1], Blocks.CHISELED_TUFF_BRICKS.defaultBlockState());
			put(MIRRORS[i][0], 2, MIRRORS[i][1], LostWorld.BRONZE_MIRROR.defaultBlockState().setValue(MirrorBlock.TURNED, turned));
		}
		for (int s = -1; s <= 1; s += 2) {
			pot(s * 9, 1, 5, false);
			pot(s * 9, 1, -4, false);
			pot(s * 10, 1, -19, false);
			chest(s * 7, 1, -27, s < 0 ? Direction.EAST : Direction.WEST, "city_treasury", false);
			chest(s * 7, 1, -24, s < 0 ? Direction.EAST : Direction.WEST, "city_treasury", false);
			for (int c = -28; c <= -26; c++) {
				put(s * 4, 1, c, Blocks.GOLD_BLOCK.defaultBlockState());
			}
			put(s * 4, 2, -27, Blocks.GOLD_BLOCK.defaultBlockState());
			put(s * 3, 1, -28, Blocks.RAW_GOLD_BLOCK.defaultBlockState());
			put(s * 8, 1, -22, LAMP);
		}
		for (int a = -1; a <= 1; a++) {
			for (int c = -27; c <= -25; c++) {
				put(a, 1, c, a == 0 && c == -26 ? LAMP : COPPER);
			}
		}
		chest(0, 2, -26, Direction.SOUTH, "city_heart", false);
	}

	private static BlockState eye(boolean lit) {
		return LostWorld.STONE_EYE.defaultBlockState().setValue(StoneEyeBlock.LIT, lit);
	}
}
