package com.lostworld.block;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

import com.lostworld.Glacier;
import com.lostworld.Sounds;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;

/** Ice that no tool breaks. It gives way when its condition is met. */
public class RimeSealBlock extends Block {
	public RimeSealBlock(Properties properties) {
		super(properties);
	}

	/** Opens the nearest seal within this distance, as a whole. */
	public static void open(ServerLevel level, BlockPos near, int reach) {
		BlockPos first = null;
		for (BlockPos pos : BlockPos.betweenClosed(near.offset(-reach, -4, -reach), near.offset(reach, 8, reach))) {
			if (level.getBlockState(pos).is(Glacier.SEAL) && (first == null || pos.distSqr(near) < first.distSqr(near))) {
				first = pos.immutable();
			}
		}
		if (first == null) {
			return;
		}
		ArrayDeque<BlockPos> open = new ArrayDeque<>(Set.of(first));
		Set<BlockPos> seen = new HashSet<>(open);
		while (!open.isEmpty() && seen.size() < 120) {
			BlockPos pos = open.poll();
			for (Direction side : Direction.values()) {
				if (level.getBlockState(pos.relative(side)).is(Glacier.SEAL) && seen.add(pos.relative(side))) {
					open.add(pos.relative(side));
				}
			}
		}
		for (BlockPos pos : seen) {
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, defaultSeal()), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 14, 0.3, 0.3, 0.3, 0.05);
			level.removeBlock(pos, false);
		}
		level.playSound(null, first, Sounds.SEAL, SoundSource.BLOCKS, 3, 1.2F);
	}

	private static net.minecraft.world.level.block.state.BlockState defaultSeal() {
		return Glacier.SEAL.defaultBlockState();
	}
}
