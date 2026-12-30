package com.lostworld.block;

import com.lostworld.Glacier;
import com.lostworld.item.PageNote;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Writing of the builders, readable by now. */
public class TabletBlock extends Block {
	public static final IntegerProperty TEXT = IntegerProperty.create("text", 0, 7);
	/** The tablet that tells in which order the fires were lit. */
	public static final int FIRES = 3;
	private static final int FIRST_PAGE = 11;

	public TabletBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(TEXT, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(TEXT);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer reader) {
			int text = state.getValue(TEXT);
			ServerPlayNetworking.send(reader, new PageNote(FIRST_PAGE + text, text == FIRES ? order(level, pos) : Component.empty()));
			reader.playNotifySound(SoundEvents.BOOK_PAGE_TURN, reader.getSoundSource(), 1, 0.7F);
		}
		return InteractionResult.SUCCESS;
	}

	private static Component order(Level level, BlockPos pos) {
		int[] signs = new int[4];
		for (BlockPos other : BlockPos.betweenClosed(pos.offset(-12, -2, -12), pos.offset(12, 2, 12))) {
			BlockState there = level.getBlockState(other);
			if (there.is(Glacier.BRAZIER) && there.getValue(GlacierBrazierBlock.TURN) < 4) {
				signs[there.getValue(GlacierBrazierBlock.TURN)] = there.getValue(SignReliefBlock.SIGN);
			}
		}
		MutableComponent all = Component.empty();
		for (int i = 0; i < 4; i++) {
			all.append(i > 0 ? "\n" : "").append(Component.translatable("gui.lostworld.riddle.turn." + i, Component.translatable("gui.lostworld.riddle." + signs[i])));
		}
		return all;
	}
}
