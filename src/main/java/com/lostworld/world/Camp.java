package com.lostworld.world;

import com.lostworld.LostWorld;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.chunk.ChunkAccess;

/**
 * Somebody lived here: shelter with beds and a chest, a fire with seats and a pot, crates, a work place and a flag. No two are quite
 * alike: every place has its own kind of shelter, its own colours and its own odds and ends. Drawn piece by piece by every chunk it touches. Its own directions: a runs from the back of the tent to the fire, c across.
 */
final class Camp {
	/** Nothing of a full camp lies farther out than this. */
	static final int REACH = 9;

	/** What it is made of. */
	enum Style {
		JUNGLE(Blocks.GREEN_WOOL, Blocks.LIME_WOOL, Blocks.GREEN_BED, Blocks.GREEN_BANNER, Blocks.STRIPPED_JUNGLE_LOG, Blocks.JUNGLE_FENCE, Blocks.CAMPFIRE, Blocks.LANTERN, Blocks.COARSE_DIRT, Blocks.PODZOL, Blocks.DIRT),
		HUNTER(Blocks.BROWN_WOOL, Blocks.YELLOW_WOOL, Blocks.BROWN_BED, Blocks.YELLOW_BANNER, Blocks.STRIPPED_OAK_LOG, Blocks.OAK_FENCE, Blocks.CAMPFIRE, Blocks.LANTERN, Blocks.COARSE_DIRT, Blocks.DIRT_PATH, Blocks.DIRT),
		CASTAWAY(Blocks.LIGHT_GRAY_WOOL, Blocks.CYAN_WOOL, Blocks.CYAN_BED, Blocks.CYAN_BANNER, Blocks.STRIPPED_SPRUCE_LOG, Blocks.SPRUCE_FENCE, Blocks.SOUL_CAMPFIRE, Blocks.SOUL_LANTERN, Blocks.GRAVEL, Blocks.PACKED_MUD, Blocks.TUFF),
		ICE(Blocks.WHITE_WOOL, Blocks.ORANGE_WOOL, Blocks.ORANGE_BED, Blocks.ORANGE_BANNER, Blocks.STRIPPED_SPRUCE_LOG, Blocks.SPRUCE_FENCE, Blocks.CAMPFIRE, Blocks.LANTERN, Blocks.SNOW_BLOCK, Blocks.PACKED_ICE, Blocks.PACKED_ICE),
		/** Nothing in it burns. */
		ASH(Blocks.RED_TERRACOTTA, Blocks.BLACK_TERRACOTTA, null, null, Blocks.STRIPPED_CRIMSON_STEM, Blocks.CRIMSON_FENCE, Blocks.CAMPFIRE, Blocks.LANTERN, Blocks.BLACKSTONE, Blocks.SMOOTH_BASALT, Blocks.BASALT);

		final Block cloth;
		final Block stripe;
		final Block bed;
		final Block banner;
		final Block log;
		final Block fence;
		final Block fire;
		final Block lamp;
		final Block ground;
		final Block path;
		final Block under;

		Style(Block cloth, Block stripe, Block bed, Block banner, Block log, Block fence, Block fire, Block lamp, Block ground, Block path, Block under) {
			this.cloth = cloth;
			this.stripe = stripe;
			this.bed = bed;
			this.banner = banner;
			this.log = log;
			this.fence = fence;
			this.fire = fire;
			this.lamp = lamp;
			this.ground = ground;
			this.path = path;
			this.under = under;
		}
	}

	private static final Block[][] DYES = {
		{Blocks.WHITE_WOOL, Blocks.RED_WOOL, Blocks.RED_BED, Blocks.RED_BANNER},
		{Blocks.BLUE_WOOL, Blocks.LIGHT_BLUE_WOOL, Blocks.BLUE_BED, Blocks.LIGHT_BLUE_BANNER},
		{Blocks.WHITE_WOOL, Blocks.LIGHT_GRAY_WOOL, Blocks.WHITE_BED, Blocks.WHITE_BANNER},
		{Blocks.ORANGE_WOOL, Blocks.BROWN_WOOL, Blocks.ORANGE_BED, Blocks.ORANGE_BANNER},
		{Blocks.PURPLE_WOOL, Blocks.GRAY_WOOL, Blocks.PURPLE_BED, Blocks.PURPLE_BANNER},
		{Blocks.YELLOW_WOOL, Blocks.WHITE_WOOL, Blocks.YELLOW_BED, Blocks.YELLOW_BANNER},
	};
	private static final Block[][] BURNT = {{Blocks.BROWN_TERRACOTTA, Blocks.ORANGE_TERRACOTTA}, {Blocks.GRAY_TERRACOTTA, Blocks.RED_TERRACOTTA}};

