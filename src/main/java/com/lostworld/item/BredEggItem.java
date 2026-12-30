package com.lostworld.item;

import java.util.List;

import com.lostworld.Homestead;
import com.lostworld.entity.Genes;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** An egg taken from a nest. It can be carried, given away and laid into another nest. */
public class BredEggItem extends Item {
	public BredEggItem(Properties properties) {
		super(properties);
	}

	public static ItemStack of(Clutch clutch) {
		ItemStack stack = new ItemStack(Homestead.BRED_EGG);
		stack.set(Homestead.CLUTCH, clutch);
		return stack;
	}

	@Override
	public Component getName(ItemStack stack) {
		Clutch clutch = stack.get(Homestead.CLUTCH);
		return clutch == null ? super.getName(stack) : Component.translatable(getDescriptionId() + ".of", clutch.type().getDescription());
	}

	@Override
	public boolean isFoil(ItemStack stack) {
		Clutch clutch = stack.get(Homestead.CLUTCH);
		return clutch != null && clutch.read().mutation() != Genes.Mutation.NONE;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		Clutch clutch = stack.get(Homestead.CLUTCH);
		if (clutch != null) {
			Genes genes = clutch.read();
			lines.add(Component.translatable("gui.lostworld.line.generation", genes.generation()).withStyle(ChatFormatting.GRAY));
			lines.add(Component.translatable("gui.lostworld.line.gifts", genes.vigor(), genes.might(), genes.pace(), genes.build()).withStyle(ChatFormatting.GRAY));
			if (genes.mutation() != Genes.Mutation.NONE) {
				lines.add(Component.translatable("gui.lostworld.line.mutation." + genes.mutation().id()).withStyle(ChatFormatting.LIGHT_PURPLE));
			}
		}
		lines.add(Component.translatable("item.lostworld.bred_egg.tip").withStyle(ChatFormatting.DARK_GRAY));
	}
}
