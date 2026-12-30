package com.lostworld.item;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.lostworld.world.EraGenerator;
import com.lostworld.world.EraMark;
import com.lostworld.world.EraShape;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.MapDecorations;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.MapColor;

/** The halls of the eras and the tunnels between them: two thousand blocks around the place where it was drawn. */
public class EraMapItem extends CavernMapItem {
	private static final int SCALE = 4;

	public EraMapItem(Properties properties) {
		super(properties);
	}

	@Override
	protected ItemStack drawn(ServerLevel level, Player player, ItemStack stack) {
		if (!(level.getChunkSource().getGenerator() instanceof EraGenerator eras)) {
			return null;
		}
		ItemStack drawn = stack.copyWithCount(1);
		draw(level, eras.shape(), player.getBlockX(), player.getBlockZ(), drawn);
		return drawn;
	}

	/** A blank one taken in hand down there draws itself. */
	@Override
	public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
		super.inventoryTick(stack, level, entity, slot, selected);
		if (level instanceof ServerLevel server && entity instanceof Player player && !stack.has(DataComponents.MAP_ID) && entity.tickCount % 10 == 0
			&& (selected || player.getOffhandItem() == stack) && server.getChunkSource().getGenerator() instanceof EraGenerator eras) {
			draw(server, eras.shape(), player.getBlockX(), player.getBlockZ(), stack);
			level.playSound(null, player.blockPosition(), net.minecraft.sounds.SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, net.minecraft.sounds.SoundSource.PLAYERS, 1, 1);
		}
	}

	@Override
	protected void refresh(ServerLevel level, ItemStack stack) {
	}

	private static void draw(ServerLevel level, EraShape shape, int x, int z, ItemStack stack) {
		// Around the middle of the hall, so that the next halls on every side fit on it.
		int cx = shape.hallAt(x, z).middle.bx();
		int cz = shape.hallAt(x, z).middle.bz();
		Map<String, MapDecorations.Entry> marks = new LinkedHashMap<>();
		for (EraMark mark : EraMark.values()) {
			List<EraShape.Place> places = mark.around(shape, cx, cz, (SIZE / 2 - 3) << SCALE);
			for (int i = 0; i < places.size(); i++) {
				marks.put(mark.id + "." + i, new MapDecorations.Entry(mark.icon, places.get(i).x() + 0.5, places.get(i).z() + 0.5, 180));
			}
		}
		bind(level, cx, cz, SCALE, colors(shape, cx, cz), marks, stack);
	}

	private static byte[] colors(EraShape shape, int cx, int cz) {
		byte[] out = new byte[SIZE * SIZE];
		int step = 1 << SCALE;
		for (int j = 0; j < SIZE; j++) {
			for (int i = 0; i < SIZE; i++) {
				int x = cx + (i - SIZE / 2) * step + step / 2;
				int z = cz + (j - SIZE / 2) * step + step / 2;
				EraShape.Column c = shape.column(x, z);
				MapColor color;
				MapColor.Brightness light = MapColor.Brightness.NORMAL;
				if (c.d < 1) {
					boolean wet = c.floor < c.hall.level();
					color = c.ice ? wet ? MapColor.ICE : c.glacier > 0.5 ? MapColor.COLOR_LIGHT_BLUE : MapColor.SNOW : wet ? MapColor.WARPED_STEM : MapColor.PLANT;
					light = c.d > 0.9 ? MapColor.Brightness.LOWEST : (x >> 4) + (z >> 4) % 3 == 0 ? MapColor.Brightness.LOW : MapColor.Brightness.HIGH;
				} else if (c.way < step * 0.62) {
					color = c.t < 0.5 == c.fromIce ? MapColor.COLOR_LIGHT_GRAY : MapColor.COLOR_ORANGE;
				} else if (c.d < 1.08) {
					color = MapColor.COLOR_BROWN;
					light = MapColor.Brightness.LOWEST;
				} else {
					continue;
				}
				out[i + j * SIZE] = color.getPackedId(light);
			}
		}
		return out;
	}
}
