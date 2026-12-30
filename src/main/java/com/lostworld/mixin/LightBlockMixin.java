package com.lostworld.mixin;

import com.lostworld.LostWorld;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;

import org.spongepowered.asm.mixin.Mixin;

/** The caverns are lit by unseen lights in mid-air. Running water has to wash them away there instead of spreading over them like over a floor. */
@Mixin(LightBlock.class)
abstract class LightBlockMixin implements SimpleWaterloggedBlock {
	private static boolean lostworld$ours(BlockGetter level, BlockPos pos) {
		return level instanceof LevelReader reader && reader.getBiome(pos).unwrapKey().map(key -> key.location().getNamespace().equals(LostWorld.ID)).orElse(false);
	}

	@Override
	public boolean canPlaceLiquid(Player player, BlockGetter level, BlockPos pos, BlockState state, Fluid fluid) {
		return SimpleWaterloggedBlock.super.canPlaceLiquid(player, level, pos, state, fluid) || lostworld$ours(level, pos);
	}

	@Override
	public boolean placeLiquid(LevelAccessor level, BlockPos pos, BlockState state, FluidState fluid) {
		if (fluid.isSource() || !lostworld$ours(level, pos)) {
			return SimpleWaterloggedBlock.super.placeLiquid(level, pos, state, fluid);
		}
		return level.setBlock(pos, fluid.createLegacyBlock(), 3);
	}
}
