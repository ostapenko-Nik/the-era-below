package com.lostworld.item;

import com.lostworld.Expedition;
import com.lostworld.block.CablePylonBlock;
import com.lostworld.world.CableWays;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;

/** Used on one pylon and then on another: a cable way with its cabin. */
public class CableSpoolItem extends Item {
	private static final String PYLON = "Pylon";
	private static final String WORLD = "World";

	public CableSpoolItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		BlockState state = context.getLevel().getBlockState(context.getClickedPos());
		if (!state.is(Expedition.PYLON)) {
			return InteractionResult.PASS;
		}
		if (!(context.getLevel() instanceof ServerLevel level) || context.getPlayer() == null) {
			return InteractionResult.SUCCESS;
		}
		Player player = context.getPlayer();
		ItemStack stack = context.getItemInHand();
		BlockPos foot = CablePylonBlock.foot(context.getClickedPos(), state);
		String here = level.dimension().location().toString();
		CompoundTag data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
		if (!data.contains(PYLON) || !here.equals(data.getString(WORLD)) || data.getLong(PYLON) == foot.asLong()) {
			data.putLong(PYLON, foot.asLong());
			data.putString(WORLD, here);
			CustomData.set(DataComponents.CUSTOM_DATA, stack, data);
			player.displayClientMessage(Component.translatable("gui.lostworld.cable.first"), true);
			level.playSound(null, foot, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1, 1);
			return InteractionResult.SUCCESS;
		}
		Component trouble = CableWays.join(level, BlockPos.of(data.getLong(PYLON)), foot);
		if (trouble != null) {
			player.displayClientMessage(trouble, true);
			stack.remove(DataComponents.CUSTOM_DATA);
			return InteractionResult.CONSUME;
		}
		stack.remove(DataComponents.CUSTOM_DATA);
		stack.consume(1, player);
		player.displayClientMessage(Component.translatable("gui.lostworld.cable.done"), true);
		level.playSound(null, foot, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.7F, 1.4F);
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, java.util.List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable(getDescriptionId() + ".about").withStyle(net.minecraft.ChatFormatting.GRAY));
	}
}
