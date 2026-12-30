package com.lostworld.item;

import java.util.List;

import com.lostworld.Glacier;
import com.lostworld.LostWorld;
import com.lostworld.world.Fate;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Held against a wall of ice in a cavern or on the glacier above it, it opens the way to the temple. It is not used up. */
public class GlacierKeyItem extends Item {
	public GlacierKeyItem(Properties properties) {
		super(properties);
	}

	private static boolean ice(BlockState state) {
		return state.is(LostWorld.ANCIENT_ICE) || state.is(LostWorld.SUNLIT_ICE) || state.is(LostWorld.CLEAR_ICE) || state.is(LostWorld.SUNBEAM_ICE) || state.is(Blocks.PACKED_ICE) || state.is(Blocks.BLUE_ICE) || state.is(Blocks.ICE);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Level level = context.getLevel();
		Player player = context.getPlayer();
		Direction face = context.getClickedFace();
		if (player == null || level.dimension() != Level.OVERWORLD || !ice(level.getBlockState(context.getClickedPos())) && !level.getBlockState(context.getClickedPos()).is(Glacier.GATE)) {
			return InteractionResult.PASS;
		}
		if (!(level instanceof ServerLevel server)) {
			return InteractionResult.SUCCESS;
		}
		if (face.getAxis().isVertical()) {
			player.displayClientMessage(Component.translatable("gui.lostworld.key.wall"), true);
			return InteractionResult.CONSUME;
		}
		// The gate stands on the ground in front of the wall.
		BlockPos foot = context.getClickedPos();
		for (int i = 0; i < 3 && level.getBlockState(foot.below().relative(face)).getCollisionShape(level, foot.below().relative(face)).isEmpty() && ice(level.getBlockState(foot.below())); i++) {
			foot = foot.below();
		}
		Direction along = face.getClockWise();
		// Somewhere within reach there has to be a piece of wall that is large enough.
		for (int shift : new int[] {0, 1, -1}) {
			BlockPos middle = foot.relative(along, shift);
			boolean whole = true;
			for (int a = -1; a <= 1; a++) {
				for (int h = 0; h < 4; h++) {
					whole &= ice(level.getBlockState(middle.relative(along, a).above(h)));
				}
			}
			if (!whole) {
				continue;
			}
			if (!Fate.open(server, middle, face)) {
				player.displayClientMessage(Component.translatable("gui.lostworld.key.nowhere"), true);
				return InteractionResult.CONSUME;
			}
			for (int a = -1; a <= 1; a++) {
				for (int h = 0; h < 4; h++) {
					BlockPos pos = middle.relative(along, a).above(h);
					level.setBlock(pos, Glacier.GATE.defaultBlockState(), Block.UPDATE_ALL);
					server.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 4, 0.4, 0.4, 0.4, 0.04);
				}
			}
			level.playSound(null, middle, SoundEvents.END_PORTAL_SPAWN, SoundSource.BLOCKS, 1, 1.5F);
			player.getCooldowns().addCooldown(this, 40);
			return InteractionResult.CONSUME;
		}
		player.displayClientMessage(Component.translatable("gui.lostworld.key.wall"), true);
		return InteractionResult.CONSUME;
	}

	@Override
	public boolean isFoil(ItemStack stack) {
		return true;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable("item.lostworld.glacier_key.about").withStyle(ChatFormatting.GRAY));
	}
}
