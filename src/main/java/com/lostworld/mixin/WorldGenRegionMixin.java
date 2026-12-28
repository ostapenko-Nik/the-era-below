package com.lostworld.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.lostworld.world.CavernGuard;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.block.state.BlockState;

@Mixin(WorldGenRegion.class)
abstract class WorldGenRegionMixin implements CavernGuard.Region {
	/** Set while a decoration runs that has no business in the cavern. */
	@Unique
	private CavernGuard lostworld$guard;

	@Override
	public void lostworld$guard(CavernGuard guard) {
		lostworld$guard = guard;
	}

	@Override
	public CavernGuard lostworld$guard() {
		return lostworld$guard;
	}

	@Inject(method = "setBlock", at = @At("HEAD"), cancellable = true, require = 0)
	private void lostworld$keepOut(BlockPos pos, BlockState state, int flags, int depth, CallbackInfoReturnable<Boolean> info) {
		if (lostworld$guard != null && lostworld$guard.covers(pos)) {
			info.setReturnValue(false);
		}
	}
}
