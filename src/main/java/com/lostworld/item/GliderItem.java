package com.lostworld.item;

import com.lostworld.LostWorld;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Wing bones with hide stretched over them. Held in the air it carries its owner where they look; hot ground below lifts it. */
public class GliderItem extends Item {
	public GliderItem(Properties properties) {
		super(properties);
	}

	/** Aloft right now, for the pose and the wings on the back. */
	public static boolean gliding(LivingEntity one) {
		return one.isUsingItem() && one.getUseItem().is(LostWorld.BONE_GLIDER) && !one.onGround() && !one.isInWater();
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity user) {
		return 72000;
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		if (player.isPassenger()) {
			return InteractionResultHolder.pass(player.getItemInHand(hand));
		}
		player.startUsingItem(hand);
		player.playSound(SoundEvents.ARMOR_EQUIP_ELYTRA.value(), 0.7F, 0.8F);
		return InteractionResultHolder.consume(player.getItemInHand(hand));
	}

	@Override
	public void onUseTick(Level level, LivingEntity user, ItemStack stack, int left) {
		if (!gliding(user) || user instanceof Player player && player.getAbilities().flying) {
			return;
		}
		user.fallDistance = 0;
		boolean lift = updraft(level, user);
		if (user.isControlledByLocalInstance() && user.getDeltaMovement().y < (lift ? 0.4 : 0.05)) {
			float dive = Mth.clamp((user.getXRot() - 8) / 60, -0.35F, 1);
			// The drag and the pull that the game adds afterwards are reckoned in, so these are the speeds it settles at.
			Vec3 way = Vec3.directionFromRotation(0, user.getYRot()).scale((0.56 + 0.85 * Math.max(0, dive)) * 2.41);
			Vec3 v = user.getDeltaMovement();
			double fall = lift ? 0.24 : -0.085 - 0.5 * Math.max(0, dive) - 0.05 * Math.max(0, -dive);
			user.setDeltaMovement(Mth.lerp(0.07, v.x, way.x), Mth.lerp(0.35, v.y, (fall * 0.363 + 0.051) / 0.35), Mth.lerp(0.07, v.z, way.z));
		}
		if (level.isClientSide && user.tickCount % 3 == 0) {
			level.addParticle(ParticleTypes.CLOUD, user.getX() + (level.random.nextDouble() - 0.5) * 3, user.getY() + 2.2, user.getZ() + (level.random.nextDouble() - 0.5) * 3, 0, 0, 0);
		}
		if (!level.isClientSide && left % 40 == 0) {
			stack.hurtAndBreak(1, user, LivingEntity.getSlotForHand(user.getUsedItemHand()));
		}
	}

	private static boolean updraft(Level level, LivingEntity user) {
		BlockPos.MutableBlockPos pos = user.blockPosition().mutable();
		for (int i = 0; i < 22; i++) {
			BlockState state = level.getBlockState(pos.move(0, -1, 0));
			if (state.is(LostWorld.STEAM_VENT) || state.is(LostWorld.FIRE_VENT) || state.getFluidState().is(FluidTags.LAVA) || state.is(net.minecraft.tags.BlockTags.CAMPFIRES)) {
				return true;
			}
			if (!state.getCollisionShape(level, pos).isEmpty()) {
				return false;
			}
		}
		return false;
	}
}