	private final ChunkAccess chunk;
	private final long seed;
	private final int x;
	/** The layer people walk in. */
	private final int y;
	private final int z;
	private final Style style;
	private final Direction ahead;
	private final Direction side;
	private final Block cloth;
	private final Block stripe;
	private final Block bed;
	private final Block banner;
	private final Block planks;

	/** @param y the layer above the ground, where the chest stands */
	Camp(ChunkAccess chunk, long seed, int x, int y, int z, Direction ahead, Style style) {
		this.chunk = chunk;
		this.seed = Noise.hash(seed, x, y, z);
		this.x = x;
		this.y = y;
		this.z = z;
		this.ahead = ahead;
		this.side = ahead.getClockWise();
		this.style = style;
		Block[][] dyes = style == Style.ASH ? BURNT : DYES;
		int dye = (int) (rand(0, 11, 0) * (dyes.length + 2));
		boolean own = dye >= dyes.length;
		cloth = own ? style.cloth : dyes[dye][0];
		stripe = own ? style.stripe : dyes[dye][1];
		bed = own || style.bed == null ? style.bed : dyes[dye][2];
		banner = own || style.banner == null ? style.banner : dyes[dye][3];
		planks = switch (style) {
			case JUNGLE -> Blocks.JUNGLE_PLANKS;
			case HUNTER -> Blocks.OAK_PLANKS;
			case ASH -> Blocks.CRIMSON_PLANKS;
			default -> Blocks.SPRUCE_PLANKS;
		};
	}

	/** The horizontal direction that comes closest to this way. */
	static Direction toward(double dx, double dz) {
		return Direction.getNearest(dx, 0, dz);
	}

	private double rand(int a, int b, int c) {
		return Noise.rand(seed, a, b, c);
	}

	private BlockPos at(int a, int h, int c) {
		return new BlockPos(x + ahead.getStepX() * a + side.getStepX() * c, y + h, z + ahead.getStepZ() * a + side.getStepZ() * c);
	}

