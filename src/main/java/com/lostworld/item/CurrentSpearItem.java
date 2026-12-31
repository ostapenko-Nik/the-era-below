package com.lostworld.item;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Under water it pulls its owner forward like a dolphin, through whatever is in the way. */
public class CurrentSpearItem extends SwordItem {
	public CurrentSpearItem(Tier tier, Properties properties) {
		super(tier, properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.isPassenger() || !player.isInWater()) {
			return InteractionResultHolder.pass(stack);
		}
		Vec3 way = player.getLookAngle();
		player.setDeltaMovement(way.scale(1.7));
		player.startAutoSpinAttack(12, (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE), stack);
		player.getCooldowns().addCooldown(this, 45);
		if (level instanceof ServerLevel server) {
			stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
			server.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.PLAYERS, 1, 1.1F);
			server.sendParticles(ParticleTypes.BUBBLE, player.getX(), player.getY() + 0.5, player.getZ(), 30, 0.5, 0.5, 0.5, 0.2);
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable(getDescriptionId() + ".about").withStyle(ChatFormatting.GRAY));
	}
}
