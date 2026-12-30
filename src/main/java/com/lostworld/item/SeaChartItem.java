package com.lostworld.item;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.lostworld.world.SeaGenerator;
import com.lostworld.world.SeaMark;
import com.lostworld.world.SeaShape;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.MapDecorations;
import net.minecraft.world.level.material.MapColor;

/** The same for the hushed sea: shows a thousand blocks of it around the place where it was drawn. */
public class SeaChartItem extends CavernMapItem {
	private static final int SCALE = 3;

	public SeaChartItem(Properties properties) {
		super(properties);
	}

	@Override
	protected ItemStack drawn(ServerLevel level, Player player, ItemStack stack) {
		if (!(level.getChunkSource().getGenerator() instanceof SeaGenerator sea)) {
			return null;
		}
		ItemStack drawn = stack.copyWithCount(1);
		draw(level, sea.shape(), player.getBlockX(), player.getBlockZ(), drawn);
		return drawn;
	}

	public static void draw(ServerLevel level, SeaShape shape, int cx, int cz, ItemStack stack) {
		Map<String, MapDecorations.Entry> marks = new LinkedHashMap<>();
		int reach = (SIZE / 2 - 3) << SCALE;
		for (SeaMark mark : SeaMark.values()) {
			if (mark.secret()) {
				continue;
			}
			List<SeaShape.Place> places = mark.around(shape, cx, cz, reach);
			for (int i = 0; i < places.size(); i++) {
				marks.put(mark.id + "." + i, new MapDecorations.Entry(mark.icon, places.get(i).x() + 0.5, places.get(i).z() + 0.5, 180));
			}
		}
		bind(level, cx, cz, SCALE, colors(shape, cx, cz), marks, stack);
	}

	/** The chart that comes of a whole diary: the waters around the drowned city, with the city on it. */
	public static ItemStack toCity(ServerLevel level, SeaShape shape, SeaShape.Place city) {
		ItemStack chart = new ItemStack(com.lostworld.LostWorld.SEA_CHART);
		draw(level, shape, city.x(), city.z(), chart);
		MapDecorations marks = chart.getOrDefault(DataComponents.MAP_DECORATIONS, MapDecorations.EMPTY);
		chart.set(DataComponents.MAP_DECORATIONS, marks.withDecoration(SeaMark.SEA_CITY.id, new MapDecorations.Entry(SeaMark.SEA_CITY.icon, city.x() + 0.5, city.z() + 0.5, 180)));
		chart.set(DataComponents.ITEM_NAME, net.minecraft.network.chat.Component.translatable("item.lostworld.sea_chart.city"));
		return chart;
	}

	/** A blank chart taken in hand on the water draws itself. */
	@Override
	public void inventoryTick(ItemStack stack, net.minecraft.world.level.Level level, net.minecraft.world.entity.Entity entity, int slot, boolean selected) {
		super.inventoryTick(stack, level, entity, slot, selected);
		if (level instanceof ServerLevel server && entity instanceof Player player && !stack.has(DataComponents.MAP_ID) && entity.tickCount % 10 == 0
			&& (selected || player.getOffhandItem() == stack) && server.getChunkSource().getGenerator() instanceof SeaGenerator sea) {
			draw(server, sea.shape(), player.getBlockX(), player.getBlockZ(), stack);
			level.playSound(null, player.blockPosition(), net.minecraft.sounds.SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, net.minecraft.sounds.SoundSource.PLAYERS, 1, 1);
		}
	}

	@Override
	protected void refresh(ServerLevel level, ItemStack stack) {
	}

	private static byte[] colors(SeaShape shape, int cx, int cz) {
		byte[] out = new byte[SIZE * SIZE];
		int step = 1 << SCALE;
		int[] above = new int[SIZE];
		for (int j = 0; j < SIZE; j++) {
			for (int i = 0; i < SIZE; i++) {
				SeaShape.Column c = shape.column(cx + (i - SIZE / 2) * step + step / 2, cz + (j - SIZE / 2) * step + step / 2);
				int rise = c.floor - above[i];
				above[i] = c.floor;
				int depth = SeaShape.LEVEL - c.floor;
				MapColor.Brightness light = rise > 1 ? MapColor.Brightness.HIGH : rise < -1 ? MapColor.Brightness.LOW : MapColor.Brightness.NORMAL;
				MapColor color;
				if (c.ceil - c.floor < 8) {
					// A pillar that holds up the roof.
					color = MapColor.DEEPSLATE;
				} else if (c.land == SeaShape.Land.ABYSS) {
					color = MapColor.COLOR_BLACK;
				} else if (c.land == SeaShape.Land.REEF) {
					color = MapColor.COLOR_PINK;
				} else if (depth > 0) {
					color = c.nest < SeaShape.NEST_RADIUS ? MapColor.COLOR_BLUE : depth > 5 ? MapColor.COLOR_CYAN : MapColor.WARPED_STEM;
					light = depth > 34 ? MapColor.Brightness.LOWEST : depth > 16 ? MapColor.Brightness.LOW : MapColor.Brightness.NORMAL;
				} else {
					color = switch (c.land) {
						case THICKET -> MapColor.COLOR_PURPLE;
						case GRAVEYARD -> MapColor.TERRACOTTA_WHITE;
						default -> MapColor.SAND;
					};
				}
				out[i + j * SIZE] = color.getPackedId(light);
			}
		}
		return out;
	}
}
