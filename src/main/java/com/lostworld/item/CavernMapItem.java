package com.lostworld.item;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import com.lostworld.world.Cavern;
import com.lostworld.world.Cavern.Column;
import com.lostworld.world.Cavern.Fluid;
import com.lostworld.world.Cavern.Point;
import com.lostworld.world.CavernHost;
import com.lostworld.world.Landmark;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.MapDecorations;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/** A map of one whole cavern. Blank until used, then it shows the nearest one; used again it unfolds to a full screen. */
public class CavernMapItem extends MapItem {
	public static Consumer<ItemStack> opener = stack -> { };
	protected static final int SIZE = 128;
	private static final int SCALE = 4;

	public CavernMapItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (stack.has(DataComponents.MAP_ID)) {
			if (level.isClientSide) {
				opener.accept(stack);
			}
			return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
		}
		if (!(level instanceof ServerLevel server)) {
			return InteractionResultHolder.success(stack);
		}
		ItemStack drawn = drawn(server, player, stack);
		if (drawn == null) {
			player.displayClientMessage(Component.translatable(getDescriptionId() + ".nowhere"), true);
			return InteractionResultHolder.fail(stack);
		}
		level.playSound(null, player.blockPosition(), SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.PLAYERS, 1F, 1F);
		stack.consume(1, player);
		if (stack.isEmpty()) {
			return InteractionResultHolder.consume(drawn);
		}
		if (!player.getInventory().add(drawn)) {
			player.drop(drawn, false);
		}
		return InteractionResultHolder.consume(stack);
	}

	/** A drawn copy of a blank map, or null where there is nothing to draw. */
	protected ItemStack drawn(ServerLevel level, Player player, ItemStack stack) {
		if (!(level.getChunkSource().getGenerator().getBiomeSource() instanceof CavernHost host) || host.lostworld$getLocator() == null) {
			return null;
		}
		ItemStack drawn = stack.copyWithCount(1);
		draw(level, host.lostworld$getLocator().around(player.getBlockX(), player.getBlockZ()).getFirst(), drawn);
		return drawn;
	}

	@Override
	public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
		super.inventoryTick(stack, level, entity, slot, selected);
		if (entity.tickCount % 20 == 0 && level instanceof ServerLevel server && stack.has(DataComponents.MAP_ID)) {
			refresh(server, stack);
		}
	}

	/** Maps that were drawn before the sea, the tunnels or the islands were known learn of them. */
	protected void refresh(ServerLevel server, ItemStack stack) {
		MapDecorations marks = stack.getOrDefault(DataComponents.MAP_DECORATIONS, MapDecorations.EMPTY);
		CustomData centre = stack.get(DataComponents.CUSTOM_DATA);
		if (server.dimension() != Level.OVERWORLD || centre == null || marks.decorations().isEmpty() || centre.contains("Sky")
			|| !(server.getChunkSource().getGenerator().getBiomeSource() instanceof CavernHost host) || host.lostworld$getLocator() == null) {
			return;
		}
		CompoundTag tag = centre.copyTag();
		Cavern cavern = host.lostworld$getLocator().closest(tag.getInt("CentreX"), tag.getInt("CentreZ"));
		for (Landmark landmark : new Landmark[] {Landmark.SINKHOLE, Landmark.TUNNEL, Landmark.STORM_NEST, Landmark.SKY_BELL}) {
			Point point = marks.decorations().containsKey(landmark.id) ? null : landmark.in(cavern);
			if (point != null) {
				marks = marks.withDecoration(landmark.id, new MapDecorations.Entry(landmark.icon, point.x(), point.z(), 180));
			}
		}
		stack.set(DataComponents.MAP_DECORATIONS, marks);
		tag.putBoolean("Sky", true);
		stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
	}

	/** Turns a blank map into a map of the given cavern. */
	public static void draw(ServerLevel level, Cavern cavern, ItemStack stack) {
		Point centre = cavern.toWorld(0, 0);
		int cx = (int) centre.x();
		int cz = (int) centre.z();
		Map<String, MapDecorations.Entry> marks = new LinkedHashMap<>();
		for (Landmark landmark : Landmark.values()) {
			Point point = landmark.in(cavern);
			if (point != null) {
				marks.put(landmark.id, new MapDecorations.Entry(landmark.icon, point.x(), point.z(), 180));
			}
		}
		bind(level, cx, cz, SCALE, colors(cavern, cx, cz), marks, stack);
	}

	protected static void bind(ServerLevel level, int cx, int cz, int scale, byte[] colors, Map<String, MapDecorations.Entry> marks, ItemStack stack) {
		CompoundTag tag = new CompoundTag();
		tag.putString("dimension", level.dimension().location().toString());
		tag.putInt("xCenter", cx);
		tag.putInt("zCenter", cz);
		tag.putByte("scale", (byte) scale);
		tag.putBoolean("trackingPosition", true);
		tag.putBoolean("unlimitedTracking", true);
		tag.putBoolean("locked", true);
		tag.putByteArray("colors", colors);
		MapId id = level.getFreeMapId();
		level.setMapData(id, MapItemSavedData.load(tag, level.registryAccess()));
		stack.set(DataComponents.MAP_ID, id);
		stack.set(DataComponents.MAP_DECORATIONS, new MapDecorations(marks));
		CompoundTag custom = new CompoundTag();
		custom.putInt("CentreX", cx);
		custom.putInt("CentreZ", cz);
		custom.putInt("Step", 1 << scale);
		custom.putString("Dimension", level.dimension().location().toString());
		stack.set(DataComponents.CUSTOM_DATA, CustomData.of(custom));
	}

	private static byte[] colors(Cavern cavern, int cx, int cz) {
		byte[] out = new byte[SIZE * SIZE];
		int step = 1 << SCALE;
		int[] above = new int[SIZE];
		for (int j = 0; j < SIZE; j++) {
			for (int i = 0; i < SIZE; i++) {
				int x = cx + (i - SIZE / 2) * step + step / 2;
				int z = cz + (j - SIZE / 2) * step + step / 2;
				double d = cavern.wallDistance(x, z);
				if (d > 1.06) {
					continue;
				}
				if (d > 1) {
					out[i + j * SIZE] = MapColor.COLOR_BROWN.getPackedId(MapColor.Brightness.LOWEST);
					continue;
				}
				Column c = cavern.column(x, z);
				MapColor color = c.fluid == Fluid.LAVA ? MapColor.COLOR_ORANGE : c.fluid == Fluid.WATER ? MapColor.WATER : switch (c.zone) {
					case CHASM -> MapColor.TERRACOTTA_BLUE;
					case PLATES -> MapColor.STONE;
					case LAVA -> MapColor.COLOR_RED;
					case ASH -> MapColor.COLOR_GRAY;
					case ARENA -> MapColor.NETHER;
					case NEST -> MapColor.PODZOL;
					case SHAFT -> MapColor.ICE;
					default -> !c.open() ? MapColor.STONE : c.lowland ? MapColor.GRASS : MapColor.PLANT;
				};
				int rise = c.floor - above[i];
				above[i] = c.floor;
				MapColor.Brightness light = c.fluid != Fluid.NONE ? MapColor.Brightness.NORMAL : rise > 1 ? MapColor.Brightness.HIGH : rise < -1 ? MapColor.Brightness.LOW : MapColor.Brightness.NORMAL;
				out[i + j * SIZE] = color.getPackedId(light);
			}
		}
		return out;
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		return InteractionResult.PASS;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable(getDescriptionId() + (stack.has(DataComponents.MAP_ID) ? ".open" : ".blank")).withStyle(ChatFormatting.GRAY));
	}
}
