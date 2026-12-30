package com.lostworld.world;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import com.lostworld.Eras;
import com.lostworld.world.Cavern.Column;
import com.lostworld.world.Cavern.Fluid;
import com.lostworld.world.Cavern.Point;
import com.lostworld.world.Cavern.Zone;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The ancient tunnel in the wall of each cavern, half buried, with a gate to the land below the eras at its end. Built when somebody comes
 * near, so caverns explored long ago have one too.
 */
public final class EraGate {
	private static final int LENGTH = 19;
	private static final Map<Long, Optional<Mouth>> KNOWN = new ConcurrentHashMap<>();

	/** The first block of the floor inside the wall, and the way in. */
	public record Mouth(int x, int y, int z, Direction in) {
		BlockPos at(int ahead, int side, int up) {
			return new BlockPos(x + in.getStepX() * ahead - in.getStepZ() * side, y + up, z + in.getStepZ() * ahead + in.getStepX() * side);
		}
	}

	private EraGate() {
	}

	public static void forget() {
		KNOWN.clear();
	}

	/** Null if the walls of this cavern leave no room for one. */
	public static Mouth of(Cavern cavern) {
		return KNOWN.computeIfAbsent(cavern.seed, seed -> Optional.ofNullable(find(cavern))).orElse(null);
	}

	private static Mouth find(Cavern cavern) {
		Mouth best = null;
		double bestScore = 0;
		int first = (int) (Noise.rand(cavern.seed, 71, 5, 9) * 4);
		for (int k = 0; k < 4; k++) {
			Direction way = Direction.from2DDataValue(first + k & 3);
			for (int aside = -260; aside <= 260; aside += 13) {
				// Inwards from outside until the ground lies open.
				int x = 0;
				int z = 0;
				boolean wall = false;
				for (int r = 760; r > 60; r -= wall ? 1 : 12) {
					x = cavern.centerX + way.getStepX() * r - way.getStepZ() * aside;
					z = cavern.centerZ + way.getStepZ() * r + way.getStepX() * aside;
					double d = cavern.wallDistance(x, z);
					if (d < 1.03 && !wall) {
						wall = true;
						r += 13;
						continue;
					}
					if (d < 0.985) {
						break;
					}
				}
				for (int k2 = 0; k2 < 26; k2++) {
					Column c = cavern.column(x, z);
					if (c.open() && c.ceil - c.floor > 7 && c.d < 1) {
						break;
					}
					x -= way.getStepX();
					z -= way.getStepZ();
				}
				double score = score(cavern, x, z, way);
				if (score > bestScore) {
					bestScore = score;
					best = new Mouth(x, cavern.column(x, z).floor, z, way);
				}
			}
			if (bestScore > 8.5) {
				break;
			}
		}
		return best;
	}

	/** Level, dry ground outside, nothing but rock inside. */
	private static double score(Cavern cavern, int x, int z, Direction way) {
		Column here = cavern.column(x, z);
		if (!here.open() || here.fluid != Fluid.NONE || here.zone != Zone.JUNGLE || here.rift || here.floor > 6 || here.floor < -56) {
			return 0;
		}
		double score = 10;
		for (int ahead = -10; ahead <= LENGTH + 3; ahead += 3) {
			for (int side = -4; side <= 4; side += 4) {
				Column c = cavern.column(x + way.getStepX() * ahead - way.getStepZ() * side, z + way.getStepZ() * ahead + way.getStepX() * side);
				if (ahead < 0) {
					if (!c.open() || c.fluid != Fluid.NONE || c.zone != Zone.JUNGLE) {
						return 0;
					}
					score -= Math.max(0, Math.abs(c.floor - here.floor) - 1) * 0.25;
				} else if (ahead > 8 && c.d < 1.0) {
					return 0;
				}
			}
		}
		return Math.max(0.01, score);
	}

