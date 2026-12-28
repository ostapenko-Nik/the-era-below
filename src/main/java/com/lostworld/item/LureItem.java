package com.lostworld.item;

import java.util.List;

import com.lostworld.LostWorld;
import com.lostworld.Sounds;
import com.lostworld.entity.Boss;
import com.lostworld.entity.Dinosaur;
import com.lostworld.entity.Harker;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/** A horn that learns the voice of one species and calls every wild one in earshot. */
public class LureItem extends Item {
	private static final double EARSHOT = 100;

	public LureItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
		if (!(target instanceof Dinosaur) || target instanceof Boss) {
			return InteractionResult.PASS;
		}
		if (!player.level().isClientSide) {
			// The stack handed in is a copy in creative mode.
			player.getItemInHand(hand).set(LostWorld.SPECIES, BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()));
			player.displayClientMessage(Component.translatable("item.lostworld.lure.tuned", target.getType().getDescription()), true);
		}
		return InteractionResult.sidedSuccess(player.level().isClientSide);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!stack.has(LostWorld.SPECIES)) {
			if (!level.isClientSide) {
				player.displayClientMessage(Component.translatable("item.lostworld.lure.blank"), true);
			}
			return InteractionResultHolder.fail(stack);
		}
		level.playSound(null, player.blockPosition(), Sounds.LURE, player.getSoundSource(), 5, 1);
		player.getCooldowns().addCooldown(this, 300);
		if (!level.isClientSide) {
			EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(SpeciesItem.species(stack));
			int heard = 0;
			for (Dinosaur one : level.getEntitiesOfClass(Dinosaur.class, new AABB(player.blockPosition()).inflate(EARSHOT, 50, EARSHOT), beast -> beast.getType() == type && beast.isAlive() && beast.ownerId() == null && !beast.frozen())) {
				one.call(player.position(), 700);
				heard++;
			}
			Harker.hear(level, player.position(), 40);
			player.displayClientMessage(heard == 0 ? Component.translatable("item.lostworld.lure.none") : Component.translatable("item.lostworld.lure.heard", type.getDescription(), heard), true);
			stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		lines.add((stack.has(LostWorld.SPECIES) ? Component.translatable("item.lostworld.lure.voice", BuiltInRegistries.ENTITY_TYPE.get(SpeciesItem.species(stack)).getDescription())
			: Component.translatable("item.lostworld.lure.blank")).withStyle(net.minecraft.ChatFormatting.GRAY));
	}
}
