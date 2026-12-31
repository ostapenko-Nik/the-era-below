package com.lostworld.item;

import com.lostworld.Expedition;
import com.lostworld.entity.Bathyscaphe;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Set down on water or on land; what the hull has suffered stays with it. */
public class BathyscapheItem extends Item {
	public BathyscapheItem(Properties properties) {
		super(properties);
	}

	protected Bathyscaphe craft(Level level) {
		return new Bathyscaphe(Expedition.BATHYSCAPHE, level);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		BlockHitResult hit = getPlayerPOVHitResult(level, player, player.isUnderWater() ? ClipContext.Fluid.NONE : ClipContext.Fluid.ANY);
		if (hit.getType() != HitResult.Type.BLOCK) {
			return InteractionResultHolder.pass(stack);
		}
		if (stack.getDamageValue() > stack.getMaxDamage() - 30) {
			if (!level.isClientSide) {
				player.displayClientMessage(Component.translatable("gui.lostworld.bathyscaphe.broken"), true);
			}
			return InteractionResultHolder.fail(stack);
		}
		Bathyscaphe craft = craft(level);
		craft.moveTo(hit.getLocation().x, hit.getLocation().y + 0.05, hit.getLocation().z, player.getYRot(), 0);
		if (!level.noCollision(craft, craft.getBoundingBox())) {
			if (!level.isClientSide) {
				player.displayClientMessage(Component.translatable("gui.lostworld.bathyscaphe.room"), true);
			}
			return InteractionResultHolder.fail(stack);
		}
		if (!level.isClientSide) {
			craft.damage(stack.getDamageValue());
			if (stack.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME)) {
				craft.setCustomName(stack.getHoverName());
			}
			level.addFreshEntity(craft);
			stack.consume(1, player);
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	@Override
	public boolean isValidRepairItem(ItemStack stack, ItemStack with) {
		return with.is(Items.IRON_INGOT);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, java.util.List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable(getDescriptionId() + ".about").withStyle(net.minecraft.ChatFormatting.GRAY));
	}
}
