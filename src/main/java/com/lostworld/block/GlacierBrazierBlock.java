package com.lostworld.block;

import java.util.ArrayList;
import java.util.List;

import com.lostworld.Glacier;
import com.lostworld.Homestead;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A bowl of fire that a bare hand can wake. Four of them listen for the order they are lit in; the others just burn. */
public class GlacierBrazierBlock extends SignReliefBlock {
	public static final BooleanProperty LIT = BlockStateProperties.LIT;
	/** Its turn, from 0. 4: free. */
	public static final IntegerProperty TURN = IntegerProperty.create("turn", 0, 4);
	private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 14, 15);

	public GlacierBrazierBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(SIGN, 0).setValue(TURN, 4).setValue(LIT, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(SIGN, TURN, LIT);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	public static void quench(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (state.is(Glacier.BRAZIER) && state.getValue(LIT)) {
			level.setBlockAndUpdate(pos, state.setValue(LIT, false));
			level.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 16, 0.3, 0.3, 0.3, 0.03);
			level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1.4F, 0.7F);
		}
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (state.getValue(LIT)) {
			return InteractionResult.PASS;
		}
		if (!(level instanceof ServerLevel server)) {
			return InteractionResult.SUCCESS;
		}
		level.setBlockAndUpdate(pos, state.setValue(LIT, true));
		level.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 1.2F, 0.8F);
		server.sendParticles(ParticleTypes.FLAME, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 30, 0.25, 0.3, 0.25, 0.04);
		int turn = state.getValue(TURN);
		if (turn == 4) {
			return InteractionResult.SUCCESS;
		}
		List<BlockPos> burning = new ArrayList<>();
		for (BlockPos other : BlockPos.betweenClosed(pos.offset(-14, -1, -14), pos.offset(14, 1, 14))) {
			BlockState there = level.getBlockState(other);
			if (there.is(this) && there.getValue(TURN) < 4 && there.getValue(LIT)) {
				burning.add(other.immutable());
			}
		}
		if (burning.size() != turn + 1) {
			burning.forEach(one -> quench(server, one));
			level.playSound(null, pos, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.BLOCKS, 1.6F, 0.6F);
		} else if (turn == 3) {
			RimeSealBlock.open(server, pos, 16);
			for (ServerPlayer near : server.getEntitiesOfClass(ServerPlayer.class, new AABB(pos).inflate(24))) {
				Homestead.award(near, "temple", "done");
			}
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (state.getValue(LIT)) {
			for (int i = 0; i < 2; i++) {
				level.addParticle(random.nextInt(5) == 0 ? ParticleTypes.LAVA : ParticleTypes.FLAME, pos.getX() + 0.25 + random.nextDouble() * 0.5, pos.getY() + 0.9, pos.getZ() + 0.25 + random.nextDouble() * 0.5, 0, 0.04, 0);
			}
			level.addParticle(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 1.4, pos.getZ() + 0.5, 0, 0.05, 0);
			if (random.nextInt(12) == 0) {
				level.playLocalSound(pos, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 0.8F, 0.8F, false);
			}
		}
	}
}
