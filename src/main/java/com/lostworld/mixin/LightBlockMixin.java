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
import net.minecraft.world.level.material.Fluids;

import org.spongepowered.asm.mixin.Mixin;

/** The caverns are lit by unseen lights in mid-air. Running water has to wash them away there instead of spreading over them like over a floor. */
@Mixin(LightBlock.class)
abstract class LightBlockMixin implements SimpleWaterloggedBlock {
	private static boolean lostworld$ours(BlockGetter level, BlockPos pos) {
		return level instanceof LevelReader reader && reader.getBiome(pos).unwrapKey().map(key -> key.location().getNamespace().equals(LostWorld.ID)).orElse(false);
	}

	@Override
	public boolean canPlaceLiquid(Player player, BlockGetter level, BlockPos pos, BlockState state, Fluid fluid) {
		return fluid == Fluids.WATER || lostworld$ours(level, pos);
	}

	@Override
	public boolean placeLiquid(LevelAccessor level, BlockPos pos, BlockState state, FluidState fluid) {
		if (fluid.isSource() || !lostworld$ours(level, pos)) {
			// What any other block does that water can stand in. Forge's Mixin breaks on a call to the method of the interface itself.
			if (state.getValue(LightBlock.WATERLOGGED) || fluid.getType() != Fluids.WATER) {
				return false;
			}
			if (!level.isClientSide()) {
				level.setBlock(pos, state.setValue(LightBlock.WATERLOGGED, true), 3);
				level.scheduleTick(pos, fluid.getType(), fluid.getType().getTickDelay(level));
			}
			return true;
		}
		return level.setBlock(pos, fluid.createLegacyBlock(), 3);
	}
}
