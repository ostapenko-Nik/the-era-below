package com.lostworld.block;

import com.lostworld.Sounds;
import com.lostworld.entity.Dinosaur;
import com.lostworld.entity.Harker;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Two rows of teeth on a spring. Holds an animal long enough to run, or to win it over with food. */
public class BeastTrapBlock extends Block {
	/** Set and waiting. */
	public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
	private static final int HOLD = 300;
	private static final MapCodec<BeastTrapBlock> CODEC = simpleCodec(BeastTrapBlock::new);
	private static final VoxelShape SHAPE = box(0, 0, 0, 16, 3, 16);

	public BeastTrapBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(OPEN, true));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(OPEN);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP);
	}

	@Override
	protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
		if (level.isClientSide || !state.getValue(OPEN) || !(entity instanceof LivingEntity living) || !living.isAlive()) {
			return;
		}
		if (living instanceof Dinosaur beast) {
			if (!beast.snare(HOLD)) {
				return;
			}
		} else if (living instanceof Player player && (player.isCreative() || player.isCrouching())) {
			return;
		} else {
			living.hurt(level.damageSources().cactus(), 4);
			living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 4));
		}
		level.setBlockAndUpdate(pos, state.setValue(OPEN, false));
		level.playSound(null, pos, Sounds.TRAP, SoundSource.BLOCKS, 1.5F, 1);
		Harker.hear(level, pos.getCenter(), 24);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (state.getValue(OPEN)) {
			return InteractionResult.PASS;
		}
		if (!level.isClientSide) {
			level.setBlockAndUpdate(pos, state.setValue(OPEN, true));
			level.playSound(null, pos, SoundEvents.CROSSBOW_LOADING_END.value(), SoundSource.BLOCKS, 1, 0.7F);
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}
}
