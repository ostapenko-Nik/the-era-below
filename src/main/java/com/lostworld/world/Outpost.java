package com.lostworld.world;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.lostworld.LostWorld;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * The houses of the station, drawn in its own frame: a runs from the back wall to the street, c along the street, h up from the floor.
 * Local east is a, local south is c; everything turns with the hut that was there first.
 */
final class Outpost {
	/** Middles of the hut, the laboratory, the tower and the workshop. */
	static final int[][] SITES = {{0, 0}, {0, -19}, {-20, 0}, {0, 20}};
	/** Where each of the four sleeps (head of the bed) and works. */
	static final int[][] BEDS = {{3, 1, -3}, {-3, 1, -22}, {-22, 1, -2}, {-4, 1, 24}};
	static final int[][] POSTS = {{1, 1, 0}, {1, 1, -19}, {-19, 1, 1}, {1, 1, 20}};
	/** The board hangs here. */
	static final int[] BOARD = {1, 1, -3};
	/** A doorway through a wall that stands already. */
	private static final BlockState CUT = Blocks.CAVE_AIR.defaultBlockState();
	private static final BlockState AIR = Blocks.AIR.defaultBlockState();

	private final Map<BlockPos, BlockState> parts = new LinkedHashMap<>();

	private Outpost() {
	}

	private void put(int a, int h, int c, BlockState state) {
		parts.put(new BlockPos(a, h, c), state);
	}

	private void put(int a, int h, int c, Block block) {
		put(a, h, c, block.defaultBlockState());
	}

	private void face(int a, int h, int c, Block block, Direction to) {
		BlockState state = block.defaultBlockState();
		put(a, h, c, state.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? state.setValue(BlockStateProperties.HORIZONTAL_FACING, to) : state.setValue(BlockStateProperties.FACING, to));
	}

