package com.lostworld.item;

import java.util.List;

import com.lostworld.entity.Pteranodon;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Hooks on to rock up to 36 blocks away and flings its owner there; also breaks a fall. A pteranodon it hits is hauled in instead. */
public class GrappleItem extends Item {
	private static final double RANGE = 36;

	public GrappleItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		Vec3 eye = player.getEyePosition();
		BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(player.getLookAngle().scale(RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		Pteranodon held = Pteranodon.heldBy(player);
		if (held != null) {
			held.letGo();
			player.getCooldowns().addCooldown(this, 10);
			return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
		}
		Vec3 end = hit.getType() == HitResult.Type.MISS ? eye.add(player.getLookAngle().scale(RANGE + 12)) : hit.getLocation();
		EntityHitResult caught = ProjectileUtil.getEntityHitResult(player, eye, end, player.getBoundingBox().expandTowards(end.subtract(eye)).inflate(2),
			one -> one instanceof Pteranodon flyer && flyer.canBeHooked(player), end.distanceToSqr(eye));
		if (caught != null && caught.getEntity() instanceof Pteranodon flyer) {
			flyer.hook(player);
			if (!level.isClientSide) {
				level.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1, 0.7F);
				stack.hurtAndBreak(1, player, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
			}
			player.getCooldowns().addCooldown(this, 24);
			return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
		}
		if (hit.getType() == HitResult.Type.MISS) {
			return InteractionResultHolder.fail(stack);
		}
		Vec3 way = hit.getLocation().subtract(player.position());
		double distance = way.length();
		Vec3 pull = way.normalize().scale(Math.min(2.3, 0.55 + distance * 0.075));
		player.setDeltaMovement(pull.x, pull.y + 0.25 + distance * 0.008, pull.z);
		player.resetFallDistance();
		if (level instanceof ServerLevel server) {
			for (double t = 1; t < distance; t += 0.6) {
				Vec3 p = eye.add(hit.getLocation().subtract(eye).normalize().scale(t));
				server.sendParticles(ParticleTypes.CRIT, p.x, p.y - 0.2, p.z, 1, 0, 0, 0, 0);
			}
			level.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.PLAYERS, 0.7F, 1.5F);
			level.playSound(null, hit.getBlockPos(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1.5F, 0.8F);
			stack.hurtAndBreak(1, player, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
		}
		player.getCooldowns().addCooldown(this, 24);
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable(getDescriptionId() + ".tip").withStyle(ChatFormatting.GRAY));
		lines.add(Component.translatable(getDescriptionId() + ".catch").withStyle(ChatFormatting.DARK_GRAY));
	}
}
