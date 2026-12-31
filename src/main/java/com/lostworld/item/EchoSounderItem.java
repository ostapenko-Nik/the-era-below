package com.lostworld.item;

import java.util.List;

import com.lostworld.Deep;
import com.lostworld.LostWorld;
import com.lostworld.world.DeepGate;
import com.lostworld.world.DeepGenerator;
import com.lostworld.world.DeepShape;
import com.lostworld.world.SeaShape.Place;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Calls into the dark and hears what is there: which way the next air lies, the smokers, the ships and whatever sleeps in the vault. In the hushed sea it finds the way down. */
public class EchoSounderItem extends Item {
	private static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};

	public EchoSounderItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level.dimension() != Deep.LEVEL && level.dimension() != LostWorld.SEA_LEVEL) {
			if (!level.isClientSide) {
				player.displayClientMessage(Component.translatable("gui.lostworld.echo.nothing"), true);
			}
			return InteractionResultHolder.fail(stack);
		}
		player.getCooldowns().addCooldown(this, 50);
		if (player instanceof ServerPlayer listener) {
			ServerLevel server = listener.serverLevel();
			server.playSound(null, player.blockPosition(), SoundEvents.CONDUIT_ATTACK_TARGET, SoundSource.PLAYERS, 1.2F, 1.7F);
			server.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.2F, 0.6F);
			if (server.getChunkSource().getGenerator() instanceof DeepGenerator deep) {
				below(server, listener, deep.shape());
			} else {
				BlockPos ring = DeepGate.near(server, player.getX(), player.getZ());
				MutableComponent line = ring == null ? Component.translatable("gui.lostworld.echo.no_rift") : line(listener, "rift", ring.getX(), ring.getZ());
				listener.displayClientMessage(line, false);
				if (ring != null) {
					trail(server, listener, ring.getCenter());
				}
			}
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	private static void below(ServerLevel level, ServerPlayer player, DeepShape shape) {
		double x = player.getX();
		double z = player.getZ();
		DeepShape.Hollow air = shape.hollow(x, z);
		Place field = shape.field(x, z);
		Place grave = shape.grave(x, z);
		Place vault = shape.vault(x, z);
		Place rift = shape.rift(x, z);
		MutableComponent text = Component.empty();
		if (air != null) {
			text.append(line(player, "air", air.x(), air.z())).append("\n");
			trail(level, player, new Vec3(air.x() + 0.5, DeepShape.LEVEL, air.z() + 0.5));
		}
		text.append(line(player, "smokers", field.x(), field.z())).append("\n").append(line(player, "graves", grave.x(), grave.z())).append("\n").append(line(player, "vault", vault.x(), vault.z()));
		if (rift != null) {
			Place ring = DeepShape.ring(rift);
			text.append("\n").append(line(player, "ring", ring.x(), ring.z()));
		}
		player.displayClientMessage(text, false);
	}

	private static MutableComponent line(ServerPlayer player, String what, int x, int z) {
		double dx = x + 0.5 - player.getX();
		double dz = z + 0.5 - player.getZ();
		float turn = Mth.wrapDegrees((float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90 - player.getYRot());
		String arrow = ARROWS[Math.floorMod(Math.round(turn / 45), 8)];
		return Component.literal(arrow + " ").withStyle(ChatFormatting.AQUA).append(Component.translatable("gui.lostworld.echo." + what, (int) Math.hypot(dx, dz)).withStyle(ChatFormatting.WHITE));
	}

	/** Sparks run ahead towards the place. */
	private static void trail(ServerLevel level, ServerPlayer player, Vec3 to) {
		Vec3 from = player.getEyePosition();
		Vec3 way = to.subtract(from);
		double far = Math.min(28, way.length());
		for (double d = 2; d < far; d += 0.8) {
			Vec3 at = from.add(way.normalize().scale(d));
			level.sendParticles(player, ParticleTypes.GLOW, true, at.x, at.y, at.z, 1, 0.05, 0.05, 0.05, 0);
		}
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable(getDescriptionId() + ".about").withStyle(ChatFormatting.GRAY));
	}
}
