package com.lostworld.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.lostworld.world.Landmark;
import com.lostworld.world.SeaMark;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.MapDecorations;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/** The unfolded map with a legend. A click on a place, on the map or in the list, starts following it. */
public class MapScreen extends Screen {
	private static final ResourceLocation PAPER = ResourceLocation.withDefaultNamespace("textures/map/map_background.png");
	private static final int LIST = 132;

	private record Place(String id, double x, double z) {
	}

	private final ItemStack stack;
	private final List<Place> places = new ArrayList<>();
	/** One line for each kind of place. */
	private final List<String> kinds = new ArrayList<>();
	private ResourceKey<Level> dimension = Level.OVERWORLD;
	private int step;
	private double centreX;
	private double centreZ;
	private int size;
	private int left;
	private int top;

	public MapScreen(ItemStack stack) {
		super(stack.getItem().getDescription());
		this.stack = stack;
	}

	public static void open(ItemStack stack) {
		Minecraft.getInstance().setScreen(new MapScreen(stack));
	}

	@Override
	protected void init() {
		size = Math.min(height - 28, width - LIST - 34);
		left = (width - size - LIST - 10) / 2;
		top = (height - size) / 2;
		CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
		centreX = tag.getInt("CentreX");
		centreZ = tag.getInt("CentreZ");
		step = tag.contains("Step") ? tag.getInt("Step") : 16;
		dimension = tag.contains("Dimension") ? ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(tag.getString("Dimension"))) : Level.OVERWORLD;
		places.clear();
		kinds.clear();
		for (Map.Entry<String, MapDecorations.Entry> mark : stack.getOrDefault(DataComponents.MAP_DECORATIONS, MapDecorations.EMPTY).decorations().entrySet()) {
			places.add(new Place(mark.getKey().replaceAll("\\.\\d+$", ""), mark.getValue().x(), mark.getValue().z()));
		}
		List<String> order = new ArrayList<>();
		for (Landmark one : Landmark.values()) {
			order.add(one.id);
		}
		for (SeaMark one : SeaMark.values()) {
			order.add(one.id);
		}
		places.stream().map(Place::id).distinct().sorted(java.util.Comparator.comparingInt(order::indexOf)).forEach(kinds::add);
	}

	private double screenX(double x) {
		return left + size / 2.0 + (x - centreX) / step * size / 128;
	}

	private double screenY(double z) {
		return top + size / 2.0 + (z - centreZ) / step * size / 128;
	}

	private int rowHeight() {
		return Math.min(17, (size - 40) / Math.max(1, kinds.size()));
	}

	private boolean here() {
		return minecraft.level.dimension() == dimension;
	}

	/** The one of its kind that is being followed, else the closest. */
	private Place closest(String kind) {
		double x = here() ? minecraft.player.getX() : centreX;
		double z = here() ? minecraft.player.getZ() : centreZ;
		Place best = null;
		for (Place place : places) {
			if (!place.id().equals(kind)) {
				continue;
			}
			if (Tracker.follows(place.id(), place.x(), place.z())) {
				return place;
			}
			if (best == null || Math.hypot(place.x() - x, place.z() - z) < Math.hypot(best.x() - x, best.z() - z)) {
				best = place;
			}
		}
		return best;
	}

	private Place at(double mouseX, double mouseY) {
		int listX = left + size + 18;
		for (int i = 0; i < kinds.size(); i++) {
			int y = top + 20 + i * rowHeight();
			if (mouseX >= listX - 3 && mouseX < listX + LIST - 8 && mouseY >= y - 3 && mouseY < y - 3 + rowHeight()) {
				return closest(kinds.get(i));
			}
		}
		for (Place place : places) {
			if (Math.hypot(screenX(place.x()) - mouseX, screenY(place.z()) - mouseY) < 7) {
				return place;
			}
		}
		return null;
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
		super.render(g, mouseX, mouseY, partial);
		int edge = Math.max(4, size * 7 / 128);
		g.fill(left + size - 2, top, left + size + LIST + 10, top + size, 0xE6241A12);
		g.fill(left + size - 2, top, left + size + LIST + 10, top + 1, 0xFFD8843A);
		g.fill(left + size - 2, top + size - 1, left + size + LIST + 10, top + size, 0xFFD8843A);
		g.blit(PAPER, left - edge, top - edge, size + edge * 2, size + edge * 2, 0, 0, 64, 64, 64, 64);
		MapItemSavedData data = MapItem.getSavedData(stack, minecraft.level);
		if (data != null) {
			// Only the ground comes from the vanilla renderer; its icons would be drawn huge.
			g.pose().pushPose();
			g.pose().translate(left, top, 1);
			g.pose().scale(size / 128F, size / 128F, 0.01F);
			MapItemSavedData bare = MapItemSavedData.createForClient(data.scale, true, data.dimension);
			bare.colors = data.colors;
			minecraft.gameRenderer.getMapRenderer().render(g.pose(), g.bufferSource(), stack.get(DataComponents.MAP_ID), bare, false, LightTexture.FULL_BRIGHT);
			g.flush();
			g.pose().popPose();
		}
		Place over = at(mouseX, mouseY);
		g.pose().pushPose();
		g.pose().translate(0, 0, 20);
		for (Place place : places) {
			boolean followed = Tracker.follows(place.id(), place.x(), place.z());
			int half = place == over || followed ? 8 : places.size() > kinds.size() ? 5 : 6;
			int px = (int) screenX(place.x());
			int py = (int) screenY(place.z());
			if (followed) {
				g.fill(px - half - 1, py - half - 1, px + half + 1, py + half + 1, 0xA0FFB347);
			}
			g.blit(Tracker.sprite(place.id()), px - half, py - half, half * 2, half * 2, 0, 0, 8, 8, 8, 8);
		}
		if (here()) {
			you(g, partial);
		}
		int listX = left + size + 18;
		line(g, getTitle(), listX - 2, top + 6, 0xFFFFB347, LIST - 12);
		for (int i = 0; i < kinds.size(); i++) {
			Place place = closest(kinds.get(i));
			int y = top + 20 + i * rowHeight();
			boolean followed = Tracker.follows(place.id(), place.x(), place.z());
			if (place == over || followed) {
				g.fill(listX - 3, y - 3, listX + LIST - 11, y + rowHeight() - 4, followed ? 0x60D8843A : 0x40FFFFFF);
			}
			g.blit(Tracker.sprite(place.id()), listX, y, 0, 0, 8, 8, 8, 8);
			line(g, Component.translatable("landmark.lostworld." + place.id()), listX + 13, y, followed ? 0xFFFFD08A : 0xFFF3E6C8, LIST - 28);
		}
		int y = top + size - 17;
		for (var row : font.split(Component.translatable("item.lostworld.cavern_map.hint"), (int) ((LIST - 14) / 0.7F))) {
			g.pose().pushPose();
			g.pose().translate(listX - 2, y, 0);
			g.pose().scale(0.7F, 0.7F, 1);
			g.drawString(font, row, 0, 0, 0xFFB09A78);
			g.pose().popPose();
			y += 7;
		}
		g.pose().popPose();
		if (over != null) {
			int far = (int) Math.hypot(over.x() - minecraft.player.getX(), over.z() - minecraft.player.getZ());
			Component name = Component.translatable("landmark.lostworld." + over.id());
			g.renderTooltip(font, here() ? Component.translatable("item.lostworld.cavern_map.distance", name, far) : name, mouseX, mouseY);
		}
	}

	private void line(GuiGraphics g, Component text, int x, int y, int color, float room) {
		float fit = Math.min(1, room / font.width(text));
		g.pose().pushPose();
		g.pose().translate(x, y + (1 - fit) * 4, 0);
		g.pose().scale(fit, fit, 1);
		g.drawString(font, text, 0, 0, color);
		g.pose().popPose();
	}

	/** The player: an arrow that turns with the view and stops at the edge of the paper. */
	private void you(GuiGraphics g, float partial) {
		double x = Mth.clamp(screenX(minecraft.player.getX()), left + 4, left + size - 4);
		double y = Mth.clamp(screenY(minecraft.player.getZ()), top + 4, top + size - 4);
		g.pose().pushPose();
		g.pose().translate(x, y, 5);
		g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(minecraft.player.getViewYRot(partial) + 180));
		for (int ring = 1; ring >= 0; ring--) {
			for (int i = 0; i < 9; i++) {
				int half = i / 2 + ring;
				g.fill(-half - 1, i - 5 - ring, half + 1, i - 4 + ring, ring == 1 ? 0xFF1A120C : 0xFFFFFFFF);
			}
		}
		g.pose().popPose();
	}

	@Override
	public boolean mouseClicked(double x, double y, int button) {
		Place place = at(x, y);
		if (place != null) {
			Tracker.toggle(place.id(), place.x(), place.z(), dimension);
			minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
			return true;
		}
		return super.mouseClicked(x, y, button);
	}

	@Override
	public boolean keyPressed(int key, int scan, int modifiers) {
		if (minecraft.options.keyInventory.matches(key, scan)) {
			onClose();
			return true;
		}
		return super.keyPressed(key, scan, modifiers);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
