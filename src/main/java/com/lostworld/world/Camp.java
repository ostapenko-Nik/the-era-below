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
 * Somebody lived here: a tent with beds and a chest, a fire with seats and a pot, crates, a work place and a flag. Drawn piece by
 * piece by every chunk it touches. Its own directions: a runs from the back of the tent to the fire, c across.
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

	private final ChunkAccess chunk;
	private final long seed;
	private final int x;
	/** The layer people walk in. */
	private final int y;
	private final int z;
	private final Style style;
	private final Direction ahead;
	private final Direction side;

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
		container(a, 0, c, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, ahead), table);
		put(a, 1, c, Blocks.CAVE_AIR);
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
		if (style.bed == null) {
			put(a, 0, c, Blocks.GRAY_CARPET);
			put(a + 1, 0, c, Blocks.RED_CARPET);
			return;
		}
		BlockState state = style.bed.defaultBlockState().setValue(BedBlock.FACING, ahead.getOpposite());
		put(a, 0, c, state.setValue(BedBlock.PART, BedPart.HEAD));
		put(a + 1, 0, c, state);
	}

	private void cloth(int a, int h, int c) {
		// Moths, claws and years.
		if (rand(a, 5 + h, c) > 0.045) {
			put(a, h, c, Math.floorMod(a, 3) == 0 ? style.stripe : style.cloth);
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

	/** A whole camp of twelve by twelve blocks. */
	void pitch(String table) {
		ground(7, 4);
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
				put(-6, h, c, style.cloth);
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
		put(-3, 2, 0, style.lamp.defaultBlockState().setValue(LanternBlock.HANGING, true));
		put(-3, 0, 0, Blocks.BROWN_CARPET);
		put(-2, 0, 0, Blocks.BROWN_CARPET);
		fire(3, 0);
		// Seats around it.
		put(2, 0, -3, log(ahead));
		put(3, 0, -3, log(ahead));
		put(2, 0, 3, log(ahead));
		put(3, 0, 3, log(ahead));
		put(5, 0, 0, log(side));
		put(5, 0, 1, log(side));
		// Stores.
		barrel(0, 0, -4, ahead);
		barrel(-1, 0, -4, Direction.UP);
		barrel(0, 1, -4, side.getOpposite());
		put(1, 0, -4, Blocks.COMPOSTER);
		put(0, 0, 4, Blocks.CRAFTING_TABLE);
		put(1, 0, 4, Blocks.SMOKER.defaultBlockState().setValue(net.minecraft.world.level.block.AbstractFurnaceBlock.FACING, side.getOpposite()));
		lamp(5, -3);
		// The flag, or a second lamp where cloth would burn.
		if (style.banner == null) {
			lamp(5, 3);
		} else {
			put(5, 0, 3, rail());
			put(5, 1, 3, rail());
			put(5, 2, 3, style.banner.defaultBlockState().setValue(BannerBlock.ROTATION, net.minecraft.world.level.block.state.properties.RotationSegment.convertToSegment(ahead)));
		}
	}

	/** A lean-to for one, for places without much room. */
	void bivouac(String table, boolean level) {
		if (level) {
			ground(3.6, 3);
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
		bed(-1, 1);
		barrel(-1, 0, -1, Direction.UP);
		put(-1, 1, -1, Blocks.CANDLE.defaultBlockState().setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 3).setValue(net.minecraft.world.level.block.CandleBlock.LIT, true));
		put(2, 0, 0, style.fire);
		put(2, 0, -2, log(ahead));
		put(1, 0, -2, log(ahead));
		put(0, 1, -1, style.lamp.defaultBlockState().setValue(LanternBlock.HANGING, true));
	}
}