	private void bed(int[] head, Direction to, Block bed) {
		BlockState state = bed.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, to);
		put(head[0] - to.getStepX(), head[1], head[2] - to.getStepZ(), state.setValue(BlockStateProperties.BED_PART, BedPart.FOOT));
		put(head[0], head[1], head[2], state.setValue(BlockStateProperties.BED_PART, BedPart.HEAD));
	}

	private void lantern(int a, int h, int c) {
		put(a, h, c, Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true));
	}

	/** Air above a floor of the given size, and posts under it down to the ice. */
	private void clear(int a0, int a1, int c0, int c1, int up) {
		for (int a = a0; a <= a1; a++) {
			for (int c = c0; c <= c1; c++) {
				for (int h = 1; h <= up; h++) {
					put(a, h, c, AIR);
				}
			}
		}
	}

	private void street(int c0, int c1) {
		clear(7, 10, c0, c1, 4);
		for (int c = c0; c <= c1; c++) {
			for (int a = 7; a <= 9; a++) {
				put(a, 0, c, (a + c) % 5 == 0 ? Blocks.STRIPPED_SPRUCE_WOOD : Blocks.SPRUCE_PLANKS);
			}
			if (Math.floorMod(c, 8) == 4) {
				put(10, 0, c, Blocks.SPRUCE_PLANKS);
				put(10, 1, c, Blocks.SPRUCE_FENCE);
				put(10, 2, c, Blocks.SPRUCE_FENCE);
				put(10, 3, c, Blocks.LANTERN);
			}
		}
	}

	/** Blocks of one stage in local coordinates; air means: nothing wild may stay here. */
	private static Map<BlockPos, BlockState> plan(int stage, long seed, double turn) {
		Outpost o = new Outpost();
		switch (stage) {
			case 1 -> o.repair();
			case 2 -> o.laboratory();
			case 3 -> o.tower();
			default -> o.workshop();
		}
		return o.parts;
	}

	private void repair() {
		for (int a = -5; a <= 5; a++) {
			for (int c = -4; c <= 4; c++) {
				put(a, 0, c, Blocks.SPRUCE_PLANKS);
			}
		}
		street(-8, 8);
		for (int c = -1; c <= 1; c++) {
			put(6, 0, c, Blocks.SPRUCE_PLANKS);
		}
		bed(BEDS[0], Direction.EAST, Blocks.RED_BED);
		face(-4, 1, 1, Blocks.FURNACE, Direction.EAST);
		put(-4, 2, 1, Blocks.POTTED_FERN);
		put(-4, 1, 0, Blocks.SMOKER.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
		put(1, 1, 3, Blocks.FLETCHING_TABLE);
		face(0, 1, 3, Blocks.BARREL, Direction.UP);
		// The flag on the mast.
		put(-9, 9, 7, Blocks.ORANGE_WOOL);
		put(-9, 9, 8, Blocks.ORANGE_WOOL);
		put(-9, 9, 9, Blocks.ORANGE_WOOL);
		put(-9, 8, 7, Blocks.WHITE_WOOL);
		put(-9, 8, 8, Blocks.WHITE_WOOL);
		put(-9, 8, 9, Blocks.WHITE_WOOL);
	}

	private void laboratory() {
		int m = SITES[1][1];
		street(-24, -9);
		clear(-6, 6, m - 5, m + 5, 8);
		for (int a = -5; a <= 5; a++) {
			for (int c = -4; c <= 4; c++) {
				boolean edge = Math.abs(a) == 5 || Math.abs(c) == 4;
				boolean corner = Math.abs(a) == 5 && Math.abs(c) == 4;
				boolean rib = Math.abs(c) == 4 && Math.abs(a) % 5 == 0 || Math.abs(a) == 5 && c == 0;
				put(a, 0, m + c, edge ? Blocks.STONE_BRICKS : a < -1 ? Blocks.SPRUCE_PLANKS : (a + c & 1) == 0 ? Blocks.SMOOTH_STONE : Blocks.POLISHED_ANDESITE);
				if (edge) {
					boolean door = a == 5 && Math.abs(c) <= 1;
					put(a, 1, m + c, door ? AIR : Blocks.STONE_BRICKS.defaultBlockState());
					for (int h = 2; h <= 3; h++) {
						put(a, h, m + c, door && h == 2 ? AIR : (corner || rib ? Blocks.CUT_COPPER : Blocks.GLASS).defaultBlockState());
					}
				}
				// A roof of glass on copper ribs.
				int roof = 6 - (Math.abs(c) + 1) / 2;
				put(a, roof, m + c, corner || a % 5 == 0 || c == 0 ? Blocks.CUT_COPPER : Blocks.GLASS);
				if (Math.abs(a) == 5 && !corner) {
					for (int h = 4; h < roof; h++) {
						put(a, h, m + c, Blocks.GLASS);
					}
				}
			}
		}
		for (int c = -1; c <= 1; c++) {
			put(6, 0, m + c, Blocks.SPRUCE_PLANKS);
		}
		bed(BEDS[1], Direction.WEST, Blocks.GREEN_BED);
		// A bed of jungle under the glass.
		for (int a = -1; a <= 3; a++) {
			for (int c = 2; c <= 3; c++) {
				put(a, 1, m + c, a == 1 ? Blocks.MOSS_BLOCK : Blocks.MOSSY_COBBLESTONE);
			}
		}
		put(-1, 1, m + 2, Blocks.MOSS_BLOCK);
		put(3, 1, m + 3, Blocks.MOSS_BLOCK);
		put(2, 1, m + 2, Blocks.MOSS_BLOCK);
		put(0, 1, m + 3, Blocks.MOSS_BLOCK);
		put(-1, 2, m + 2, LostWorld.DAWN_BLOOM);
		put(3, 2, m + 3, LostWorld.HORSETAIL);
		put(2, 2, m + 2, Blocks.FERN);
		put(0, 2, m + 3, Blocks.AZALEA);
		put(1, 2, m + 2, Blocks.BLUE_ORCHID);
		put(-1, 1, m - 3, Blocks.BREWING_STAND);
		put(0, 1, m - 3, Blocks.WATER_CAULDRON.defaultBlockState().setValue(BlockStateProperties.LEVEL_CAULDRON, 3));
		put(1, 1, m - 3, Blocks.COMPOSTER);
		face(2, 1, m - 3, Blocks.LECTERN, Direction.SOUTH);
		put(3, 1, m - 3, Blocks.BOOKSHELF);
		put(3, 2, m - 3, Blocks.POTTED_FERN);
		put(-4, 1, m, Blocks.BOOKSHELF);
		put(-4, 2, m, Blocks.BOOKSHELF);
		put(-4, 1, m + 1, Blocks.CARTOGRAPHY_TABLE.defaultBlockState());
		put(-4, 1, m + 1, Blocks.CRAFTING_TABLE);
		put(-4, 1, m + 3, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
		lantern(-2, 5, m);
		lantern(2, 5, m);
	}

	private void tower() {
		int m = SITES[2][0];
		clear(m - 4, m + 4, -4, 4, 17);
		// A bridge from the hut to the foot of the tower.
		clear(-16, -6, 2, 3, 3);
		for (int a = -16; a <= -6; a++) {
			for (int c = 2; c <= 3; c++) {
				put(a, 0, c, Blocks.SPRUCE_PLANKS);
			}
		}
		put(-5, 1, 2, CUT);
		put(-5, 2, 2, CUT);
		for (int a = -3; a <= 3; a++) {
			for (int c = -3; c <= 3; c++) {
				boolean edge = Math.abs(a) == 3 || Math.abs(c) == 3;
				boolean corner = Math.abs(a) == 3 && Math.abs(c) == 3;
				put(m + a, 0, c, edge ? Blocks.STONE_BRICKS : Blocks.SPRUCE_PLANKS);
				for (int h = 1; h <= 9; h++) {
					boolean door = a == 3 && c == 2 && h <= 2;
					boolean slit = (a == 0 || c == 0) && (h == 3 || h == 6);
					if (edge) {
						put(m + a, h, c, door ? AIR : corner ? Blocks.SPRUCE_LOG.defaultBlockState() : slit ? Blocks.GLASS.defaultBlockState() : (h < 5 ? Blocks.STONE_BRICKS : Blocks.SPRUCE_PLANKS).defaultBlockState());
					}
				}
				put(m + a, 5, c, edge ? Blocks.STRIPPED_SPRUCE_WOOD : a == -2 && c == 2 ? Blocks.LADDER : Blocks.SPRUCE_PLANKS);
			}
		}
		// The room of maps, wider than its foot.
		for (int a = -4; a <= 4; a++) {
			for (int c = -4; c <= 4; c++) {
				boolean edge = Math.abs(a) == 4 || Math.abs(c) == 4;
				boolean corner = Math.abs(a) == 4 && Math.abs(c) == 4;
				put(m + a, 10, c, edge ? Blocks.STRIPPED_SPRUCE_WOOD : Blocks.SPRUCE_PLANKS);
				if (edge) {
					put(m + a, 11, c, corner ? Blocks.SPRUCE_LOG : Blocks.SPRUCE_PLANKS);
					put(m + a, 12, c, corner ? Blocks.SPRUCE_LOG : Blocks.GLASS);
					put(m + a, 13, c, corner ? Blocks.SPRUCE_LOG : Blocks.GLASS);
				}
				int roof = 14 + Math.max(0, 3 - Math.max(Math.abs(a), Math.abs(c)));
				put(m + a, 14, c, Blocks.CUT_COPPER);
				put(m + a, Math.min(roof, 16), c, Blocks.CUT_COPPER);
			}
		}
		put(m, 17, 0, Blocks.LIGHTNING_ROD);
		for (int h = 1; h <= 10; h++) {
			put(m - 2, h, 2, Blocks.LADDER.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
		}
		bed(BEDS[2], Direction.NORTH, Blocks.BLUE_BED);
		face(m + 1, 1, -2, Blocks.CHEST, Direction.SOUTH);
		put(m + 2, 1, -2, Blocks.BOOKSHELF);
		lantern(m, 4, 0);
		lantern(m, 9, 0);
		put(m + 2, 6, -2, Blocks.BOOKSHELF);
		put(m + 2, 7, -2, Blocks.BOOKSHELF);
		put(m + 1, 6, -2, Blocks.BOOKSHELF);
		put(m, 6, -2, Blocks.CHISELED_BOOKSHELF);
		put(m, 11, 0, Blocks.CARTOGRAPHY_TABLE);
		put(m + 1, 11, 0, Blocks.CARTOGRAPHY_TABLE);
		face(m + 3, 11, 0, Blocks.LECTERN, Direction.WEST);
		put(m + 3, 11, -3, Blocks.BOOKSHELF);
		put(m + 2, 11, -3, Blocks.BOOKSHELF);
		put(m - 3, 11, -3, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
		lantern(m, 13, 0);
	}

	private void workshop() {
		int m = SITES[3][1];
		street(9, 26);
		clear(-7, 7, m - 6, m + 6, 9);
		for (int a = -6; a <= 6; a++) {
			for (int c = -5; c <= 5; c++) {
				boolean edge = Math.abs(a) == 6 || Math.abs(c) == 5;
				boolean corner = Math.abs(a) == 6 && Math.abs(c) == 5;
				put(a, 0, m + c, edge ? Blocks.POLISHED_DEEPSLATE : Blocks.DEEPSLATE_TILES);
				int roof = 7 - (Math.abs(c) + 1) / 3;
				if (edge) {
					boolean gate = a == 6 && Math.abs(c) <= 2;
					boolean pillar = corner || Math.abs(c) == 5 && a % 3 == 0;
					for (int h = 1; h < roof; h++) {
						boolean window = h == 3 && !pillar && (Math.abs(c) == 5 || a == -6 && Math.abs(c) == 2);
						put(a, h, m + c, gate && h <= 4 ? AIR : (pillar ? Blocks.SPRUCE_LOG : window ? Blocks.GLASS : h == 1 ? Blocks.POLISHED_DEEPSLATE : Blocks.SPRUCE_PLANKS).defaultBlockState());
					}
				}
				put(a, roof, m + c, Math.abs(a) == 6 || a == 0 ? Blocks.WAXED_EXPOSED_CUT_COPPER : Blocks.WAXED_WEATHERED_CUT_COPPER);
			}
		}
		for (int c = -2; c <= 2; c++) {
			put(6, 5, m + c, Blocks.STRIPPED_SPRUCE_WOOD.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
		}
		bed(BEDS[3], Direction.WEST, Blocks.YELLOW_BED);
		face(-5, 1, m - 3, Blocks.BLAST_FURNACE, Direction.EAST);
		face(-5, 1, m - 2, Blocks.FURNACE, Direction.EAST);
		put(-5, 2, m - 3, Blocks.CAULDRON);
		put(-5, 1, m - 4, Blocks.COAL_BLOCK);
		face(-2, 1, m - 4, Blocks.ANVIL, Direction.EAST);
		put(0, 1, m - 4, Blocks.SMITHING_TABLE);
		put(1, 1, m - 4, Blocks.CRAFTING_TABLE);
		face(2, 1, m - 4, Blocks.STONECUTTER, Direction.SOUTH);
		face(4, 1, m - 4, Blocks.CHEST, Direction.SOUTH);
		put(4, 1, m + 4, Blocks.COPPER_BLOCK);
		put(3, 1, m + 4, Blocks.IRON_BLOCK);
		put(4, 2, m + 4, Blocks.CUT_COPPER);
		put(1, 1, m + 4, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
		// The hoist over the gate.
		for (int a = 1; a <= 5; a++) {
			put(a, 5, m, Blocks.STRIPPED_SPRUCE_WOOD.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
		}
		put(3, 4, m, Blocks.CHAIN);
		put(3, 3, m, Blocks.CHAIN);
		lantern(-2, 6, m);
		lantern(4, 4, m - 2);
		put(4, 5, m - 2, Blocks.CHAIN);
		put(4, 6, m - 2, Blocks.CHAIN);
		lantern(4, 4, m + 2);
		put(4, 5, m + 2, Blocks.CHAIN);
		put(4, 6, m + 2, Blocks.CHAIN);
	}

	// ---- in the world -------------------------------------------------------------------------------------------

	static BlockPos at(BlockPos base, int quarter, int a, int h, int c) {
		return switch (quarter & 3) {
			case 0 -> base.offset(a, h, c);
			case 1 -> base.offset(-c, h, a);
			case 2 -> base.offset(-a, h, -c);
			default -> base.offset(c, h, -a);
		};
	}

	private static Rotation rotation(int quarter) {
		return Rotation.values()[quarter & 3];
	}

	/** One block to be set. */
	record Part(BlockPos pos, BlockState state) {
	}

	/** What has to be done for a stage, from below upwards. Wild ice and rock give way, nothing else does. */
	static List<Part> work(ServerLevel level, BlockPos base, int quarter, int stage, long seed) {
		Map<BlockPos, BlockState> all = new LinkedHashMap<>();
		double turn = quarter * Math.PI / 2;
		if (stage == 1) {
			for (int a = -13; a <= 13; a++) {
				for (int c = -13; c <= 13; c++) {
					for (int h = 0; h <= 12; h++) {
						BlockPos pos = at(base, quarter, a, h, c);
						BlockState state = GlacierBuilder.hut(seed, turn, a, h, c, pos.getX(), pos.getZ());
						if (state != null && !state.is(Blocks.SNOW)) {
							all.put(pos, state);
						}
					}
				}
			}
		}
		plan(stage, seed, turn).forEach((at, state) -> all.put(at(base, quarter, at.getX(), at.getY(), at.getZ()), state.rotate(rotation(quarter))));
		List<Part> parts = new ArrayList<>();
		all.forEach((pos, state) -> {
			if (pos.getY() == base.getY() && !state.isAir()) {
				// Posts and packed snow under every floor.
				boolean post = Math.floorMod(pos.getX(), 4) == 0 && Math.floorMod(pos.getZ(), 4) == 0;
				for (int k = 1; k <= (post ? 14 : 2); k++) {
					BlockPos under = pos.below(k);
					BlockState there = level.getBlockState(under);
					if (!there.isAir() && !there.canBeReplaced()) {
						break;
					}
					parts.add(new Part(under, (post ? Blocks.SPRUCE_LOG : Blocks.PACKED_ICE).defaultBlockState()));
				}
			}
			parts.add(new Part(pos, state));
		});
		parts.removeIf(part -> !fits(level, part));
		// First make room, from above; then build, from below.
		parts.sort(Comparator.comparing((Part part) -> !part.state.isAir()).thenComparingInt(part -> part.state.isAir() ? -part.pos.getY() : part.pos.getY()).thenComparingDouble(part -> part.pos.distSqr(base)));
		return parts;
	}

	static boolean fits(ServerLevel level, Part part) {
		BlockState there = level.getBlockState(part.pos);
		if (there == part.state || there.hasBlockEntity()) {
			return false;
		}
		if (part.state == CUT) {
			return there.is(net.minecraft.tags.BlockTags.PLANKS);
		}
		return there.isAir() ? !part.state.isAir() : there.canBeReplaced() || Thaw.frozen(there) || Season.natural(there);
	}
}
