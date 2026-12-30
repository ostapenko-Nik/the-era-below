package com.lostworld.block;

import com.lostworld.Homestead;
import com.lostworld.entity.Dinosaur;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public class TroughEntity extends BaseContainerBlockEntity {
	private NonNullList<ItemStack> items = NonNullList.withSize(9, ItemStack.EMPTY);

	public TroughEntity(BlockPos pos, BlockState state) {
		super(Homestead.TROUGH_ENTITY, pos, state);
	}

	static void tick(Level level, BlockPos pos, BlockState state, TroughEntity trough) {
		if ((level.getGameTime() + pos.asLong()) % 60 != 0) {
			return;
		}
		boolean filled = !trough.isEmpty();
		if (state.getValue(TroughBlock.FILLED) != filled) {
			level.setBlockAndUpdate(pos, state.setValue(TroughBlock.FILLED, filled));
		}
		if (!filled) {
			return;
		}
		for (Dinosaur dino : level.getEntitiesOfClass(Dinosaur.class, new AABB(pos).inflate(16, 8, 16), one -> one.isAlive() && one.bond().hungry())) {
			for (ItemStack stack : trough.items) {
				if (!stack.isEmpty() && dino.eats(stack)) {
					stack.shrink(1);
					dino.bond().feed();
					trough.setChanged();
					break;
				}
			}
		}
	}

	@Override
	protected Component getDefaultName() {
		return Component.translatable("block.lostworld.trough");
	}

	@Override
	protected NonNullList<ItemStack> getItems() {
		return items;
	}

	@Override
	protected void setItems(NonNullList<ItemStack> items) {
		this.items = items;
	}

	@Override
	protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
		return new ChestMenu(MenuType.GENERIC_9x1, id, inventory, this, 1);
	}

	@Override
	public int getContainerSize() {
		return items.size();
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		ContainerHelper.saveAllItems(tag, items, registries);
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		items = NonNullList.withSize(getContainerSize(), ItemStack.EMPTY);
		ContainerHelper.loadAllItems(tag, items, registries);
	}
}
