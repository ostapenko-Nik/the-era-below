package com.lostworld.block;

import com.lostworld.LostWorld;
import com.lostworld.entity.Dinosaur;
import com.lostworld.entity.MossMatriarch;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Hatches in three stages on something hot while a player is near; the young animal takes that player for its parent. */
public class DinoEggBlock extends Block {
	public static final IntegerProperty HATCH = BlockStateProperties.HATCH;
	private static final MapCodec<DinoEggBlock> CODEC = simpleCodec(DinoEggBlock::new);
	private static final VoxelShape SHAPE = box(2, 0, 2, 14, 16, 14);

	public DinoEggBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(HATCH, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(HATCH);
	}

	private static boolean hot(BlockState state) {
		return state.is(LostWorld.STEAM_VENT) || state.is(LostWorld.FIRE_VENT) || state.is(LostWorld.AMBERITE_BLOCK) || state.is(Blocks.MAGMA_BLOCK) || state.is(Blocks.LAVA)
			|| state.is(BlockTags.CAMPFIRES) && state.getValue(BlockStateProperties.LIT);
	}

	/** Heat from below or from any side. */
	private static boolean warm(BlockGetter level, BlockPos pos) {
		for (Direction side : Direction.values()) {
			if (side != Direction.UP && hot(level.getBlockState(pos.relative(side)))) {
				return true;
			}
		}
		return false;
	}

	@Override
	protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		Player parent = level.getNearestPlayer(pos.getX(), pos.getY(), pos.getZ(), 32, false);
		if (parent == null || !warm(level, pos)) {
			return;
		}
		int stage = state.getValue(HATCH);
		if (stage < 2) {
			level.setBlockAndUpdate(pos, state.setValue(HATCH, stage + 1));
			level.playSound(null, pos, SoundEvents.SNIFFER_EGG_CRACK, SoundSource.BLOCKS, 1, 0.8F + random.nextFloat() * 0.2F);
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5, 8, 0.4, 0.4, 0.4, 0);
			return;
		}
		level.playSound(null, pos, SoundEvents.SNIFFER_EGG_HATCH, SoundSource.BLOCKS, 1.2F, 0.9F);
		level.destroyBlock(pos, false);
		Dinosaur.hatch(level, pos, parent);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (random.nextInt(3) == 0 && warm(level, pos)) {
			level.addParticle(ParticleTypes.SMALL_FLAME, pos.getX() + random.nextDouble(), pos.getY() + 0.1 + random.nextDouble() * 0.6, pos.getZ() + random.nextDouble(), 0, 0.01, 0);
		}
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (!level.isClientSide) {
			MossMatriarch.avenge(level, pos.getCenter(), player);
			Dinosaur.alarm(level, pos, player);
		}
		return super.playerWillDestroy(level, pos, state, player);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}
}
