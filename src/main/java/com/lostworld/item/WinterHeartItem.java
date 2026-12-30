package com.lostworld.item;

import java.util.List;

import com.lostworld.entity.Boss;
import com.lostworld.entity.Dinosaur;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

/** Given to those who let the ice be. One breath of it stops everything around and bridges water. */
public class WinterHeartItem extends Item {
	public WinterHeartItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level instanceof ServerLevel server) {
			for (LivingEntity one : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(9, 4, 9), one -> one != player && !(one instanceof Player) && !(one instanceof TamableAnimal pet && pet.isTame())
				&& !(one instanceof Dinosaur dino && dino.ownerId() != null))) {
				boolean lord = one instanceof Boss;
				one.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, lord ? 60 : 140, lord ? 1 : 6));
				one.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 140, 1));
				one.setTicksFrozen(one.getTicksRequiredToFreeze() + 140);
				server.sendParticles(ParticleTypes.SNOWFLAKE, one.getX(), one.getY() + one.getBbHeight() * 0.5, one.getZ(), 24, one.getBbWidth() * 0.5, one.getBbHeight() * 0.3, one.getBbWidth() * 0.5, 0.02);
			}
			for (BlockPos pos : BlockPos.betweenClosed(player.blockPosition().offset(-7, -2, -7), player.blockPosition().offset(7, 0, 7))) {
				if (pos.distSqr(player.blockPosition()) < 50 && level.getBlockState(pos).is(Blocks.WATER) && level.getFluidState(pos).isSource() && level.getBlockState(pos.above()).isAir() && level.mayInteract(player, pos)) {
					level.setBlockAndUpdate(pos, Blocks.FROSTED_ICE.defaultBlockState());
					level.scheduleTick(pos, Blocks.FROSTED_ICE, 160 + level.random.nextInt(120));
				} else if (level.getFluidState(pos).is(FluidTags.LAVA) && level.getFluidState(pos).isSource() && level.getBlockState(pos.above()).isAir() && pos.distSqr(player.blockPosition()) < 20 && level.mayInteract(player, pos)) {
					level.setBlockAndUpdate(pos, com.lostworld.LostWorld.COOLING_LAVA.defaultBlockState());
				}
			}
			for (int i = 0; i < 60; i++) {
				double a = i * Math.PI / 30;
				server.sendParticles(ParticleTypes.SNOWFLAKE, player.getX(), player.getY() + 0.6, player.getZ(), 0, Math.cos(a), 0.05, Math.sin(a), 0.6);
			}
			player.clearFire();
			level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 1.5F, 0.6F);
			player.getCooldowns().addCooldown(this, 500);
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	@Override
	public boolean isFoil(ItemStack stack) {
		return true;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable("item.lostworld.winter_heart.about").withStyle(ChatFormatting.GRAY));
	}
}
