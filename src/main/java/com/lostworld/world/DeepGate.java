package com.lostworld.world;

import com.lostworld.Deep;
import com.lostworld.world.SeaShape.Place;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The rings between the trenches of the hushed sea and the waters below. The upper one is built when somebody comes near, so trenches explored long ago have one too. */
public final class DeepGate {
	private DeepGate() {
	}

	private static DeepShape shape(ServerLevel any) {
		ServerLevel level = any.getServer().getLevel(Deep.LEVEL);
		return level != null && level.getChunkSource().getGenerator() instanceof DeepGenerator deep ? deep.shape() : null;
	}

	/** The middle of the ring in the trench. */
	private static BlockPos upper(DeepShape shape, Place rift) {
		return new BlockPos(rift.x(), shape.trench(rift) + 7, rift.z());
	}

	/** The closest ring in the trenches, or null. */
	public static BlockPos near(ServerLevel sea, double x, double z) {
		DeepShape shape = shape(sea);
		Place rift = shape == null ? null : shape.rift(x, z);
		return rift == null ? null : upper(shape, rift);
	}

	/** Opens the ring near players. */
	public static void tick(ServerLevel sea) {
		for (ServerPlayer player : sea.players()) {
			if (player.getY() > SeaShape.LEVEL + 20) {
				continue;
			}
			BlockPos at = near(sea, player.getX(), player.getZ());
			if (at != null && Noise.hypot(player.getX() - at.getX(), player.getZ() - at.getZ()) < 100) {
				open(sea, at);
			}
		}
	}

	private static void open(ServerLevel sea, BlockPos at) {
		if (!sea.hasChunksAt(at.getX() - 9, at.getZ() - 9, at.getX() + 9, at.getZ() + 13) || sea.getBlockState(at).is(Deep.RIFT_GATE)) {
			return;
		}
		for (int dx = -7; dx <= 7; dx++) {
			for (int dy = -6; dy <= 7; dy++) {
				for (int dz = -5; dz <= 11; dz++) {
					BlockPos pos = at.offset(dx, dy, dz);
					// A smooth hole instead of a box.
					if (Noise.hypot(dx, dy) < 7.2 - Math.max(0, Math.abs(dz - 3) - 5) * 0.8 && !sea.getBlockState(pos).is(Blocks.WATER) && sea.getBlockState(pos).getDestroySpeed(sea, pos) >= 0) {
						sea.setBlock(pos, Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
					}
				}
			}
		}
		DeepBuilder.ring((x, y, z, state) -> sea.setBlock(new BlockPos(x, y, z), state, Block.UPDATE_CLIENTS), at.getX(), at.getY(), at.getZ(), at.getY() - 9);
		sea.sendParticles(ParticleTypes.GLOW_SQUID_INK, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 60, 3, 3, 1, 0.05);
	}

	/** Where somebody comes out who enters a ring at this place. Null if there is nowhere to go. */
	public static Fate.Way through(ServerLevel to, BlockPos at, boolean craft) {
		DeepShape shape = shape(to);
		if (shape == null) {
			return null;
		}
		Place rift = shape.rift(at.getX(), at.getZ());
		if (rift == null) {
			return null;
		}
		if (to.dimension() == Deep.LEVEL) {
			Place ring = DeepShape.ring(rift);
			if (craft) {
				// Under the roof on the far side, with open water ahead: a team cannot turn before the shore.
				return new Fate.Way(new Vec3(ring.x() + 0.5, DeepShape.LEVEL - 28, ring.z() + 8.5), 0);
			}
			return new Fate.Way(new Vec3(ring.x() + 0.5, DeepShape.LEVEL - 6.5, ring.z() - 4.5), 180);
		}
		BlockPos ring = upper(shape, rift);
		for (int dx = -16; dx <= 16; dx += 16) {
			for (int dz = -16; dz <= 16; dz += 16) {
				to.getChunkAt(ring.offset(dx, 0, dz));
			}
		}
		open(to, ring);
		return new Fate.Way(new Vec3(ring.getX() + 0.5, ring.getY() - 0.5, ring.getZ() + 6.5), 0);
	}
}
