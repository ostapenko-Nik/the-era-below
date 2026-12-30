package com.lostworld.item;

import java.util.List;

import com.lostworld.LostWorld;
import com.lostworld.entity.Dinosaur;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Given to those who let the valley see the sky. Warms friends and opens ice. */
public class LivingEmberItem extends Item {
	public LivingEmberItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level instanceof ServerLevel server) {
			for (LivingEntity one : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(10, 5, 10), one -> one instanceof Player || one instanceof Dinosaur dino && dino.ownerId() != null)) {
				one.heal(6);
				one.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 160, 1));
				one.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 900));
				one.setTicksFrozen(0);
				server.sendParticles(ParticleTypes.FLAME, one.getX(), one.getY() + one.getBbHeight() * 0.5, one.getZ(), 16, one.getBbWidth() * 0.5, one.getBbHeight() * 0.3, one.getBbWidth() * 0.5, 0.02);
			}
			for (BlockPos pos : BlockPos.betweenClosed(player.blockPosition().offset(-4, -1, -4), player.blockPosition().offset(4, 4, 4))) {
				BlockState state = level.getBlockState(pos);
				if (pos.distSqr(player.blockPosition()) < 22 && pos.getY() >= player.getBlockY() && level.mayInteract(player, pos) && (state.is(LostWorld.CLEAR_ICE) || state.is(Blocks.PACKED_ICE) || state.is(LostWorld.ANCIENT_ICE) || state.is(Blocks.ICE)
					|| state.is(Blocks.SNOW) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.POWDER_SNOW))) {
					level.removeBlock(pos, false);
					server.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 2, 0.3, 0.3, 0.3, 0.01);
				}
			}
			level.playSound(null, player.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.2F, 0.6F);
			player.getCooldowns().addCooldown(this, 600);
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	@Override
	public boolean isFoil(ItemStack stack) {
		return true;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable("item.lostworld.living_ember.about").withStyle(ChatFormatting.GRAY));
	}
}
