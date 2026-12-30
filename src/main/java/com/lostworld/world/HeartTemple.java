package com.lostworld.world;

import com.lostworld.Glacier;
import com.lostworld.LostWorld;
import com.lostworld.block.GlacierBrazierBlock;
import com.lostworld.block.RimeSealBlock;
import com.lostworld.block.SignReliefBlock;
import com.lostworld.block.SignTileBlock;
import com.lostworld.block.TabletBlock;
import com.lostworld.entity.Rimecrest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.ChunkAccess;

/**
 * The temple of those who built the drowned city. One goes north through it: a hall where winter breathes, a floor of signs, four fires
 * that want to be lit in the right order, and the round hall of its keeper with the Heart behind it.
 * Places are written as (a, h, c): a to the east, h above the pavement, c to the south.
 */
public final class HeartTemple {
	public static final int PAVEMENT = 64;
	/** Middle of the keeper's hall. */
	public static final int ARENA = -105;
	public static final int ARENA_RADIUS = 22;
	/** Where the Heart stands. */
	public static final int HEART = -132;
	private static final int ROWS = 9;
	private static final int FIRST_ROW = -42;
	private static final BlockState AIR = Blocks.AIR.defaultBlockState();
	private static final BlockState BRICK = Glacier.BRICKS.defaultBlockState();
	private static final BlockState TILE = Glacier.TILES.defaultBlockState();
	private static final BlockState LAMP = Glacier.LAMP.defaultBlockState();
	private static final BlockState SEAL = Glacier.SEAL.defaultBlockState();
	private static final BlockState GLASS = LostWorld.CLEAR_ICE.defaultBlockState();
	private static final BlockState COPPER = Blocks.WAXED_OXIDIZED_CUT_COPPER.defaultBlockState();
	private static final BlockState DEEP = Blocks.BLUE_ICE.defaultBlockState();

	private final WorldGenLevel level;
	private final ChunkAccess chunk;
	private final long seed;
	private final int x;
	private final int z;
	/** The order of the signs on the floor, and that of the fires. */
	private final int[] steps;
	private final int[] fires;

	HeartTemple(WorldGenLevel level, ChunkAccess chunk, long seed, int x, int z) {
		this.level = level;
		this.chunk = chunk;
		this.seed = Noise.hash(seed, x, 900, z);
		this.x = x;
		this.z = z;
		steps = shuffled(1);
		fires = shuffled(2);
	}

	/** The keeper has fallen: the way behind its hall is free. */
	public static void openHeart(ServerLevel level, net.minecraft.world.phys.Vec3 spot) {
		RimeSealBlock.open(level, HeartGenerator.middle(spot.x, spot.z).offset(0, 2, -128), 4);
	}

	private double rand(int a, int b, int c) {
		return Noise.rand(seed, a, b, c);
	}

	private int[] shuffled(int salt) {
		int[] out = {0, 1, 2, 3};
		for (int i = 3; i > 0; i--) {
			int k = (int) (rand(salt, i, 77) * (i + 1));
			int t = out[i];
			out[i] = out[k];
			out[k] = t;
		}
		return out;
	}

	private boolean mine(int a, int c) {
		return x + a >> 4 == chunk.getPos().x && z + c >> 4 == chunk.getPos().z;
	}

