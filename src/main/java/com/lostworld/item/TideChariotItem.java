package com.lostworld.item;

import com.lostworld.Deep;
import com.lostworld.entity.Bathyscaphe;
import com.lostworld.entity.TideChariot;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Set down like a bathyscaphe; leads make it move. */
public class TideChariotItem extends BathyscapheItem {
	public TideChariotItem(Properties properties) {
		super(properties);
	}

	@Override
	protected Bathyscaphe craft(Level level) {
		return new TideChariot(Deep.CHARIOT, level);
	}

	@Override
	public boolean isValidRepairItem(ItemStack stack, ItemStack with) {
		return with.is(Deep.ORICHALCUM_INGOT) || super.isValidRepairItem(stack, with);
	}
}
