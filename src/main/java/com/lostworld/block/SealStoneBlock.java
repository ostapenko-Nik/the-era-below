package com.lostworld.block;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

import com.lostworld.LostWorld;
import com.lostworld.Naturalist;
import com.lostworld.Sounds;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;

/** What the gates of the drowned city are made of. No tool breaks it; it crumbles when its riddle is solved. */
public class SealStoneBlock extends Block {
	private static final int MOST = 80;

	public SealStoneBlock(Properties properties) {
		super(properties);
	}

	/** Every seal in one piece with those next to this place falls to dust, and so does the eye in the middle of it. */
	public static void open(ServerLevel level, BlockPos near) {
		ArrayDeque<BlockPos> open = new ArrayDeque<>();
		Set<BlockPos> seen = new HashSet<>();
		for (BlockPos pos : BlockPos.betweenClosed(near.offset(-2, -3, -2), near.offset(2, 3, 2))) {
			if (level.getBlockState(pos).is(LostWorld.SEAL_STONE)) {
				open.add(pos.immutable());
				seen.add(pos.immutable());
			}
		}
		if (open.isEmpty()) {
			return;
		}
		boolean eye = level.getBlockState(near).is(LostWorld.STONE_EYE);
		while (!open.isEmpty() && seen.size() < MOST) {
			BlockPos pos = open.poll();
			for (net.minecraft.core.Direction side : net.minecraft.core.Direction.values()) {
				BlockPos next = pos.relative(side);
				if (level.getBlockState(next).is(LostWorld.SEAL_STONE) && seen.add(next)) {
					open.add(next);
				}
			}
		}
		if (eye) {
			seen.add(near);
		}
		for (BlockPos pos : seen) {
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(pos)), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 14, 0.3, 0.3, 0.3, 0.05);
			level.removeBlock(pos, false);
		}
		level.playSound(null, near, Sounds.SEAL, SoundSource.BLOCKS, 2, 1);
		level.playSound(null, near, SoundEvents.DEEPSLATE_BRICKS_BREAK, SoundSource.BLOCKS, 2, 0.5F);
		for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, new AABB(near).inflate(24))) {
			Naturalist.award(player, "riddles", eye ? "light" : "levers");
		}
	}
}
