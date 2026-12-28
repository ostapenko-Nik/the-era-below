package com.lostworld.block;

import com.lostworld.LostWorld;
import com.lostworld.entity.Dinosaur;
import com.lostworld.world.SeaGate;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HalfTransparentBlock;
import net.minecraft.world.level.block.Portal;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Water that has made up its mind: carries everything along, down into the hushed sea or back up. Its end is a passage. */
public class UndertowBlock extends HalfTransparentBlock implements Portal {
	public static final BooleanProperty UP = BlockStateProperties.UP;
	private static final MapCodec<UndertowBlock> CODEC = simpleCodec(UndertowBlock::new);

	public UndertowBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(UP, true));
	}

	@Override
	protected MapCodec<? extends HalfTransparentBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(UP);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return Shapes.empty();
	}

	@Override
	protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
		if (entity.isPassenger() || entity.isSpectator()) {
			return;
		}
		boolean up = state.getValue(UP);
		if (!up) {
			whirl(level, pos, entity);
			return;
		}
		Vec3 v = entity.getDeltaMovement();
		// The block is entered many times a tick; what it does must not add up.
		entity.setDeltaMovement(v.x * 0.96, Math.min(Math.max(v.y, 0.1) + 0.05, 0.85), v.z * 0.96);
		entity.resetFallDistance();
		// The feet of a tall one never reach the last block, its head is against the end by then.
		if (!level.getBlockState(pos.above(4)).is(this) && entity.canUsePortal(false)) {
			entity.setAsInsidePortal(this, pos);
		}
	}

	/** Round and round and down to the eye. */
	private static void whirl(Level level, BlockPos pos, Entity entity) {
		if (shuns(entity)) {
			climbOut(level, pos, entity);
			return;
		}
		Vec3 eye = MaelstromBlockEntity.near(level, pos);
		Vec3 v = entity.getDeltaMovement();
		double x = v.x * 0.96;
		double z = v.z * 0.96;
		if (eye != null) {
			double dx = eye.x - entity.getX();
			double dz = eye.z - entity.getZ();
			double r = Math.max(0.3, Math.hypot(dx, dz));
			double pull = Math.min(0.13, r * 0.06);
			double turn = Math.min(0.3, r * 0.09);
			x += ((dx * pull - dz * turn) / r - x) * 0.12;
			z += ((dz * pull + dx * turn) / r - z) * 0.12;
		}
		entity.setDeltaMovement(x, Math.max(v.y - 0.01, -0.34), z);
		entity.resetFallDistance();
	}

	/** Wild beasts and fish know better than to go down there. */
	static boolean shuns(Entity entity) {
		return entity instanceof Mob mob && !mob.isVehicle() && !mob.isLeashed() && !(mob instanceof Dinosaur beast && beast.ownerId() != null) && !(mob instanceof OwnableEntity pet && pet.getOwnerUUID() != null);
	}

	static void climbOut(Level level, BlockPos pos, Entity entity) {
		Vec3 eye = MaelstromBlockEntity.near(level, pos);
		Vec3 away = eye == null ? Vec3.ZERO : new Vec3(entity.getX() - eye.x, 0, entity.getZ() - eye.z).normalize().scale(0.22);
		entity.setDeltaMovement(away.x, 0.3, away.z);
		entity.resetFallDistance();
	}

	@Override
	public DimensionTransition getPortalDestination(ServerLevel level, Entity entity, BlockPos pos) {
		return passage(level, entity);
	}

	static DimensionTransition passage(ServerLevel level, Entity entity) {
		ServerLevel to = level.getServer().getLevel(level.dimension() == Level.OVERWORLD ? LostWorld.SEA_LEVEL : Level.OVERWORLD);
		Vec3 exit = to == null ? null : SeaGate.exit(level, to, entity.position());
		return exit == null ? null : new DimensionTransition(to, exit.add(0, 0.1, 0), Vec3.ZERO, entity.getYRot(), entity.getXRot(), DimensionTransition.PLACE_PORTAL_TICKET.then(one -> {
			one.level().playSound(null, one.blockPosition(), SoundEvents.CONDUIT_ACTIVATE, SoundSource.PLAYERS, 1.2F, 0.7F);
		}));
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		boolean up = state.getValue(UP);
		if (random.nextInt(up ? 4 : 30) == 0) {
			level.addParticle(up || random.nextInt(4) > 0 ? ParticleTypes.SPLASH : ParticleTypes.CLOUD, pos.getX() + random.nextDouble(), pos.getY() + random.nextDouble(), pos.getZ() + random.nextDouble(), 0, up ? 0.3 : -0.05, 0);
			if (random.nextInt(up ? 90 : 60) == 0) {
				level.playLocalSound(pos, up ? SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT : SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_AMBIENT, SoundSource.BLOCKS, 1.2F, 0.7F, false);
			}
		}
	}
}
