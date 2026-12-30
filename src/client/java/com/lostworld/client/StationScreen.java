package com.lostworld.client;

import com.lostworld.Expedition;
import com.lostworld.entity.Settler;
import com.lostworld.world.StationOrder;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/** The board of the station, or a talk with one of its people. */
class StationScreen extends Screen {
	private static final int WIDTH = 280;
	private static final int HEIGHT = 192;
	private static final int INK = 0xFFEBDDC2;
	private static final int FADED = 0xFFA08C70;
	private static final int GOLD = 0xFFFFB347;
	private static final int GREEN = 0xFF9CCB62;
	private static final String[] ROLES = {"hunter", "biologist", "cartographer", "mechanic"};
	private CompoundTag data;
	private int left;
	private int top;

	private StationScreen(CompoundTag data) {
		super(Component.translatable("gui.lostworld.station"));
		this.data = data;
	}

	/** Opens it, or renews what an open one shows. */
	static void show(CompoundTag data) {
		Minecraft client = Minecraft.getInstance();
		if (client.screen instanceof StationScreen open && open.talk() == data.contains("Settler")) {
			open.data = data;
			open.rebuildWidgets();
		} else {
			client.setScreen(new StationScreen(data));
		}
	}

	private static Component text(String key, Object... values) {
		return Component.translatable("gui.lostworld.station." + key, values);
	}

	private boolean talk() {
		return data.contains("Settler");
	}

	private void order(int action) {
		ClientPlayNetworking.send(new StationOrder(talk() ? BlockPos.ZERO : BlockPos.of(data.getLong("Board")), talk() ? data.getInt("Settler") : -1, action));
	}

