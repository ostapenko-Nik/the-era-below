package com.lostworld.world;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.lostworld.LostWorld;
import com.lostworld.block.MaelstromBlock;
import com.lostworld.block.MaelstromBlockEntity;
import com.lostworld.block.UndertowBlock;
import com.lostworld.world.Cavern.Column;
import com.lostworld.world.Cavern.Fluid;
import com.lostworld.world.Cavern.Point;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Sinkhole: a funnel of water in the deepest lake of a cavern that leads down to the hushed sea. It opens when somebody comes near, so
 * caverns that were explored before the sea existed get theirs too.
 */
public final class SeaGate {
	/** From the bed of the lake down to the eye. */
	private static final int DEPTH = 8;
	/** How far the arms of the whirl reach. */
	private static final int ARMS = 15;
	private static final Map<Long, Point> KNOWN = new ConcurrentHashMap<>();

	private SeaGate() {
	}

	public static void forget() {
		KNOWN.clear();
	}

	/** Middle of the whirl: the deepest still water close to the middle of the lakes. */
	public static Point of(Cavern cavern) {
		return KNOWN.computeIfAbsent(cavern.seed, seed -> {
			Point lakes = cavern.toWorld(cavern.plan.lakes);
			Point best = null;
			double bestScore = -1e9;
			for (int i = 0; i < 900; i++) {
				double r = 5 * Math.sqrt(i);
				double x = Math.floor(lakes.x() + Math.cos(i * 2.399963) * r);
				double z = Math.floor(lakes.z() + Math.sin(i * 2.399963) * r);
				Column c = cavern.column((int) x, (int) z);
				if (!c.open() || c.fluid != Fluid.WATER || c.fallTop > c.fluidLevel) {
					continue;
				}
				double score = Math.min(9, c.fluidLevel - c.floor) - r * 0.02;
				for (int side = 0; side < 4 && score > bestScore; side++) {
					// Open water all around.
					Column by = cavern.column((int) x + (side == 0 ? 5 : side == 1 ? -5 : 0), (int) z + (side == 2 ? 5 : side == 3 ? -5 : 0));
					score -= by.fluid == Fluid.WATER && by.fluidLevel == c.fluidLevel ? 0 : 4;
				}
				if (score > bestScore) {
					bestScore = score;
					best = new Point(x, z);
				}
			}
			return best == null ? lakes : best;
		});
	}

	/** Opens the whirl near players. */
	public static void tick(ServerLevel level) {
		CavernLocator locator = ((CavernHost) level.getChunkSource().getGenerator().getBiomeSource()).lostworld$getLocator();
		if (locator == null) {
			return;
		}
		for (ServerPlayer player : level.players()) {
			Cavern cavern = locator.near(player.getBlockX(), player.getBlockZ(), 0);
			if (cavern == null || player.getY() > 60) {
				continue;
			}
			Point gate = of(cavern);
			if (Noise.hypot(player.getX() - gate.x(), player.getZ() - gate.z()) < 110) {
				open(level, cavern, gate);
			}
		}
	}

	/** Cuts the funnel into the lake and the rock under it. Wells of older versions turn into one, too. */
	private static void open(ServerLevel level, Cavern cavern, Point gate) {
		int gx = (int) gate.x();
		int gz = (int) gate.z();
		Column middle = cavern.column(gx, gz);
		int surface = middle.fluid == Fluid.WATER ? middle.fluidLevel : middle.floor;
		int eye = Math.max(Cavern.BOTTOM - 4, middle.floor - DEPTH);
		if (!level.hasChunksAt(gx - ARMS, gz - ARMS, gx + ARMS, gz + ARMS) || level.getBlockState(new BlockPos(gx, eye, gz)).is(LostWorld.MAELSTROM)) {
			return;
		}
		BlockState down = LostWorld.UNDERTOW.defaultBlockState().setValue(UndertowBlock.UP, false);
		BlockState whirl = LostWorld.MAELSTROM.defaultBlockState();
		double high = surface - eye + 1;
		double wide = MaelstromBlockEntity.radius(1);
		for (int dx = -ARMS; dx <= ARMS; dx++) {
			for (int dz = -ARMS; dz <= ARMS; dz++) {
				double r = Noise.hypot(dx, dz);
				if (r > ARMS) {
					continue;
				}
				double turn = Math.atan2(dz, dx) / (Math.PI * 2);
				Column c = cavern.column(gx + dx, gz + dz);
				if (r > wide) {
					// Arms of the whirl, worn into the bed of the lake.
					double arm = Math.floorMod((long) Math.floor((turn * 3 + Math.log(r) * 1.5) * 100), 100L) / 100.0;
					BlockPos bed = new BlockPos(gx + dx, c.floor, gz + dz);
					if (arm < 0.24 && c.fluid == Fluid.WATER && c.floor < c.fluidLevel && soft(level.getBlockState(bed))) {
						level.setBlock(bed, lining(dx, c.floor, dz, arm < 0.08), 2);
					}
					continue;
				}
				for (int y = eye - 1; y <= surface; y++) {
					BlockPos pos = new BlockPos(gx + dx, y, gz + dz);
					double wall = MaelstromBlockEntity.radius((y - eye + 0.5) / high);
					double coil = Math.floorMod((long) Math.floor((turn * 3 - (y - eye) * 0.13) * 100), 100L) / 100.0;
					if (y == eye - 1) {
						if (r < 4) {
							level.setBlock(pos, Blocks.DARK_PRISMARINE.defaultBlockState(), 2);
						}
					} else if (y == eye && r <= wall + 0.3) {
						level.setBlock(pos, whirl.setValue(MaelstromBlock.EYE, dx == 0 && dz == 0), 2);
					} else if (r <= wall + 0.3) {
						level.setBlock(pos, down, 2);
					} else if (y <= c.floor && r <= wall + 1.9) {
						level.setBlock(pos, lining(dx, y, dz, coil < 0.16), 2);
					}
				}
				for (int y = surface + 1; y <= Math.max(surface + 2, c.floor + 2); y++) {
					// Lilies, reeds, a bit of the shore.
					BlockPos pos = new BlockPos(gx + dx, y, gz + dz);
					if (!level.getBlockState(pos).isAir()) {
						level.setBlock(pos, Blocks.CAVE_AIR.defaultBlockState(), 2);
					}
				}
			}
		}
		if (level.getBlockEntity(new BlockPos(gx, eye, gz)) instanceof MaelstromBlockEntity heart) {
			heart.rise(surface - eye);
			level.sendBlockUpdated(heart.getBlockPos(), heart.getBlockState(), heart.getBlockState(), 2);
		}
	}

