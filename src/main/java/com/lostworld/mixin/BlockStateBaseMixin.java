package com.lostworld.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.lostworld.LostWorld;
import com.lostworld.entity.Dinosaur;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Dinosaurs push through leaves and soft trunks instead of getting caught in them. Everybody else still collides. */
@Mixin(BlockBehaviour.BlockStateBase.class)
abstract class BlockStateBaseMixin {
	@Inject(method = "getCollisionShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/shapes/CollisionContext;)Lnet/minecraft/world/phys/shapes/VoxelShape;",
		at = @At("HEAD"), cancellable = true, require = 0)
	private void lostworld$foliage(BlockGetter level, BlockPos pos, CollisionContext context, CallbackInfoReturnable<VoxelShape> info) {
		if (context instanceof EntityCollisionContext owner && owner.getEntity() instanceof Dinosaur dino) {
			BlockBehaviour.BlockStateBase state = (BlockBehaviour.BlockStateBase) (Object) this;
			// One that hangs on a hard trunk gets past it after a while; what it stands on still carries it.
			if (state.is(LostWorld.FOLIAGE) || dino.squeezing() && pos.getY() + 0.4 > dino.getY() && state.is(BlockTags.LOGS)) {
				info.setReturnValue(Shapes.empty());
			}
		}
	}
}