	private void put(int a, int h, int c, BlockState state) {
		if (!mine(a, c)) {
			return;
		}
		BlockPos pos = new BlockPos(x + a, PAVEMENT + h, z + c);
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

	private void chest(int a, int h, int c, Direction facing, String table) {
		put(a, h, c, Blocks.CHEST.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing));
		if (mine(a, c) && chunk.getBlockEntity(new BlockPos(x + a, PAVEMENT + h, z + c)) instanceof RandomizableContainerBlockEntity box) {
			box.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, LostWorld.id("chests/" + table)), Noise.hash(seed, a, h, c));
		}
	}

	private static BlockState relief(int sign) {
		return Glacier.RELIEF.defaultBlockState().setValue(SignReliefBlock.SIGN, sign);
	}

	private static BlockState brazier(int sign, int turn, boolean lit) {
		return Glacier.BRAZIER.defaultBlockState().setValue(SignReliefBlock.SIGN, sign).setValue(GlacierBrazierBlock.TURN, turn).setValue(GlacierBrazierBlock.LIT, lit);
	}

	private static BlockState tablet(int text) {
		return Glacier.TABLET.defaultBlockState().setValue(TabletBlock.TEXT, text);
	}

	private boolean touches(int a0, int a1, int c0, int c1) {
		int minX = chunk.getPos().getMinBlockX() - x;
		int minZ = chunk.getPos().getMinBlockZ() - z;
		return minX <= a1 && minX + 15 >= a0 && minZ <= c1 && minZ + 15 >= c0;
	}

	/** A hall with its floor, two courses of wall and a ceiling. */
	private void room(int a0, int a1, int tall, int c0, int c1) {
		if (!touches(a0 - 2, a1 + 2, c0 - 2, c1 + 2)) {
			return;
		}
		for (int a = a0 - 2; a <= a1 + 2; a++) {
			for (int c = c0 - 2; c <= c1 + 2; c++) {
				if (!mine(a, c)) {
					continue;
				}
				boolean in = a >= a0 && a <= a1 && c >= c0 && c <= c1;
				boolean face = !in && a >= a0 - 1 && a <= a1 + 1 && c >= c0 - 1 && c <= c1 + 1;
				int run = a < a0 || a > a1 ? c : a;
				for (int h = -2; h <= tall + 2; h++) {
					BlockState state;
					if (h == 0) {
						state = in ? Math.abs(a) == 2 || Math.floorMod(c, 7) == 0 ? COPPER : TILE : BRICK;
					} else if (h > 0 && h <= tall) {
						state = in ? AIR : face && h == 1 ? TILE : face && h == tall ? COPPER : face && Math.floorMod(run, 6) == 3 ? h == 4 ? LAMP : TILE : face && h > 2 && h < tall - 1 && Math.floorMod(run, 6) == 0 ? GLASS : BRICK;
					} else {
						state = h == tall + 1 && in && Math.floorMod(a, 4) == 0 && Math.floorMod(c, 6) == 0 ? LAMP : BRICK;
					}
					// Light behind the windows.
					if (!in && !face && h > 2 && h < tall - 1 && Math.floorMod(run, 6) == 0) {
						state = LostWorld.SUNLIT_ICE.defaultBlockState();
					}
					put(a, h, c, state);
				}
			}
		}
	}

	private void door(int c0, int c1, BlockState with) {
		for (int c = c0; c <= c1; c++) {
			for (int a = -2; a <= 2; a++) {
				for (int h = 1; h <= 5; h++) {
					put(a, h, c, Math.abs(a) == 2 || h == 5 ? COPPER : with);
				}
				put(a, 0, c, TILE);
			}
		}
	}

	void build() {
		if (!touches(-30, 30, -142, 12)) {
			return;
		}
		room(-6, 6, 8, -6, 6);
		room(-5, 5, 8, -36, -9);
		room(-4, 3, 8, -61, -39);
		room(-7, 7, 8, -79, -64);
		arena();
		door(-8, -7, AIR);
		door(-38, -37, AIR);
		door(-63, -62, AIR);
		door(-83, -80, AIR);
		door(-81, -81, SEAL);
		vestibule();
		breath();
		signs();
		fires();
	}

	private void vestibule() {
		for (int a = -2; a <= 2; a++) {
			for (int h = 0; h <= 5; h++) {
				put(a, h, 7, Math.abs(a) == 2 || h == 0 || h == 5 ? COPPER : Glacier.GATE.defaultBlockState());
			}
		}
		put(-4, 1, -4, tablet(0));
		put(4, 1, -4, tablet(1));
		for (int s = -1; s <= 1; s += 2) {
			put(s * 5, 1, 5, brazier(s < 0 ? 0 : 1, 4, true));
			put(s * 5, 1, -5, brazier(s < 0 ? 2 : 3, 4, true));
		}
	}

	private void breath() {
		put(0, 7, -36, Glacier.MAW.defaultBlockState());
		for (int a = -1; a <= 1; a++) {
			for (int h = 6; h <= 8; h++) {
				if (a != 0 || h != 7) {
					put(a, h, -36, TILE);
				}
			}
		}
		// Pillars to hide behind, now on this side, now on that.
		int[][] pillars = {{-3, -13}, {2, -14}, {4, -21}, {-1, -22}, {-4, -24}, {1, -31}, {-3, -32}, {4, -33}};
		for (int[] p : pillars) {
			for (int a = p[0]; a <= p[0] + 1; a++) {
				for (int h = 1; h <= 4; h++) {
					put(a, h, p[1], h == 1 || h == 4 ? COPPER : h == 3 ? relief(Math.floorMod(p[1], 4)) : TILE);
				}
			}
		}
		// Two trenches with drifted snow, a ladder at the near side of each.
		for (int c : new int[] {-18, -28}) {
			for (int a = -5; a <= 5; a++) {
				for (int i = 0; i < 3; i++) {
					for (int h = -6; h <= 0; h++) {
						put(a, h, c - i, h == -6 ? BRICK : h == -5 ? Blocks.POWDER_SNOW.defaultBlockState() : AIR);
					}
				}
				for (int h = -6; h < 0; h++) {
					put(a, h, c + 1, BRICK);
					put(a, h, c - 3, BRICK);
				}
			}
			for (int s = -1; s <= 1; s += 2) {
				for (int h = -5; h <= 0; h++) {
					put(s * 5, h, c, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH));
				}
				for (int h = -6; h <= -1; h++) {
					put(s * 6, h, c, BRICK);
					put(s * 6, h, c - 1, BRICK);
					put(s * 6, h, c - 2, BRICK);
				}
			}
		}
	}

	private void signs() {
		int last = FIRST_ROW - ROWS * 2 + 1;
		for (int a = -5; a <= 4; a++) {
			for (int c = last - 1; c <= FIRST_ROW + 2; c++) {
				boolean in = a >= -4 && a <= 3 && c >= last && c <= FIRST_ROW;
				for (int h = -7; h < 0; h++) {
					put(a, h, c, in && h > -7 ? h == -6 ? Blocks.POWDER_SNOW.defaultBlockState() : AIR : BRICK);
				}
			}
		}
		for (int row = 0; row < ROWS; row++) {
			int[] signs = {0, 1, 2, 3};
			for (int i = 3; i > 0; i--) {
				int k = (int) (rand(row, i, 78) * (i + 1));
				int t = signs[i];
				signs[i] = signs[k];
				signs[k] = t;
			}
			for (int side = 0; side < 4; side++) {
				BlockState tile = Glacier.SIGN_TILE.defaultBlockState().setValue(SignReliefBlock.SIGN, signs[side]).setValue(SignTileBlock.SAFE, signs[side] == steps[row % 4]);
				for (int i = 0; i < 4; i++) {
					put(-4 + side * 2 + (i & 1), 0, FIRST_ROW - row * 2 - (i >> 1), tile);
				}
			}
		}
		// Out of the pit again, at the near end.
		for (int s = -4; s <= 3; s += 7) {
			for (int h = -6; h <= 0; h++) {
				put(s, h, FIRST_ROW + 1, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH));
				put(s, h, FIRST_ROW + 2, h == 0 ? TILE : BRICK);
			}
		}
		// The order, over the far door and once more beside the near one.
		for (int i = 0; i < 4; i++) {
			put(-2 + i, 6, -62, relief(steps[i]));
			put(-5, 3, -39 - 2 - i * 2, relief(steps[i]));
			put(4, 3, -39 - 2 - i * 2, relief(steps[i]));
		}
		put(-4, 1, -39, tablet(2));
	}

	private void fires() {
		int[][] places = {{-4, -68}, {4, -68}, {4, -75}, {-4, -75}};
		int[] at = shuffled(3);
		for (int i = 0; i < 4; i++) {
			// at[i] is the place of the i-th fire to be lit.
			int[] p = places[at[i]];
			put(p[0], 1, p[1], TILE);
			put(p[0], 2, p[1], brazier(fires[i], i, false));
			for (int s = -1; s <= 1; s++) {
				for (int t = -1; t <= 1; t++) {
					put(p[0] + s, 0, p[1] + t, relief(fires[i]));
				}
			}
		}
		put(0, 1, -71, tablet(TabletBlock.FIRES));
		chest(-6, 1, -65, Direction.EAST, "glacier_temple");
		chest(6, 1, -65, Direction.WEST, "glacier_temple");
	}

	private void arena() {
		int wide = ARENA_RADIUS + 3;
		if (touches(-wide, wide, ARENA - wide, ARENA + wide)) {
			for (int a = -wide; a <= wide; a++) {
				for (int k = -wide; k <= wide; k++) {
					int c = ARENA + k;
					double r = Noise.hypot(a, k);
					if (!mine(a, c) || r > wide) {
						continue;
					}
					double angle = Math.floorMod((int) Math.floor(Math.toDegrees(Math.atan2(k, a))), 30);
					double dome = 9 + 11 * Math.sqrt(Math.max(0, 1 - Math.pow(r / (ARENA_RADIUS + 0.6), 2)));
					for (int h = -2; h <= 23; h++) {
						BlockState state;
						if (h == 0) {
							state = r > ARENA_RADIUS + 0.5 ? BRICK : Math.abs(r - 13) < 0.7 || Math.abs(r - 5) < 0.6 ? COPPER : r < 4.4 ? DEEP : rand(a, 5, k) < 0.12 ? DEEP : TILE;
						} else if (h < 0) {
							state = BRICK;
						} else if (r <= ARENA_RADIUS + 0.5 && h < dome) {
							state = AIR;
						} else if (r > ARENA_RADIUS + 0.5 && h <= 9) {
							state = r < ARENA_RADIUS + 1.6 ? h == 1 || h == 9 ? COPPER : angle < 5 ? h == 5 ? LAMP : TILE : angle > 12 && angle < 23 && h > 2 && h < 8 ? GLASS : BRICK
								: angle > 12 && angle < 23 && h > 2 && h < 8 ? LostWorld.SUNLIT_ICE.defaultBlockState() : BRICK;
						} else {
							// The dome is ice, and light comes through it.
							state = h < dome + 1 ? rand(a, h, k) < 0.13 ? LostWorld.SUNLIT_ICE.defaultBlockState() : GLASS : LostWorld.ANCIENT_ICE.defaultBlockState();
						}
						put(a, h, c, state);
					}
				}
			}
		}
		for (int i = 0; i < 4; i++) {
			int a = i % 2 == 0 ? -10 : 10;
			int c = ARENA + (i < 2 ? -10 : 10);
			put(a, 1, c, brazier(i, 4, false));
			for (int s = -1; s <= 1; s++) {
				for (int t = -1; t <= 1; t++) {
					put(a + s, 0, c + t, relief(i));
				}
			}
		}
		alcove();
		if (mine(0, ARENA)) {
			Rimecrest keeper = LostWorld.RIMECREST.create(level.getLevel());
			if (keeper != null) {
				keeper.moveTo(x + 0.5, PAVEMENT + 1, z + ARENA + 0.5, 0, 0);
				keeper.setYBodyRot(0);
				keeper.setYHeadRot(0);
				keeper.setFrozen(true);
				keeper.setPersistenceRequired();
				chunk.addEntity(keeper);
			}
		}
		for (int a = -6; a <= 6; a++) {
			for (int k = -17; k <= 9; k++) {
				for (int h = 1; h <= 13; h++) {
					double r = Math.pow(Math.pow(Math.abs(a) / 5.6, 3) + Math.pow(Math.abs(k + 4) / 12.8, 3), 1 / 3.0) + 0.12 * Noise.at(seed + 4, a * 0.4, h * 0.4, k * 0.4);
					if (r < 1 - 0.25 * Math.pow(h / 13.0, 4) - Math.max(0, h - 7) * Math.max(0, -k - 2) * 0.012) {
						put(a, h, ARENA + k, GLASS);
					}
				}
			}
		}
	}

	/** Behind the keeper: the Heart and what was laid down beside it. */
	private void alcove() {
		if (!touches(-9, 9, -142, -124)) {
			return;
		}
		for (int a = -8; a <= 8; a++) {
			for (int c = -139; c <= -126; c++) {
				double r = Noise.hypot(a, c - HEART);
				boolean way = Math.abs(a) <= 2 && c > HEART;
				boolean in = r < 5.6 || way;
				if (r > 7.6 && Math.abs(a) > 4) {
					continue;
				}
				for (int h = -2; h <= 9; h++) {
					boolean open = in && h > 0 && h < (way && r > 5.6 ? 5 : 8 - r * 0.35);
					if (c > -129 && !way && h > 0 && Noise.hypot(a, c - ARENA) < ARENA_RADIUS + 1.6) {
						continue;
					}
					put(a, h, c, open ? AIR : h == 0 ? r < 2.5 ? DEEP : COPPER : r > 5.6 && r < 6.6 && Math.floorMod(a, 3) == 0 && h == 3 ? LAMP : BRICK);
				}
			}
		}
		for (int a = -2; a <= 2; a++) {
			for (int h = 1; h <= 4; h++) {
				put(a, h, -128, SEAL);
			}
		}
		put(0, 1, HEART, COPPER);
		put(0, 2, HEART, Glacier.HEART_BLOCK.defaultBlockState());
		put(3, 1, HEART + 2, tablet(4));
		chest(-4, 1, HEART, Direction.EAST, "glacier_heart");
		chest(4, 1, HEART, Direction.WEST, "glacier_heart");
	}
}
