package com.lostworld.item;

import com.lostworld.LostWorld;

import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/** The Abyss Cleaver together with what its next level asks for. Enchantments and wear stay. */
public class CleaverUpgradeRecipe extends CustomRecipe {
	public CleaverUpgradeRecipe(CraftingBookCategory category) {
		super(category);
	}

	private static ItemStack forge(CraftingInput input) {
		ItemStack sword = ItemStack.EMPTY;
		ItemStack other = ItemStack.EMPTY;
		for (ItemStack stack : input.items()) {
			if (stack.isEmpty()) {
				continue;
			}
			if (stack.is(LostWorld.ABYSS_CLEAVER) && sword.isEmpty()) {
				sword = stack;
			} else if (other.isEmpty()) {
				other = stack;
			} else {
				return ItemStack.EMPTY;
			}
		}
		int level = AbyssCleaverItem.level(sword);
		return !sword.isEmpty() && level < AbyssCleaverItem.MOST && other.is(AbyssCleaverItem.price(level)) ? AbyssCleaverItem.forged(sword, level + 1) : ItemStack.EMPTY;
	}

	@Override
	public boolean matches(CraftingInput input, Level level) {
		return !forge(input).isEmpty();
	}

	@Override
	public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
		return forge(input);
	}

	@Override
	public boolean canCraftInDimensions(int width, int height) {
		return width * height >= 2;
	}

	@Override
	public RecipeSerializer<?> getSerializer() {
		return LostWorld.CLEAVER_UPGRADE;
	}
}
