package com.lostworld.entity;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import com.lostworld.LostWorld;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.phys.Vec3;

/**
 * Path finding for bodies up to five blocks wide. Vanilla calls a spot blocked as soon as one corner of the body touches a bump
 * in the ground, so on a hillside a big animal finds no way at all. Here the ground is judged under the middle of the body, bumps
 * lower than a step are ignored. Leaves and soft trunks do not stop a body (see BlockStateBaseMixin), but every spot where they would
 * touch it costs a long detour, so the animals walk around small trees and not through them.
 */
public class DinoNavigation extends GroundPathNavigation {
	private final boolean lava;
	/** Ticks in a row spent pushing against something. */
	private int scraping;
	private long searched;

	public DinoNavigation(Mob mob, Level level, boolean lava) {
		super(mob, level);
		this.lava = lava;
	}

	@Override
	protected PathFinder createPathFinder(int nodes) {
		nodeEvaluator = new Evaluator();
		return new PathFinder(nodeEvaluator, nodes) {
			@Override
			public Path findPath(PathNavigationRegion region, Mob mob, Set<BlockPos> targets, float range, int reach, float multiplier) {
				Path path = super.findPath(region, mob, targets, range, reach, multiplier);
				return path == null ? null : new CentredPath(path);
			}
		};
	}

	@Override
	protected void followThePath() {
		Vec3 at = getTempMobPos();
		maxDistanceToWaypoint = mob.horizontalCollision ? 0.75F : Math.max(0.75F, mob.getBbWidth() * 0.4F);
		Vec3i next = path.getNextNodePos();
		if (mob.onGround() && next.getY() - mob.getY() > mob.maxUpStep() + 1.5) {
			// Slipped off a ledge: the way goes on somewhere above. It pushed against the foot of the cliff for seconds here.
			fallen();
			return;
		}
		// The body rests on the highest bump below it, so it may stand well above the node.
		if (Math.abs(mob.getX() - next.getX() - 0.5) < maxDistanceToWaypoint && Math.abs(mob.getZ() - next.getZ() - 0.5) < maxDistanceToWaypoint
			&& Math.abs(mob.getY() - next.getY()) < 3.5) {
			path.advance();
		} else if (mob.horizontalCollision && ++scraping > 24 && path.getNextNodeIndex() > 0) {
			// Cut the corner too early and hangs on whatever stands there: back to the middle of the last spot.
			scraping = 0;
			Vec3i last = path.getPreviousNode().asBlockPos();
			if (Math.abs(last.getY() - mob.getY()) < 2.5 && (Math.abs(mob.getX() - last.getX() - 0.5) > 0.6 || Math.abs(mob.getZ() - last.getZ() - 0.5) > 0.6)) {
				path.setNextNodeIndex(path.getNextNodeIndex() - 1);
			}
		}
		if (!mob.horizontalCollision) {
			scraping = 0;
		}
		doStuckDetection(at);
	}

	/** Pressed against something for almost half a second, with a way to follow. */
	boolean blocked() {
		return scraping > 8 && isInProgress();
	}

	/** Goes on from the place it has landed on, if that is a part of the way further down, or looks for a new one. */
	private void fallen() {
		for (int i = path.getNextNodeIndex() + 1; i < path.getNodeCount(); i++) {
			Vec3i node = path.getNodePos(i);
			if (Math.abs(node.getY() - mob.getY()) < 1.5 && Math.abs(node.getX() + 0.5 - mob.getX()) < 1.5 && Math.abs(node.getZ() + 0.5 - mob.getZ()) < 1.5) {
				path.setNextNodeIndex(i);
				return;
			}
		}
		if (level.getGameTime() - searched > 20) {
			searched = level.getGameTime();
			recomputePath();
			if (path != null && !path.isDone() && path.getNextNodePos().getY() - mob.getY() > mob.maxUpStep() + 1.5) {
				// Even the new one begins up there.
				stop();
			}
		}
	}

	@Override
	protected boolean hasValidPathType(PathType type) {
		return lava && (type == PathType.LAVA || type == PathType.DAMAGE_FIRE || type == PathType.DANGER_FIRE) || super.hasValidPathType(type);
	}

	@Override
	public boolean isStableDestination(BlockPos pos) {
		return lava && level.getBlockState(pos).is(Blocks.LAVA) || super.isStableDestination(pos);
	}

	/** Vanilla aims at a corner of wide bodies. */
	private static final class CentredPath extends Path {
		CentredPath(Path path) {
			super(nodes(path), path.getTarget(), path.canReach());
		}

		private static List<Node> nodes(Path path) {
			List<Node> out = new ArrayList<>();
			for (int i = 0; i < path.getNodeCount(); i++) {
				out.add(path.getNode(i));
			}
			return out;
		}

		@Override
		public Vec3 getEntityPosAtNode(Entity entity, int index) {
			Node node = getNode(index);
			return new Vec3(node.x + 0.5, node.y, node.z + 0.5);
		}
	}

