package com.lostworld.item;

import java.util.List;

import com.lostworld.LostWorld;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

/** Something that belongs to one kind of animal, such as a skull: the species is a component and part of the name. */
public class SpeciesItem extends Item {
	private static final ResourceLocation FIRST = LostWorld.id("tyrannosaur");

	public SpeciesItem(Properties properties) {
		super(properties);
	}

	public static ItemStack of(Item item, EntityType<?> type) {
		ItemStack stack = new ItemStack(item);
		stack.set(LostWorld.SPECIES, BuiltInRegistries.ENTITY_TYPE.getKey(type));
		return stack;
	}

	public static ResourceLocation species(ItemStack stack) {
		return stack.getOrDefault(LostWorld.SPECIES, FIRST);
	}

	private static Component name(Item item, ItemStack stack) {
		return stack.has(LostWorld.SPECIES) ? Component.translatable(item.getDescriptionId() + ".of", BuiltInRegistries.ENTITY_TYPE.get(species(stack)).getDescription()) : Component.translatable(item.getDescriptionId());
	}

	@Override
	public Component getName(ItemStack stack) {
		return name(this, stack);
	}

	/** The same for something that can be hung on a wall. */
	public static class Placed extends BlockItem {
		public Placed(Block block, Properties properties) {
			super(block, properties);
		}

		@Override
		public Component getName(ItemStack stack) {
			return name(this, stack);
		}

		@Override
		public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
			for (int i = 1; i < 3; i++) {
				lines.add(Component.translatable(getDescriptionId() + ".hint" + i).withStyle(ChatFormatting.GRAY));
			}
		}
	}
}
