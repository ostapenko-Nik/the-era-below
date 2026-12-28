package com.lostworld.item;

import com.lostworld.LostWorld;

import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;

/** Between diamond and netherite. */
public enum AmberiteTier implements Tier {
	INSTANCE;

	@Override
	public int getUses() {
		return 1800;
	}

	@Override
	public float getSpeed() {
		return 8.5F;
	}

	@Override
	public float getAttackDamageBonus() {
		return 3.5F;
	}

	@Override
	public TagKey<Block> getIncorrectBlocksForDrops() {
		return BlockTags.INCORRECT_FOR_DIAMOND_TOOL;
	}

	@Override
	public int getEnchantmentValue() {
		return 16;
	}

	@Override
	public Ingredient getRepairIngredient() {
		return Ingredient.of(LostWorld.AMBERITE_INGOT);
	}
}
