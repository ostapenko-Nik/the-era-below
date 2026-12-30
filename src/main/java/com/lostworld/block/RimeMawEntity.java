package com.lostworld.block;

import com.lostworld.Glacier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Calm, a warning, then the storm. Whoever stands right behind something solid does not feel it. */
public class RimeMawEntity extends BlockEntity {
	public static final int CALM = 64;
	public static final int WARNING = 22;
	public static final int ROUND = CALM + WARNING + 58;
	private static final int LENGTH = 29;
	private static final int HALF = 6;

	public RimeMawEntity(BlockPos pos, BlockState state) {
		super(Glacier.MAW_ENTITY, pos, state);
	}

	static void tick(Level level, BlockPos pos, BlockState state, RimeMawEntity self) {
		ServerLevel server = (ServerLevel) level;
		int t = (int) (level.getGameTime() % ROUND);
		if (t < CALM) {
			return;
		}
		Direction out = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
		Vec3 way = Vec3.atLowerCornerOf(out.getNormal());
		Vec3 from = Vec3.atCenterOf(pos).add(way.scale(0.6));
		Vec3 end = from.add(way.scale(LENGTH));
		Vec3 side = new Vec3(way.z, 0, -way.x).scale(HALF);
		AABB hall = new AABB(from.subtract(side).subtract(0, 9, 0), end.add(side).add(0, 3, 0));
		if (server.getEntitiesOfClass(Player.class, hall.inflate(4)).isEmpty()) {
			return;
		}
		if (t < CALM + WARNING) {
			if (t == CALM) {
				level.playSound(null, pos, SoundEvents.BREEZE_INHALE, SoundSource.BLOCKS, 4, 0.5F);
			}
			server.sendParticles(ParticleTypes.SNOWFLAKE, from.x, from.y - 1, from.z, 6, 1.4, 1.2, 1.4, 0.01);
			return;
		}
		if (t % 16 == 0) {
			level.playSound(null, BlockPos.containing(from.add(end).scale(0.5)), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.BLOCKS, 2.5F, 0.5F);
		}
		for (int i = 0; i < 14; i++) {
			// A count of zero makes the spread a direction.
			Vec3 at = from.add(way.scale(level.random.nextDouble() * LENGTH)).add(side.scale(level.random.nextDouble() * 1.7 - 0.85)).add(0, -level.random.nextDouble() * 5 - 0.5, 0);
			server.sendParticles(i % 4 == 0 ? ParticleTypes.CLOUD : ParticleTypes.SNOWFLAKE, at.x, at.y, at.z, 0, way.x, 0, way.z, 0.7);
		}
		for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, hall)) {
			if (victim.isSpectator() || victim instanceof Player player && player.getAbilities().flying || sheltered(level, victim, way)) {
				continue;
			}
			Vec3 v = victim.getDeltaMovement();
			victim.setDeltaMovement(v.x * 0.6 + way.x * 0.34, v.y, v.z * 0.6 + way.z * 0.34);
			victim.hurtMarked = true;
			if (victim.canFreeze()) {
				victim.setTicksFrozen(Math.min(victim.getTicksRequiredToFreeze() + 60, victim.getTicksFrozen() + 6));
			}
			if (t % 20 == 0) {
				victim.hurt(level.damageSources().freeze(), 1);
			}
		}
	}

	/** Something as tall as a chest between them and the wind, no more than two steps away. */
	private static boolean sheltered(Level level, LivingEntity one, Vec3 way) {
		for (double d = 0.6; d < 2.7; d += 0.5) {
			BlockPos at = BlockPos.containing(one.position().subtract(way.scale(d)).add(0, 1.1, 0));
			if (!level.getBlockState(at).getCollisionShape(level, at).isEmpty()) {
				return true;
			}
		}
		return false;
	}
}
