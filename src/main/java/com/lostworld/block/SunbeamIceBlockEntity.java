package com.lostworld.block;

import com.lostworld.LostWorld;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Carries no data; it only gives the client something to hang the sunbeam on. */
public class SunbeamIceBlockEntity extends BlockEntity {
	public SunbeamIceBlockEntity(BlockPos pos, BlockState state) {
		super(LostWorld.SUNBEAM_ICE_ENTITY, pos, state);
	}
}
