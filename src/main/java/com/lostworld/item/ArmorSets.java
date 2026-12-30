package com.lostworld.item;

import java.util.List;
import java.util.Map;

import com.lostworld.LostWorld;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;

/** Ways to dress for the depths. Each is worth wearing whole: what makes it special needs all four pieces. */
public enum ArmorSets {
	/** Beasts notice its wearer late, and steps make no sound. */
	SHADOW("shadow", 2, 6, 5, 2, 1, 0),
	/** The animal under its wearer runs faster and hits harder, and trust grows twice as fast. */
	RIDER("rider", 3, 7, 6, 3, 2, 0.05F),
	/** Walks on lava and does not burn. */
	FIREWALKER("firewalker", 3, 8, 6, 3, 3, 0.1F),
	/** Each piece carries a quarter of the weight of the Abyss, and the helmet sees through its dark. */
	SHELLGUARD("shellguard", 3, 8, 6, 3, 2, 0.1F),
	/** Climbs any wall it leans against, like the millipede it is made of. */
	CHITIN("chitin", 3, 8, 6, 3, 2.5F, 0.15F);

	private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
	public final String id;
	public final Item[] items = new Item[4];

	ArmorSets(String id, int head, int chest, int legs, int feet, float toughness, float steady) {
		this.id = id;
		ArmorItem.Type[] types = {ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS};
		Holder<ArmorMaterial> material = Registry.registerForHolder(BuiltInRegistries.ARMOR_MATERIAL, LostWorld.id(id), new ArmorMaterial(
			Map.of(types[0], head, types[1], chest, types[2], legs, types[3], feet, ArmorItem.Type.BODY, chest), 15, SoundEvents.ARMOR_EQUIP_LEATHER,
			() -> Ingredient.of(LostWorld.DINO_HIDE), List.of(new ArmorMaterial.Layer(LostWorld.id(id))), toughness, steady));
		for (int i = 0; i < 4; i++) {
			Item.Properties properties = new Item.Properties().durability(types[i].getDurability(id.equals("firewalker") || id.equals("shellguard") || id.equals("chitin") ? 36 : 28));
			items[i] = Registry.register(BuiltInRegistries.ITEM, LostWorld.id(id + "_" + types[i].getName()), new ArmorItem(material, types[i], id.equals("firewalker") ? properties.fireResistant() : properties));
		}
	}

	public boolean worn(LivingEntity one) {
		return pieces(one) == 4;
	}

	/** How many parts of the set somebody wears. */
	public int pieces(LivingEntity one) {
		int count = 0;
		for (int i = 0; i < 4; i++) {
			count += one.getItemBySlot(SLOTS[i]).is(items[i]) ? 1 : 0;
		}
		return count;
	}
}
