package com.lostworld.item;

import java.util.List;

import com.lostworld.LostWorld;
import com.lostworld.entity.Dinosaur;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Lies only in Ashfang's hidden hoard and grows through five levels, each paid for with a trophy: burns, bites deeper into dinosaurs, and throws a fan of embers on use. */
public class AbyssCleaverItem extends SwordItem {
	public static final int MOST = 5;
	private static final String[] ROMAN = {"", "", " II", " III", " IV", " V"};

	public AbyssCleaverItem(Tier tier, Properties properties) {
		super(tier, properties);
	}

	public static int level(ItemStack stack) {
		return stack.getOrDefault(LostWorld.FORGED, 1);
	}

	/** What it takes to leave this level behind. */
	public static Item price(int level) {
		return switch (level) {
			case 1 -> LostWorld.AMBERITE_BLOCK.asItem();
			case 2 -> LostWorld.SMOLDERING_FANG;
			case 3 -> LostWorld.ROOTMAW_BULB;
			default -> LostWorld.MATRIARCH_HEART;
		};
	}

	public static ItemStack forged(ItemStack sword, int level) {
		ItemStack out = sword.copyWithCount(1);
		out.set(LostWorld.FORGED, level);
		out.set(DataComponents.ATTRIBUTE_MODIFIERS, SwordItem.createAttributes(AmberiteTier.INSTANCE, 4 + 2 * level, -2.55F + 0.05F * level));
		return out;
	}

	@Override
	public Component getName(ItemStack stack) {
		return Component.empty().append(super.getName(stack)).append(ROMAN[Math.clamp(level(stack), 1, MOST)]);
	}

	@Override
	public float getAttackDamageBonus(Entity target, float damage, DamageSource source) {
		return target instanceof Dinosaur ? 6 : 0;
	}

	@Override
	public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		target.igniteForSeconds(5);
		if (level(stack) >= 4) {
			attacker.heal(1);
		}
		return super.hurtEnemy(stack, target, attacker);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		int forged = level(stack);
		double reach = 6 + forged;
		if (level instanceof ServerLevel server) {
			Vec3 look = player.getLookAngle();
			for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(reach), other -> other != player && !other.isAlliedTo(player))) {
				Vec3 to = target.getBoundingBox().getCenter().subtract(player.getEyePosition());
				if ((forged >= MOST || to.normalize().dot(look) > 0.6) && player.hasLineOfSight(target)) {
					target.hurt(player.damageSources().playerAttack(player), (target instanceof Dinosaur ? 14 : 9) + 2 * (forged - 1));
					target.igniteForSeconds(6);
				}
			}
			for (int i = 0; i < (forged >= MOST ? 240 : 60); i++) {
				Vec3 dir = forged >= MOST ? new Vec3(Math.cos(i * 0.105), 0, Math.sin(i * 0.105)).scale(2 + i / 60 * 2.6) : look.yRot((float) ((i % 15 - 7) * 0.09)).scale(1.5 + i / 15 * (reach - 1.5) / 3.2);
				server.sendParticles(ParticleTypes.FLAME, player.getX() + dir.x, player.getEyeY() - 0.4 + dir.y, player.getZ() + dir.z, 1, 0.1, 0.1, 0.1, 0.02);
			}
			level.playSound(null, player.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1F, 0.7F);
			stack.hurtAndBreak(3, player, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
		}
		player.getCooldowns().addCooldown(this, 155 - 15 * forged);
		player.swing(hand);
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable(getDescriptionId() + ".tip").withStyle(ChatFormatting.GOLD));
		int forged = level(stack);
		lines.add(Component.translatable(getDescriptionId() + ".level", forged, MOST).withStyle(ChatFormatting.GRAY));
		lines.add(forged >= MOST ? Component.translatable(getDescriptionId() + ".full").withStyle(ChatFormatting.DARK_GRAY)
			: Component.translatable(getDescriptionId() + ".next", price(forged).getDescription()).withStyle(ChatFormatting.DARK_GRAY));
	}
}
