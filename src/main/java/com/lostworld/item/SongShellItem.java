package com.lostworld.item;

import java.util.List;

import com.lostworld.LostWorld;
import com.lostworld.Sounds;
import com.lostworld.entity.SeaHunter;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** The voice of the Leviathan in a shell: the deep lets everybody around breathe, and hunters forget what they were after. */
public class SongShellItem extends Item {
	public SongShellItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		player.getCooldowns().addCooldown(this, 600);
		if (level instanceof ServerLevel server) {
			for (Player one : server.getEntitiesOfClass(Player.class, player.getBoundingBox().inflate(24))) {
				one.addEffect(new MobEffectInstance(LostWorld.DEEP_CALM, 3600, 0, true, false, true));
				one.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 3600, 0, true, false, true));
				one.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 1200, 0, true, false, true));
			}
			for (Mob one : server.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(32), one -> one.getTarget() instanceof Player)) {
				one.setTarget(null);
			}
			for (SeaHunter one : server.getEntitiesOfClass(SeaHunter.class, player.getBoundingBox().inflate(40))) {
				one.soothe(600);
			}
			server.playSound(null, player.blockPosition(), Sounds.PLESIOSAUR_SONG, SoundSource.PLAYERS, 3, 0.5F);
			server.sendParticles(ParticleTypes.NOTE, player.getX(), player.getY() + 2, player.getZ(), 12, 1.5, 0.6, 1.5, 1);
			server.sendParticles(ParticleTypes.GLOW, player.getX(), player.getY() + 1, player.getZ(), 50, 4, 2, 4, 0.1);
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable(getDescriptionId() + ".about").withStyle(ChatFormatting.GRAY));
	}
}
