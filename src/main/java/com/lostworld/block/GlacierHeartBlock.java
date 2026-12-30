package com.lostworld.block;

import com.lostworld.world.Fate;
import com.lostworld.world.FateNote;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The fire the city carried up from the deep. It keeps the valley warm and the ice above it whole, until somebody decides otherwise. */
public class GlacierHeartBlock extends Block {
	/** 0 undecided, 1 the ice stays, 2 it melts. */
	public static final IntegerProperty FATE = IntegerProperty.create("fate", 0, 2);
	private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 16, 14);

	public GlacierHeartBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FATE, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FATE);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer one) {
			if (state.getValue(FATE) != 0) {
				one.displayClientMessage(Component.translatable("gui.lostworld.fate.done." + state.getValue(FATE)), true);
			} else if (!Fate.known(one, pos)) {
				one.displayClientMessage(Component.translatable("gui.lostworld.fate.lost"), true);
			} else {
				ServerPlayNetworking.send(one, new FateNote(pos, false));
			}
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		boolean cold = state.getValue(FATE) == 1;
		for (int i = 0; i < 3; i++) {
			level.addParticle(cold ? ParticleTypes.SNOWFLAKE : i == 0 ? ParticleTypes.LAVA : ParticleTypes.SMALL_FLAME, pos.getX() + random.nextDouble(), pos.getY() + 0.3 + random.nextDouble(), pos.getZ() + random.nextDouble(), (random.nextDouble() - 0.5) * 0.08, 0.05, (random.nextDouble() - 0.5) * 0.08);
		}
		if (random.nextInt(20) == 0) {
			level.playLocalSound(pos, SoundEvents.WARDEN_HEARTBEAT, SoundSource.BLOCKS, 1.6F, cold ? 0.5F : 0.8F, false);
		}
	}
}