	/** Opens the tunnel near players. */
	public static void tick(ServerLevel level) {
		CavernLocator locator = ((CavernHost) level.getChunkSource().getGenerator().getBiomeSource()).lostworld$getLocator();
		if (locator == null) {
			return;
		}
		for (ServerPlayer player : level.players()) {
			Cavern cavern = player.getY() > 60 ? null : locator.near(player.getBlockX(), player.getBlockZ(), 0);
			Mouth mouth = cavern == null ? null : of(cavern);
			if (mouth != null && Noise.hypot(player.getX() - mouth.x, player.getZ() - mouth.z) < 110) {
				open(level, cavern, mouth);
			}
		}
	}

	private static void open(ServerLevel level, Cavern cavern, Mouth mouth) {
		BlockPos end = mouth.at(LENGTH, 0, 1);
		BlockPos front = mouth.at(-6, 0, 0);
		if (!level.hasChunksAt(Math.min(end.getX(), front.getX()) - 7, Math.min(end.getZ(), front.getZ()) - 7, Math.max(end.getX(), front.getX()) + 7, Math.max(end.getZ(), front.getZ()) + 7)
			|| level.getBlockState(end).is(Eras.GATE)) {
			return;
		}
		long seed = cavern.seed;
		for (int ahead = -5; ahead <= LENGTH + 1; ahead++) {
			boolean arch = Math.floorMod(ahead, 6) == 0;
			boolean face = ahead == 0 || ahead == 1;
			for (int side = -5; side <= 5; side++) {
				int off = Math.abs(side);
				for (int up = 0; up <= 8; up++) {
					BlockPos pos = mouth.at(ahead, side, up);
					double rot = Noise.rand(seed, pos.getX(), pos.getY(), pos.getZ());
					double round = Noise.hypot(side / 3.4, Math.max(0, up - 2.2) / 3.4);
					if (ahead < 0) {
						// Clears what has slid down in front, no wider than need be.
						if (up > 0 && round < 1.12 && level.getBlockState(pos).getDestroySpeed(level, pos) >= 0) {
							level.setBlock(pos, Blocks.CAVE_AIR.defaultBlockState(), 2);
						} else if (up == 0 && off < 3 && rot < 0.8 - off * 0.16 - ahead * -0.07 && !level.getBlockState(pos).isAir()) {
							level.setBlock(pos, stones(rot), 2);
						}
						continue;
					}
					if (ahead > LENGTH) {
						if (off < 4 && up < 7) {
							level.setBlock(pos, Eras.TUNNEL_BRICKS.defaultBlockState(), 2);
						}
						continue;
					}
					if (up == 0) {
						if (off < 4) {
							level.setBlock(pos, off < 3 || face ? stones(rot) : Blocks.COBBLED_DEEPSLATE.defaultBlockState(), 2);
						}
					} else if (face && round >= 1 && round < 1.62) {
						// A gate as high as three men, to be seen from afar.
						boolean rune = up == 3 && off == 4;
						level.setBlock(pos, (rune ? side < 0 ? Eras.FROST_RUNE : Eras.COAL_RUNE : up == 7 && off == 0 ? Eras.AMBER_LAMP : rot < 0.3 ? Eras.TUNNEL_RELIEF : Eras.TUNNEL_BRICKS).defaultBlockState(), 2);
					} else if (round < 1) {
						boolean rib = arch && !face && (off == 3 || round > 0.86);
						boolean rubble = ahead > 3 && ahead < 9 && up < 5.6 - Math.abs(ahead - 6) * 1.1 + 1.6 * rot;
						BlockState state = rib ? up == 3 ? ahead % 4 == 0 ? Eras.FROST_RUNE.defaultBlockState() : Eras.COAL_RUNE.defaultBlockState() : Eras.TUNNEL_BRICKS.defaultBlockState()
							: rubble ? (rot < 0.3 ? Blocks.GRAVEL : rot < 0.66 ? Blocks.COBBLED_DEEPSLATE : Blocks.TUFF).defaultBlockState() : Blocks.CAVE_AIR.defaultBlockState();
						level.setBlock(pos, state, 2);
					} else if (round < 1.4 && ahead > 1) {
						BlockState wall = level.getBlockState(pos);
						if (!wall.isSolidRender(level, pos) || !wall.getFluidState().isEmpty() || wall.is(Blocks.GRAVEL) || wall.is(Blocks.SAND)) {
							level.setBlock(pos, Blocks.DEEPSLATE.defaultBlockState(), 2);
						}
					}
				}
			}
		}
		BlockPos gate = mouth.at(LENGTH, 0, 1);
		EraBuilder.portal((x, y, z, state) -> level.setBlock(new BlockPos(x, y, z), state, 2), gate.getX(), gate.getY(), gate.getZ(), mouth.in.getAxis() == Direction.Axis.Z);
		// Somebody has been here and left a drawing of what lies behind.
		BlockPos chest = mouth.at(LENGTH - 3, 2, 1);
		level.setBlock(chest, Blocks.CHEST.defaultBlockState().setValue(net.minecraft.world.level.block.ChestBlock.FACING, mouth.in.getCounterClockWise()), 2);
		if (level.getBlockEntity(chest) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity box) {
			box.setLootTable(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE, com.lostworld.LostWorld.id("chests/tunnel_mouth")), seed);
		}
		BlockPos lamp = mouth.at(LENGTH - 3, -2, 1);
		level.setBlock(lamp, Eras.AMBER_LAMP.defaultBlockState(), 2);
	}

	private static BlockState stones(double rot) {
		return (rot < 0.2 ? Eras.TUNNEL_TILES : rot > 0.86 ? Blocks.COBBLED_DEEPSLATE : Eras.TUNNEL_BRICKS).defaultBlockState();
	}

	/** Where somebody comes out who steps through the gate at this place. Null if there is nowhere to go. */
	public static Fate.Way through(ServerLevel from, ServerLevel to, BlockPos at) {
		if (to.dimension() == Eras.LEVEL) {
			if (!(to.getChunkSource().getGenerator() instanceof EraGenerator eras)) {
				return null;
			}
			EraShape.Hall hall = eras.shape().hall(Math.floorDiv(at.getX(), CavernLocator.CELL), Math.floorDiv(at.getZ(), CavernLocator.CELL));
			for (int side = 1; side >= -1; side -= 2) {
				Vec3 spot = new Vec3(hall.gate.bx() + 0.5, hall.base + 2, hall.gate.bz() + 0.5 + side * 2.6);
				if (side < 0 || free(to, spot)) {
					return new Fate.Way(spot, side > 0 ? 0 : 180);
				}
			}
		}
		CavernLocator locator = ((CavernHost) to.getChunkSource().getGenerator().getBiomeSource()).lostworld$getLocator();
		if (locator == null) {
			return new Fate.Way(Vec3.atBottomCenterOf(to.getSharedSpawnPos()), 0);
		}
		int i = Math.floorDiv(at.getX(), EraShape.CELL);
		int j = Math.floorDiv(at.getZ(), EraShape.CELL);
		Cavern cavern = locator.cellAt(i * CavernLocator.CELL + CavernLocator.CELL / 2, j * CavernLocator.CELL + CavernLocator.CELL / 2);
		Mouth mouth = of(cavern);
		if (mouth == null) {
			Point lakes = cavern.toWorld(cavern.plan.lakes);
			return new Fate.Way(new Vec3(lakes.x(), cavern.column((int) lakes.x(), (int) lakes.z()).floor + 1, lakes.z()), 0);
		}
		// Nobody may ever have been in that cavern.
		for (int ahead = -14; ahead <= LENGTH + 10; ahead += 8) {
			for (int side = -8; side <= 8; side += 8) {
				to.getChunkAt(mouth.at(ahead, side, 0));
			}
		}
		open(to, cavern, mouth);
		return new Fate.Way(Vec3.atBottomCenterOf(mouth.at(LENGTH - 2, 0, 1)), mouth.in.getOpposite().toYRot());
	}

	private static boolean free(ServerLevel level, Vec3 at) {
		return level.noCollision(new AABB(at.x - 0.4, at.y + 0.05, at.z - 0.4, at.x + 0.4, at.y + 1.9, at.z + 0.4));
	}
}