	@Override
	protected void init() {
		left = (width - WIDTH) / 2;
		top = (height - HEIGHT) / 2;
		int y = top + HEIGHT - 27;
		if (talk()) {
			CompoundTag task = data.getCompound("Task");
			boolean bring = task.getInt("Kind") == 0;
			Button claim = addRenderableWidget(Button.builder(text(bring ? "hand" : "claim"), button -> order(StationOrder.CLAIM)).bounds(left + 8, y, 86, 19).build());
			claim.active = data.getBoolean("Ready");
			addRenderableWidget(Button.builder(text("trade"), button -> order(StationOrder.TRADE)).bounds(left + 97, y, 86, 19).build());
			Button swap = addRenderableWidget(Button.builder(text("swap"), button -> order(StationOrder.SWAP)).bounds(left + 186, y, 86, 19).build());
			swap.active = data.getBoolean("Swap");
		} else if (!data.getList("Needs", Tag.TAG_COMPOUND).isEmpty()) {
			addRenderableWidget(Button.builder(text("give"), button -> order(StationOrder.GIVE)).bounds(left + 8, y, 116, 19).build());
		}
	}

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
		renderTransparentBackground(g);
		g.fill(left, top, left + WIDTH, top + HEIGHT, 0xF0101418);
		g.fill(left + 1, top + 1, left + WIDTH - 1, top + HEIGHT - 1, talk() ? 0xFF6B4A2C : 0xFF3E6478);
		g.fill(left + 3, top + 3, left + WIDTH - 3, top + HEIGHT - 3, 0xF01B1D20);
		if (talk()) {
			g.fill(left + 8, top + 22, left + 78, top + HEIGHT - 34, 0xFF121315);
		}
	}

	private int lines(GuiGraphics g, Component what, int x, int y, int wide, int color) {
		for (FormattedCharSequence line : font.split(what, wide)) {
			g.drawString(font, line, x, y, color, false);
			y += 10;
		}
		return y;
	}

	private static Component errand(CompoundTag task, boolean brief) {
		String what = task.getString("What");
		int need = task.getInt("Need");
		return switch (task.getInt("Kind")) {
			case 0 -> text("task.bring", BuiltInRegistries.ITEM.get(ResourceLocation.parse(what)).getDescription(), need);
			case 1 -> text("task.hunt", BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(what)).getDescription(), need);
			case 2 -> text(brief ? "task.look" : "task.watch", BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(what)).getDescription(), need);
			case 3 -> text("task.visit", Component.translatable("landmark.lostworld." + what));
			default -> text("task.ride", need);
		};
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
		super.render(g, mouseX, mouseY, partial);
		if (talk()) {
			person(g, partial);
		} else {
			board(g);
		}
	}

	private void board(GuiGraphics g) {
		g.drawString(font, title, left + 9, top + 9, GOLD, false);
		Component renown = text("renown", data.getInt("Renown"));
		g.drawString(font, renown, left + WIDTH - 9 - font.width(renown), top + 9, FADED, false);
		int stage = data.getInt("Stage");
		// Left: what is being built. Right: who lives here and what they want.
		int y = top + 24;
		ListTag needs = data.getList("Needs", Tag.TAG_COMPOUND);
		if (data.getBoolean("Building")) {
			y = lines(g, text("stage." + (stage + 1)), left + 9, y, 140, INK) + 4;
			lines(g, text("building"), left + 9, y, 140, FADED);
		} else if (needs.isEmpty()) {
			lines(g, text("complete"), left + 9, y, 140, GREEN);
		} else {
			y = lines(g, text("stage." + (stage + 1)), left + 9, y, 140, INK) + 3;
			for (int i = 0; i < needs.size(); i++) {
				CompoundTag one = needs.getCompound(i);
				ItemStack icon = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(one.getString("Icon"))));
				String id = one.getString("Id");
				Component name = java.util.Set.of("logs", "wool", "coals", "planks", "stones").contains(id) ? text("need." + id) : icon.getHoverName();
				int have = one.getInt("Have");
				int need = one.getInt("Need");
				g.renderItem(icon, left + 8, y);
				String count = have + "/" + need;
				g.drawString(font, font.plainSubstrByWidth(name.getString(), 124), left + 27, y, have >= need ? GREEN : INK, false);
				g.drawString(font, count, left + 27, y + 9, have >= need ? GREEN : FADED, false);
				y += 20;
			}
		}
		int x = left + 158;
		g.fill(x - 5, top + 24, x - 4, top + HEIGHT - 9, 0xFF3A3F44);
		y = top + 24;
		ListTag tasks = data.getList("Tasks", Tag.TAG_COMPOUND);
		for (int i = 0; i < 4; i++) {
			boolean here = i < tasks.size();
			g.drawString(font, Component.translatable("entity.lostworld.settler." + i), x, y, here ? GOLD : 0xFF5E5A54, false);
			y += 10;
			if (here) {
				CompoundTag task = tasks.getCompound(i);
				int used = 0;
				for (FormattedCharSequence line : font.split(errand(task, true), WIDTH - 167)) {
					if (used++ < 2) {
						g.drawString(font, line, x, y, INK, false);
						y += 9;
					}
				}
				boolean done = task.getInt("Have") >= task.getInt("Need");
				g.drawString(font, task.getInt("Have") + " / " + task.getInt("Need"), x, y, done ? GREEN : FADED, false);
				y += 9;
			} else {
				g.drawString(font, text("away"), x, y, 0xFF5E5A54, false);
				y += 9;
			}
			y += 2;
		}
	}

	private void person(GuiGraphics g, float partial) {
		int role = data.getInt("Role");
		CompoundTag task = data.getCompound("Task");
		g.drawString(font, Component.translatable("entity.lostworld.settler." + role), left + 9, top + 9, GOLD, false);
		if (minecraft.level != null && minecraft.level.getEntity(data.getInt("Settler")) instanceof Settler settler) {
			g.enableScissor(left + 8, top + 22, left + 78, top + HEIGHT - 34);
			InventoryScreen.renderEntityInInventoryFollowsMouse(g, left + 8, top + 26, left + 78, top + HEIGHT - 36, 48, 0.06F, left + 120, top + 60, settler);
			g.disableScissor();
		}
		int x = left + 86;
		int wide = WIDTH - 95;
		int y = lines(g, text("hello." + ROLES[role] + "." + Math.floorMod(data.getInt("Renown"), 3)), x, top + 24, wide, FADED) + 6;
		g.drawString(font, text("errand"), x, y, GOLD, false);
		y = lines(g, errand(task, false), x, y + 11, wide, INK) + 2;
		int have = task.getInt("Have");
		int need = task.getInt("Need");
		g.fill(x, y, x + wide, y + 5, 0xFF0C0D0E);
		g.fill(x, y, x + (int) (wide * Math.clamp((float) have / Math.max(1, need), 0, 1)), y + 5, have >= need ? 0xFF6FA84A : 0xFFE0A030);
		g.drawString(font, have + " / " + need, x, y + 8, have >= need ? GREEN : FADED, false);
		ItemStack marks = new ItemStack(Expedition.MARK);
		Component pay = text("pay", task.getInt("Pay"));
		g.renderItem(marks, left + WIDTH - 26, y + 6);
		g.drawString(font, pay, left + WIDTH - 29 - font.width(pay), y + 11, INK, false);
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
