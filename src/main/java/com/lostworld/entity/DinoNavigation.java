package com.lostworld.entity;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import com.lostworld.LostWorld;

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
		maxDistanceToWaypoint = Math.max(0.75F, mob.getBbWidth() * 0.5F);
		Vec3i next = path.getNextNodePos();
		// The body rests on the highest bump below it, so it may stand well above the node.
		if (Math.abs(mob.getX() - next.getX() - 0.5) < maxDistanceToWaypoint && Math.abs(mob.getZ() - next.getZ() - 0.5) < maxDistanceToWaypoint
			&& Math.abs(mob.getY() - next.getY()) < 3.5) {
			path.advance();
		}
		doStuckDetection(at);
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

	private static final class Evaluator extends WalkNodeEvaluator {
		private final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();

		private boolean soft(PathfindingContext context, int x, int y, int z) {
			return context.getBlockState(at.set(x, y, z)).is(LostWorld.FOLIAGE);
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
			boolean trunk = false;
			int before = (entityWidth - 1) / 2;
			int step = Mth.floor(Math.max(1, mob.maxUpStep()));
			// What stands below the middle decides about the ground, with everything around it.
			types.add(getPathType(context, x, y, z));
			for (int k = 0; k < entityHeight; k++) {
				for (int i = -before; i < entityWidth - before; i++) {
					for (int j = -before; j < entityWidth - before; j++) {
						boolean middle = i == 0 && j == 0;
						// Hundreds of blocks per step for the giants: the upper part of the body is looked at in a chequered pattern.
						if (middle && k == 0 || !middle && k > 3 && entityWidth > 2 && (i + j + k & 1) != 0) {
							continue;
						}
						BlockState state = context.getBlockState(at.set(x + i, y + k, z + j));
						if (state.isAir()) {
							continue;
						}
						if (state.is(LostWorld.FOLIAGE)) {
							if (k >= 1 && !state.canBeReplaced()) {
								leaves++;
								trunk |= !state.is(BlockTags.LEAVES);
							}
							continue;
						}
						PathType type = context.getPathTypeFromState(x + i, y + k, z + j);
						if (type == PathType.BLOCKED && (middle || k >= step)) {
							// Nothing else matters any more.
							types.add(type);
							return types;
						}
						if (type != PathType.OPEN && type != PathType.WALKABLE && type != PathType.BLOCKED) {
							types.add(type);
						}
					}
				}
			}
			if (trunk || leaves > entityWidth * entityWidth) {
				types.add(PathType.DAMAGE_OTHER);
			} else if (leaves > 0) {
				types.add(PathType.DANGER_OTHER);
			}
			return types;
		}
	}
}
