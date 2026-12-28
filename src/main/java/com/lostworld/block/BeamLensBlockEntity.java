package com.lostworld.block;

import java.util.ArrayList;
import java.util.List;

import com.lostworld.LostWorld;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Follows its beam from mirror to mirror. Both sides do so for themselves, so nothing has to be sent. */
public class BeamLensBlockEntity extends BlockEntity {
	private static final int REACH = 24;
	private static final int BENDS = 12;

	public BeamLensBlockEntity(BlockPos pos, BlockState state) {
		super(LostWorld.BEAM_LENS_ENTITY, pos, state);
	}

	/** The lens, every mirror on the way, and the block that stops the beam. */
	public static List<BlockPos> trace(BlockGetter level, BlockPos from, Direction way) {
		List<BlockPos> corners = new ArrayList<>();
		corners.add(from);
		BlockPos.MutableBlockPos pos = from.mutable();
		for (int bend = 0; bend < BENDS; bend++) {
			boolean turned = false;
			for (int i = 0; i < REACH && !turned; i++) {
				pos.move(way);
				BlockState state = level.getBlockState(pos);
				if (state.is(LostWorld.BRONZE_MIRROR)) {
					corners.add(pos.immutable());
					way = MirrorBlock.reflect(state, way);
					turned = true;
				} else if (state.isSolidRender(level, pos)) {
					corners.add(pos.immutable());
					return corners;
				}
			}
			if (!turned) {
				corners.add(pos.immutable());
				return corners;
			}
		}
		return corners;
	}

	static void tick(Level level, BlockPos pos, BlockState state, BeamLensBlockEntity lens) {
		if (level.getGameTime() % 5 != 0 || !(level instanceof ServerLevel server)) {
			return;
		}
		BlockPos end = trace(level, pos, state.getValue(BeamLensBlock.FACING)).getLast();
		BlockState eye = level.getBlockState(end);
		if (eye.is(LostWorld.STONE_EYE) && !eye.getValue(StoneEyeBlock.LIT)) {
			level.setBlock(end, eye.setValue(StoneEyeBlock.LIT, true), 3);
			SealStoneBlock.open(server, end);
		}
	}
}
