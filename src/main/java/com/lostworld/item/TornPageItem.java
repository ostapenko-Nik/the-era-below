package com.lostworld.item;

import java.util.List;

import com.lostworld.LostWorld;
import com.lostworld.Naturalist;
import com.lostworld.world.SeaGenerator;
import com.lostworld.world.SeaShape;

import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * A page from the diary of the last expedition. Which one it is shows when it is first read: always the next the reader has not seen.
 * Read at sea, it also tells which way the drowned city lies; all of them together make a chart to it.
 */
public class TornPageItem extends Item {
	public static final int PAGES = 6;
	public TornPageItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player instanceof ServerPlayer reader) {
			if (!stack.has(LostWorld.PAGE)) {
				int page = next(reader);
				ItemStack read = stack.split(1);
				read.set(LostWorld.PAGE, page);
				if (stack.isEmpty()) {
					player.setItemInHand(hand, read);
				} else if (!player.getInventory().add(read)) {
					player.drop(read, false);
				}
				stack = player.getItemInHand(hand);
				boolean last = Naturalist.award(reader, "diary", "page" + page) && next(reader) == 0;
				show(reader, page);
				if (last) {
					chart(reader);
				}
				return InteractionResultHolder.consume(stack);
			}
			show(reader, stack.get(LostWorld.PAGE));
		}
		return InteractionResultHolder.consume(stack);
	}

	private static void show(ServerPlayer reader, int page) {
		reader.level().playSound(null, reader.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1, 1);
		net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(reader, new PageNote(page, way(reader)));
	}

	/** The first page this player has not read, a random one once all are, or 0 if asked right after the last. */
	private static int next(ServerPlayer reader) {
		AdvancementHolder diary = reader.server.getAdvancements().get(LostWorld.id("diary"));
		if (diary != null) {
			for (int i = 1; i <= PAGES; i++) {
				var criterion = reader.getAdvancements().getOrStartProgress(diary).getCriterion("page" + i);
				if (criterion != null && !criterion.isDone()) {
					return i;
				}
			}
			return reader.getMainHandItem().has(LostWorld.PAGE) || reader.getOffhandItem().has(LostWorld.PAGE) ? 0 : 1 + reader.getRandom().nextInt(PAGES);
		}
		return 1;
	}

	private static Component way(ServerPlayer reader) {
		if (!(reader.serverLevel().getChunkSource().getGenerator() instanceof SeaGenerator sea)) {
			return Component.empty();
		}
		SeaShape.Place city = sea.shape().city(reader.getX(), reader.getZ());
		double dx = city.x() - reader.getX();
		double dz = city.z() - reader.getZ();
		int part = Math.floorMod((int) Math.round(Math.atan2(dx, -dz) / (Math.PI / 4)), 8);
		int far = (int) (Math.round(Math.hypot(dx, dz) / 50) * 50);
		return far < 60 ? Component.translatable("gui.lostworld.page.here") : Component.translatable("gui.lostworld.page.way", Component.translatable("gui.lostworld.way." + part), far);
	}

	private static void chart(ServerPlayer reader) {
		ServerLevel sea = reader.server.getLevel(LostWorld.SEA_LEVEL);
		if (sea == null || !(sea.getChunkSource().getGenerator() instanceof SeaGenerator generator)) {
			return;
		}
		boolean below = reader.level() == sea;
		SeaShape.Place city = generator.shape().city(below ? reader.getX() : 0, below ? reader.getZ() : 0);
		ItemStack chart = SeaChartItem.toCity(sea, generator.shape(), city);
		if (!reader.getInventory().add(chart)) {
			reader.drop(chart, false);
		}
		reader.displayClientMessage(Component.translatable("gui.lostworld.page.whole"), true);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		Integer page = stack.get(LostWorld.PAGE);
		lines.add((page == null ? Component.translatable("item.lostworld.torn_page.unread") : Component.translatable("item.lostworld.torn_page.number", page, PAGES)).withStyle(ChatFormatting.GRAY));
	}
}