	private static boolean soft(BlockState state) {
		return state.is(BlockTags.SAND) || state.is(BlockTags.DIRT) || state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(Blocks.CLAY) || state.is(Blocks.GRAVEL);
	}

	private static BlockState lining(int x, int y, int z, boolean bright) {
		int n = Math.floorMod(x * 31 + z * 17 + y * 7, 6);
		return (bright ? n < 2 ? Blocks.SEA_LANTERN : Blocks.PRISMARINE_BRICKS : n == 0 ? Blocks.PRISMARINE : Blocks.DARK_PRISMARINE).defaultBlockState();
	}

	/** Room to stand, on something to stand on: trees and stones grow where the shape of the land knows nothing of them. */
	private static boolean free(ServerLevel level, Vec3 at) {
		BlockPos feet = BlockPos.containing(at);
		return level.noCollision(new AABB(at.x - 0.9, at.y + 0.1, at.z - 0.9, at.x + 0.9, at.y + 2.4, at.z + 0.9)) && level.getFluidState(feet).isEmpty()
			&& !level.getBlockState(feet.below()).getCollisionShape(level, feet.below()).isEmpty();
	}

	/** Where somebody comes out who enters the current at this place of the given level. Null if there is nowhere to go. */
	public static Vec3 exit(ServerLevel from, ServerLevel to, Vec3 at) {
		if (from.dimension() == Level.OVERWORLD) {
			if (!(to.getChunkSource().getGenerator() instanceof SeaGenerator sea)) {
				return null;
			}
			SeaShape.Place spring = sea.shape().spring(at.x, at.z);
			for (int r = 12; r < 22; r++) {
				for (int side = 0; side < 8; side++) {
					double a = side * Math.PI / 4 + 0.6;
					int x = (int) Math.floor(spring.x() + Math.cos(a) * r);
					int z = (int) Math.floor(spring.z() + Math.sin(a) * r);
					SeaShape.Column c = sea.shape().column(x, z);
					Vec3 spot = new Vec3(x + 0.5, c.floor + 1, z + 0.5);
					if (!c.wet() && free(to, spot)) {
						return spot;
					}
				}
			}
			return new Vec3(spring.x() + 6.5, SeaShape.LEVEL + 1, spring.z() + 0.5);
		}
		CavernLocator locator = ((CavernHost) to.getChunkSource().getGenerator().getBiomeSource()).lostworld$getLocator();
		if (locator == null) {
			return Vec3.atBottomCenterOf(to.getSharedSpawnPos());
		}
		Cavern best = locator.closest(at.x, at.z);
		Point gate = of(best);
		for (int r = 14; r < 70; r += 2) {
			for (int side = 0; side < 12; side++) {
				double a = side * Math.PI / 6;
				int x = (int) Math.floor(gate.x() + Math.cos(a) * r);
				int z = (int) Math.floor(gate.z() + Math.sin(a) * r);
				Column c = best.column(x, z);
				Vec3 spot = new Vec3(x + 0.5, c.floor + 1, z + 0.5);
				if (c.open() && c.fluid == Fluid.NONE && c.ceil - c.floor > 5 && free(to, spot)) {
					return spot;
				}
			}
		}
		Column c = best.column((int) gate.x() + 16, (int) gate.z());
		return new Vec3(gate.x() + 16.5, Math.max(c.floor, c.fluidLevel) + 0.2, gate.z() + 0.5);
	}
}