	private void put(int a, int h, int c, BlockState state) {
		BlockPos pos = at(a, h, c);
		if (pos.getX() >> 4 != chunk.getPos().x || pos.getZ() >> 4 != chunk.getPos().z) {
			return;
		}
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

	private void put(int a, int h, int c, Block block) {
		put(a, h, c, block.defaultBlockState());
	}

	private void container(int a, int h, int c, BlockState state, String table) {
		put(a, h, c, state);
		BlockPos pos = at(a, h, c);
		if (chunk.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity box && pos.getX() >> 4 == chunk.getPos().x && pos.getZ() >> 4 == chunk.getPos().z) {
			box.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, LostWorld.id("chests/" + table)), Noise.hash(seed, a, h, c));
		}
	}

	private void barrel(int a, int h, int c, Direction facing) {
		container(a, h, c, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, facing), "camp_supplies");
	}

	private void chest(int a, int c, String table) {
		chest(a, 0, c, table);
	}

	private void chest(int a, int h, int c, String table) {
		container(a, h, c, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, ahead), table);
		put(a, h + 1, c, Blocks.CAVE_AIR);
	}

	private BlockState log(Direction along) {
		return style.log.defaultBlockState().setValue(RotatedPillarBlock.AXIS, along.getAxis());
	}

	private BlockState rail(Direction... ways) {
		BlockState state = style.fence.defaultBlockState();
		for (Direction way : ways) {
			state = state.setValue(way == Direction.NORTH ? CrossCollisionBlock.NORTH : way == Direction.EAST ? CrossCollisionBlock.EAST : way == Direction.SOUTH ? CrossCollisionBlock.SOUTH : CrossCollisionBlock.WEST, true);
		}
		return state;
	}

	private void bed(int a, int c) {
		if (bed == null) {
			put(a, 0, c, Blocks.GRAY_CARPET);
			put(a + 1, 0, c, Blocks.RED_CARPET);
			return;
		}
		BlockState state = bed.defaultBlockState().setValue(BedBlock.FACING, ahead.getOpposite());
		put(a, 0, c, state.setValue(BedBlock.PART, BedPart.HEAD));
		put(a + 1, 0, c, state);
	}

	private void cloth(int a, int h, int c) {
		// Moths, claws and years.
		if (rand(a, 5 + h, c) > 0.045) {
			put(a, h, c, Math.floorMod(a, 3) == 0 ? stripe : cloth);
		}
	}

	/** Trodden ground with an uneven edge, and room above it. */
	private void ground(double radius, int deep) {
		int r = (int) Math.ceil(radius + 1);
		for (int a = -r; a <= r; a++) {
			for (int c = -r; c <= r; c++) {
				double d = Noise.hypot(a, c) + 1.3 * (rand(a, 1, c) - 0.5);
				if (d > radius) {
					continue;
				}
				for (int h = -deep; h < -1; h++) {
					put(a, h, c, style.under);
				}
				put(a, -1, c, Math.abs(c) < 2 && a > -1 || rand(a, 2, c) < 0.25 ? style.path : style.ground);
				for (int h = 0; h < (d > radius - 1.5 ? 4 : 6); h++) {
					put(a, h, c, Blocks.CAVE_AIR);
				}
			}
		}
	}

	private void fire(int a, int c) {
		put(a, 0, c, style.fire.defaultBlockState().setValue(CampfireBlock.LIT, style != Style.JUNGLE && style != Style.ASH || rand(a, 3, c) < 0.6));
		for (int k = -1; k <= 1; k += 2) {
			put(a, 0, c + k, rail());
			put(a, 1, c + k, rail());
			put(a, 2, c + k, rail(k < 0 ? side : side.getOpposite()));
		}
		put(a, 2, c, rail(side, side.getOpposite()));
		put(a, 1, c, Blocks.CAULDRON);
	}

	private void lamp(int a, int c) {
		put(a, 0, c, rail());
		put(a, 1, c, rail());
		put(a, 2, c, style.lamp);
	}

	private void hang(int a, int h, int c) {
		put(a, h, c, style.lamp.defaultBlockState().setValue(LanternBlock.HANGING, true));
	}

	/** The flag, or a lamp where cloth would burn. */
	private void flag(int a, int c) {
		if (banner == null) {
			lamp(a, c);
			return;
		}
		put(a, 0, c, rail());
		put(a, 1, c, rail());
		put(a, 2, c, banner.defaultBlockState().setValue(BannerBlock.ROTATION, net.minecraft.world.level.block.state.properties.RotationSegment.convertToSegment(ahead)));
	}

	/** Somewhere to sit around a fire at a, 0. */
	private void seats(int a) {
		if (rand(1, 12, 0) < 0.5) {
			for (int k = -1; k <= 1; k += 2) {
				put(a - 1, 0, 3 * k, log(ahead));
				put(a, 0, 3 * k, log(ahead));
			}
			put(a + 2, 0, 0, log(side));
			put(a + 2, 0, 1, log(side));
			return;
		}
		// Rough chairs of planks, one of them left empty for good.
		for (int i = 0; i < 4; i++) {
			if (rand(i, 13, 0) < 0.8) {
				int c = i < 2 ? i * 6 - 3 : (i - 2) * 2 - 1;
				Direction back = i == 0 ? side.getOpposite() : i == 1 ? side : ahead;
				put(i < 2 ? a : a + 2, 0, c, stairs(back));
			}
		}
	}

	private BlockState stairs(Direction back) {
		Block block = switch (style) {
			case JUNGLE -> Blocks.JUNGLE_STAIRS;
			case HUNTER -> Blocks.OAK_STAIRS;
			case ASH -> Blocks.CRIMSON_STAIRS;
			default -> Blocks.SPRUCE_STAIRS;
		};
		return block.defaultBlockState().setValue(net.minecraft.world.level.block.StairBlock.FACING, back);
	}

	/** What people leave standing about: something different at each camp. Takes this cell and the one ahead of it. */
	private void clutter(int a, int c) {
		Direction in = c > 0 ? side.getOpposite() : side;
		switch ((int) (rand(a, 14, c) * 11)) {
			case 0 -> {
				put(a, 0, c, Blocks.CRAFTING_TABLE);
				put(a + 1, 0, c, Blocks.SMOKER.defaultBlockState().setValue(net.minecraft.world.level.block.AbstractFurnaceBlock.FACING, in));
			}
			case 1 -> {
				barrel(a, 0, c, in);
				barrel(a + 1, 0, c, Direction.UP);
				barrel(a, 1, c, in);
			}
			case 2 -> {
				// Firewood.
				put(a, 0, c, log(ahead));
				put(a + 1, 0, c, log(ahead));
				put(a, 1, c, log(ahead));
			}
			case 3 -> {
				put(a, 0, c, rail());
				put(a, 1, c, Blocks.TARGET);
			}
			case 4 -> {
				// A hide stretched to dry.
				put(a, 0, c, rail());
				put(a + 1, 0, c, rail());
				put(a, 1, c, style == Style.ASH ? cloth : Blocks.BROWN_WOOL);
				put(a + 1, 1, c, style == Style.ASH ? cloth : Blocks.BROWN_WOOL);
			}
			case 5 -> {
				put(a, 0, c, Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, ahead.getAxis()));
				put(a + 1, 0, c, Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, side.getAxis()));
				put(a, 1, c, Blocks.SKELETON_SKULL);
			}
			case 6 -> {
				put(a, 0, c, Blocks.LECTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LecternBlock.FACING, in));
				put(a + 1, 0, c, Blocks.CHISELED_BOOKSHELF.defaultBlockState().setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, in));
			}
			case 7 -> {
				put(a, 0, c, Blocks.CARTOGRAPHY_TABLE);
				put(a + 1, 0, c, planks);
				put(a + 1, 1, c, Blocks.CANDLE.defaultBlockState().setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 2).setValue(net.minecraft.world.level.block.CandleBlock.LIT, true));
			}
			case 8 -> {
				put(a, 0, c, Blocks.GRINDSTONE.defaultBlockState().setValue(net.minecraft.world.level.block.GrindstoneBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR).setValue(net.minecraft.world.level.block.GrindstoneBlock.FACING, in));
				put(a + 1, 0, c, Blocks.SMITHING_TABLE);
			}
			case 9 -> {
				put(a, 0, c, Blocks.COMPOSTER);
				put(a + 1, 0, c, style == Style.ASH ? Blocks.POTTED_CRIMSON_FUNGUS : Blocks.POTTED_FERN);
			}
			default -> {
				put(a, 0, c, Blocks.LOOM.defaultBlockState().setValue(net.minecraft.world.level.block.LoomBlock.FACING, in));
				put(a + 1, 0, c, cloth);
			}
		}
	}

	/** A whole camp of about fifteen by fifteen blocks, with the kind of shelter that belongs to this place. */
	void pitch(String table) {
		ground(7.2, 4);
		int kind = (int) (rand(0, 10, 0) * (style == Style.CASTAWAY ? 7 : 5));
		switch (kind) {
			case 0 -> tent(table);
			case 1 -> tents(table);
			case 2 -> awning(table);
			case 3 -> cabin(table);
			case 4 -> lookout(table);
			default -> wreck(table);
		}
		int a = 3 + (int) (rand(2, 15, 0) * 2);
		fire(a, 0);
		seats(a);
		// The sides of the yard; the shelter keeps clear of them.
		clutter(0, -5);
		clutter(0, 5);
		if (rand(3, 16, 0) < 0.6) {
			clutter(3, rand(4, 16, 0) < 0.5 ? -5 : 5);
		}
		boolean left = rand(5, 16, 0) < 0.5;
		lamp(5, left ? -3 : 3);
		flag(5, left ? 3 : -3);
	}

	/** One large tent, open towards the fire. */
	private void tent(String table) {
		for (int a = -6; a <= 0; a++) {
			for (int k = -1; k <= 1; k += 2) {
				cloth(a, 0, 3 * k);
				cloth(a, 1, 2 * k);
				cloth(a, 2, k);
			}
			put(a, 3, 0, log(ahead));
		}
		put(1, 3, 0, log(ahead));
		for (int c = -2; c <= 2; c++) {
			for (int h = 0; h < 3 - Math.abs(c); h++) {
				put(-6, h, c, cloth);
			}
		}
		for (int k = -1; k <= 1; k += 2) {
			put(1, 0, 2 * k, rail());
			put(1, 1, 2 * k, rail(k < 0 ? side : side.getOpposite()));
			put(1, 1, k, rail(k < 0 ? side.getOpposite() : side));
			put(1, 2, k, rail());
		}
		chest(-5, 0, table);
		bed(-5, -2);
		if (rand(0, 4, 0) < 0.6) {
			bed(-5, 2);
		} else {
			barrel(-5, 0, 2, Direction.UP);
			put(-4, 0, 2, Blocks.CARTOGRAPHY_TABLE);
		}
		hang(-3, 2, 0);
		put(-3, 0, 0, Blocks.BROWN_CARPET);
		put(-2, 0, 0, Blocks.BROWN_CARPET);
	}

	/** Two small ones side by side, one for sleeping and one for stores. */
	private void tents(String table) {
		for (int k = -1; k <= 1; k += 2) {
			int mid = 3 * k;
			for (int a = -5; a <= -1; a++) {
				for (int j = -1; j <= 1; j += 2) {
					cloth(a, 0, mid + 2 * j);
					cloth(a, 1, mid + j);
				}
				put(a, 2, mid, log(ahead));
			}
			for (int c = -1; c <= 1; c++) {
				put(-5, 0, mid + c, k < 0 ? cloth : stripe);
			}
			put(-5, 1, mid, k < 0 ? cloth : stripe);
			hang(-1, 1, mid);
		}
		boolean left = rand(6, 17, 0) < 0.5;
		int sleep = left ? -3 : 3;
		bed(-4, sleep - 1);
		bed(-4, sleep + 1);
		put(-3, 0, sleep, Blocks.BROWN_CARPET);
		chest(-4, -sleep, table);
		barrel(-4, 0, -sleep - 1, Direction.UP);
		barrel(-4, 0, -sleep + 1, Direction.UP);
		barrel(-3, 0, -sleep + 1, ahead);
	}

	/** A great cloth on poles over beds and a long table. */
	private void awning(String table) {
		for (int k = -1; k <= 1; k += 2) {
			for (int h = 0; h < 3; h++) {
				put(-5, h, 4 * k, style.log);
				put(0, h, 4 * k, style.log);
			}
			put(0, 3, 4 * k, style.log);
		}
		for (int c = -4; c <= 4; c++) {
			for (int a = -5; a <= 0; a++) {
				// It falls towards the back; the stripes run with it.
				int h = a < -3 ? 3 : 4;
				if (rand(a, 18, c) > 0.05) {
					put(a, h, c, Math.floorMod(c, 2) == 0 ? cloth : stripe);
				}
			}
			if (Math.abs(c) < 4) {
				cloth(-5, 0, c);
				if (rand(c, 19, 0) < 0.6) {
					cloth(-5, 1, c);
				}
			}
		}
		chest(-4, 0, table);
		bed(-4, -3);
		bed(-4, 3);
		barrel(-4, 0, -1, Direction.UP);
		barrel(-4, 0, 1, ahead);
		for (int c = 1; c <= 3; c++) {
			put(-1, 0, c, planks);
		}
		put(-1, 1, 2, Blocks.CANDLE.defaultBlockState().setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 3).setValue(net.minecraft.world.level.block.CandleBlock.LIT, true));
		put(-1, 0, -3, stairs(side.getOpposite()));
		put(-1, 0, -2, Blocks.CARTOGRAPHY_TABLE);
		hang(-2, 3, 0);
	}

	/** Walls of logs and a roof that has begun to give way. */
	private void cabin(String table) {
		for (int a = -6; a <= -1; a++) {
			for (int c = -3; c <= 3; c++) {
				int roof = Math.min(4, 5 - Math.abs(c));
				boolean gable = a == -6 || a == -1;
				boolean wall = gable || Math.abs(c) == 3;
				for (int h = 0; h < roof && wall; h++) {
					boolean door = a == -1 && c == 0 && h < 2;
					boolean window = h == 1 && (gable ? a == -6 && Math.abs(c) == 1 : a == -3);
					if (window) {
						put(a, h, c, gable ? rail(side, side.getOpposite()) : rail(ahead, ahead.getOpposite()));
					} else if (!door && (h < 2 || rand(a, 20 + h, c) > 0.12)) {
						put(a, h, c, log(gable ? side : ahead));
					}
				}
				if (rand(a, 24, c) > 0.1) {
					put(a, roof, c, planks);
				}
			}
		}
		chest(-5, 0, table);
		bed(-5, -2);
		bed(-5, 2);
		barrel(-2, 0, 2, side.getOpposite());
		put(-2, 0, -2, Blocks.CRAFTING_TABLE);
		put(-3, 0, 0, Blocks.BROWN_CARPET);
		put(-3, 4, 0, planks);
		hang(-3, 3, 0);
	}

	/** Boards on posts, out of reach of what walks below. The chest is up there. */
	private void lookout(String table) {
		for (int a = -5; a <= -1; a++) {
			for (int c = -2; c <= 2; c++) {
				boolean corner = (a == -5 || a == -1) && Math.abs(c) == 2;
				boolean edge = a == -5 || a == -1 || Math.abs(c) == 2;
				put(a, 3, c, corner ? style.log : planks);
				if (corner) {
					for (int h = 0; h < 3; h++) {
						put(a, h, c, style.log);
					}
				}
				if (edge && !(a == -1 && c == 0)) {
					boolean across = a == -5 || a == -1;
					boolean along = Math.abs(c) == 2;
					BlockState rail = corner ? rail(a == -5 ? ahead : ahead.getOpposite(), c < 0 ? side : side.getOpposite())
						: across && c != -1 && c != 1 || across && a == -5 || along ? rail(across ? side : ahead, across ? side.getOpposite() : ahead.getOpposite()) : rail(c < 0 ? side.getOpposite() : side);
					put(a, 4, c, rail);
				} else {
					put(a, 4, c, Blocks.CAVE_AIR);
				}
				put(a, 5, c, corner ? rail() : Blocks.CAVE_AIR.defaultBlockState());
				put(a, 6, c, corner ? rail() : Blocks.CAVE_AIR.defaultBlockState());
				cloth(a, 7, c);
			}
		}
		for (int h = 0; h < 3; h++) {
			put(-1, h, 0, style.log);
		}
		for (int h = 0; h < 4; h++) {
			put(0, h, 0, Blocks.LADDER.defaultBlockState().setValue(net.minecraft.world.level.block.LadderBlock.FACING, ahead));
		}
		chest(-4, 4, 0, table);
		barrel(-4, 4, 1, Direction.UP);
		put(-4, 4, -1, Blocks.CARTOGRAPHY_TABLE);
		bed(-4, -1);
		bed(-4, 1);
		barrel(-2, 0, 1, Direction.UP);
		hang(-3, 2, 0);
	}

	/** The boat that brought them, keel up, is the roof now. */
	private void wreck(String table) {
		Block hull = rand(7, 21, 0) < 0.5 ? Blocks.DARK_OAK_PLANKS : Blocks.SPRUCE_PLANKS;
		int[] wide = {1, 2, 3, 3, 3, 3, 2};
		for (int i = 0; i < wide.length; i++) {
			int a = i - 6;
			int w = wide[i];
			for (int c = -w; c <= w; c++) {
				int top = Math.abs(c) == w ? 1 : Math.abs(c) == w - 1 ? 2 : 3;
				for (int h = 0; h <= top; h++) {
					boolean shell = h == top || Math.abs(c) == w || i == 0;
					if (shell && (h == 3 || rand(a, 25 + h, c) > 0.09)) {
						put(a, h, c, hull);
					}
				}
			}
			put(a, w > 1 ? 4 : 3, 0, log(ahead));
		}
		put(1, 4, 0, log(ahead));
		put(1, 3, 0, log(Direction.UP));
		chest(-4, 0, table);
		bed(-4, -2);
		bed(-4, 2);
		barrel(-1, 0, -1, ahead);
		hang(-3, 2, 0);
		// The mast with what is left of the sail.
		for (int a = -5; a <= -1; a++) {
			put(a, 0, 5, log(ahead));
			if (a > -4) {
				cloth(a, 0, 4);
			}
		}
	}

	/** A lean-to for one, for places without much room. */
	void bivouac(String table, boolean level) {
		int m = rand(8, 22, 0) < 0.5 ? 1 : -1;
		if (level) {
			ground(4, 3);
			clutter(0, -3 * m);
		}
		for (int c = -2; c <= 2; c++) {
			cloth(-2, 0, c);
			cloth(-2, 1, c);
			cloth(-1, 2, c);
			put(0, 2, c, log(side));
		}
		for (int k = -1; k <= 1; k += 2) {
			put(0, 0, 2 * k, rail());
			put(0, 1, 2 * k, rail());
			cloth(-1, 0, 2 * k);
			cloth(-1, 1, 2 * k);
		}
		chest(-1, 0, table);
		bed(-1, m);
		barrel(-1, 0, -m, Direction.UP);
		put(-1, 1, -m, Blocks.CANDLE.defaultBlockState().setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 3).setValue(net.minecraft.world.level.block.CandleBlock.LIT, true));
		put(2, 0, 0, style.fire);
		put(2, 0, 2 * m, log(ahead));
		put(3, 0, 2 * m, log(ahead));
		hang(0, 1, -m);
	}
}
