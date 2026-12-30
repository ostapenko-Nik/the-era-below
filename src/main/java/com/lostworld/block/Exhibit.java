package com.lostworld.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** What a trophy, a skeleton stand or a display case shows. */
public class Exhibit extends BlockEntity {
	public ResourceLocation species;
	/** Bones mounted so far, one bit each: skull, spine, ribs, limbs, tail. */
	public int bones;
	/** Eighths of a turn. */
	public int turn;
	/** 0 small, 1 half as large as life, 2 full size. */
	public int size = 1;
	public ItemStack item = ItemStack.EMPTY;
	/** When it was last heard, on the client. */
	public long voice = -1000;

	public Exhibit(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
	}

	public void changed() {
		setChanged();
		if (level != null) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		if (species != null) {
			tag.putString("Species", species.toString());
		}
		tag.putInt("Bones", bones);
		tag.putInt("Turn", turn);
		tag.putInt("Size", size);
		if (!item.isEmpty()) {
			tag.put("Item", item.save(registries));
		}
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		species = tag.contains("Species") ? ResourceLocation.tryParse(tag.getString("Species")) : null;
		bones = tag.getInt("Bones");
		turn = tag.getInt("Turn");
		size = tag.contains("Size") ? tag.getInt("Size") : 1;
		item = tag.contains("Item") ? ItemStack.parseOptional(registries, tag.getCompound("Item")) : ItemStack.EMPTY;
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveCustomOnly(registries);
	}

	@Override
	public ClientboundBlockEntityDataPacket getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}
}