	/** What stands in 32 blocks of one column, a bit for each height. */
	private static final class Column {
		/** Rock, logs and everything else no body gets through. */
		int hard;
		/** Soft trunks and stems. */
		int stem;
		int leaf;
		/** Water, lava, fire and the like; looked up one by one. */
		int other;
	}

	/**
	 * The body of a giant covers hundreds of blocks at every step of a search, and neighbouring steps cover nearly the same ones.
	 * So each column is read once per search and kept as bits: a whole body is then checked with a few comparisons, and none of
	 * its blocks has to be skipped.
	 */
	private static final class Evaluator extends WalkNodeEvaluator {
		private final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
		private final Long2ObjectOpenHashMap<Column> columns = new Long2ObjectOpenHashMap<>();

		@Override
		public void done() {
			super.done();
			columns.clear();
		}

		private boolean soft(PathfindingContext context, int x, int y, int z) {
			return context.getBlockState(at.set(x, y, z)).is(LostWorld.FOLIAGE);
		}

		private Column column(PathfindingContext context, int x, int part, int z) {
			long key = BlockPos.asLong(x, part, z);
			Column found = columns.get(key);
			if (found == null) {
				found = new Column();
				for (int i = 0; i < 32; i++) {
					int y = (part << 5) + i;
					BlockState state = context.getBlockState(at.set(x, y, z));
					if (state.isAir()) {
						continue;
					}
					if (state.is(LostWorld.FOLIAGE)) {
						if (!state.canBeReplaced()) {
							if (state.is(BlockTags.LEAVES)) {
								found.leaf |= 1 << i;
							} else {
								found.stem |= 1 << i;
							}
						}
						continue;
					}
					PathType type = context.getPathTypeFromState(x, y, z);
					if (type == PathType.BLOCKED) {
						found.hard |= 1 << i;
					} else if (type != PathType.OPEN && type != PathType.WALKABLE) {
						found.other |= 1 << i;
					}
				}
				columns.put(key, found);
			}
			return found;
		}

		/** The bits from height y upwards, the lowest first. */
		private static long cut(int low, int high, int y) {
			return ((low & 0xFFFFFFFFL) | (long) high << 32) >>> (y & 31);
		}

		@Override
		public PathType getPathType(PathfindingContext context, int x, int y, int z) {
			PathType type = super.getPathType(context, x, y, z);
			if (type == PathType.WALKABLE) {
				return soft(context, x, y - 1, z) ? PathType.OPEN : type;
			}
			if ((type == PathType.BLOCKED || type == PathType.LEAVES) && soft(context, x, y, z)) {
				PathType below = super.getPathType(context, x, y - 1, z);
				return below == PathType.BLOCKED && !soft(context, x, y - 1, z) ? PathType.WALKABLE : PathType.OPEN;
			}
			return type;
		}

		@Override
		public Set<PathType> getPathTypeWithinMobBB(PathfindingContext context, int x, int y, int z) {
			Set<PathType> types = EnumSet.noneOf(PathType.class);
			int leaves = 0;
			boolean stem = false;
			// The body walks from middle to middle, so an even width reaches into one more column on each side.
			double half = mob.getBbWidth() * 0.5;
			int from = Mth.floor(0.55 - half);
			int to = Mth.floor(0.45 + half);
			long body = (1L << Math.min(32, entityHeight)) - 1;
			long step = -1L << Mth.floor(Math.max(1, mob.maxUpStep()));
			int part = y >> 5;
			boolean two = (y & 31) + entityHeight > 32;
			// What stands below the middle decides about the ground, with everything around it.
			types.add(getPathType(context, x, y, z));
			for (int i = from; i <= to; i++) {
				for (int j = from; j <= to; j++) {
					Column low = column(context, x + i, part, z + j);
					Column high = two ? column(context, x + i, part + 1, z + j) : null;
					boolean middle = i == 0 && j == 0;
					if ((cut(low.hard, two ? high.hard : 0, y) & body & (middle ? -2L : step)) != 0) {
						// Nothing else matters any more.
						types.add(PathType.BLOCKED);
						return types;
					}
					stem |= (cut(low.stem, two ? high.stem : 0, y) & body & -2L) != 0;
					leaves += Long.bitCount(cut(low.leaf, two ? high.leaf : 0, y) & body & -2L);
					long other = cut(low.other, two ? high.other : 0, y) & body & (middle ? -2L : -1L);
					while (other != 0) {
						types.add(context.getPathTypeFromState(x + i, y + Long.numberOfTrailingZeros(other), z + j));
						other &= other - 1;
					}
				}
			}
			if (stem || leaves > entityWidth * entityWidth * 2) {
				types.add(PathType.DAMAGE_OTHER);
			} else if (leaves > 0) {
				types.add(PathType.DANGER_OTHER);
			}
			return types;
		}
	}
}
