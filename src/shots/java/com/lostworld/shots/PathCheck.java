package com.lostworld.shots;

import java.util.Comparator;
import java.util.HashSet;
import java.util.PriorityQueue;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Flood fill over the real blocks: can a survival player walk (one block jumps, drops up to 3) from a to b and back? */
final class PathCheck {
	private PathCheck() {
	}

	/** Height of the walking surface with the feet in this block, or NaN if a player cannot stand here. */
	private static double stand(ServerLevel level, BlockPos pos) {
		if (!level.getFluidState(pos).isEmpty()) {
			return Double.NaN;
		}
		VoxelShape here = level.getBlockState(pos).getCollisionShape(level, pos);
		VoxelShape below = level.getBlockState(pos.below()).getCollisionShape(level, pos.below());
		double feet = here.isEmpty() ? (below.isEmpty() ? Double.NaN : pos.getY() - 1 + below.max(Direction.Axis.Y)) : pos.getY() + here.max(Direction.Axis.Y);
		if (Double.isNaN(feet) || feet < pos.getY() || feet >= pos.getY() + 1) {
			return Double.NaN;
		}
		for (int i = 1; i <= (feet > pos.getY() + 0.2 ? 2 : 1); i++) {
			if (!level.getBlockState(pos.above(i)).getCollisionShape(level, pos.above(i)).isEmpty()) {
				return Double.NaN;
			}
		}
		return feet;
	}

	static String run(ServerLevel level, BlockPos from, BlockPos to) {
		return "there: " + search(level, from, to) + ", back: " + search(level, to, from);
	}

	private static String search(ServerLevel level, BlockPos from, BlockPos to) {
		BlockPos start = null;
		for (BlockPos pos : BlockPos.withinManhattan(from, 3, 5, 3)) {
			if (!Double.isNaN(stand(level, pos))) {
				start = pos.immutable();
				break;
			}
		}
		if (start == null) {
			return "no footing at start " + from;
		}
		PriorityQueue<BlockPos> queue = new PriorityQueue<>(Comparator.comparingDouble(pos -> pos.distSqr(to)));
		Set<BlockPos> seen = new HashSet<>();
		queue.add(start);
		seen.add(start);
		BlockPos best = start;
		while (!queue.isEmpty() && seen.size() < 400000) {
			BlockPos pos = queue.poll();
			if (pos.distSqr(to) < best.distSqr(to)) {
				best = pos;
			}
			if (pos.distSqr(to) <= 20) {
				return "OK (" + seen.size() + " visited)";
			}
			double feet = stand(level, pos);
			for (Direction side : Direction.Plane.HORIZONTAL) {
				for (int dy = 1; dy >= -3; dy--) {
					BlockPos next = pos.relative(side).above(dy);
					double y = stand(level, next);
					if (Double.isNaN(y)) {
						continue;
					}
					if (y - feet <= 1.01 && seen.add(next)) {
						queue.add(next);
					}
					break;
				}
			}
		}
		return "BLOCKED, closest " + best + " of " + to + " after " + seen.size();
	}
}
