package com.lostworld.client;

import com.lostworld.LostWorld;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

/** One page of the diary of the last expedition. */
public class PageScreen extends Screen {
	private static final ResourceLocation PAPER = LostWorld.id("textures/gui/page.png");
	private static final int WIDTH = 176;
	private static final int HEIGHT = 208;
	private static final int INK = 0xFF3B2C20;
	private static final int FADED = 0xFF7D6446;
	private final int page;
	private final Component way;

	public PageScreen(int page, Component way) {
		super(Component.translatable("gui.lostworld.page." + page));
		this.page = page;
		this.way = way;
	}

	public static void open(int page, Component way) {
		Minecraft.getInstance().setScreen(new PageScreen(page, way));
	}

	@Override
	protected void init() {
		addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose()).bounds(width / 2 - 50, Math.min(height - 24, (height + HEIGHT) / 2 - 6), 100, 20).build());
	}

	@Override
	public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		super.renderBackground(graphics, mouseX, mouseY, partialTick);
		graphics.blit(PAPER, (width - WIDTH) / 2, top(), 0, 0, WIDTH, HEIGHT, WIDTH, HEIGHT);
	}

	private int top() {
		return Math.max(2, (height - HEIGHT) / 2 - 12);
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		super.render(graphics, mouseX, mouseY, partialTick);
		int left = (width - WIDTH) / 2 + 20;
		int wide = WIDTH - 38;
		int y = top() + 16;
		graphics.drawString(font, title, left, y, INK, false);
		graphics.fill(left, y + 11, left + wide, y + 12, 0x60000000 | FADED & 0xFFFFFF);
		y += 17;
		for (FormattedCharSequence line : font.split(FormattedText.of(Component.translatable("gui.lostworld.page." + page + ".text").getString()), wide)) {
			graphics.drawString(font, line, left, y, INK, false);
			y += 9;
		}
		y += 5;
		for (FormattedCharSequence line : font.split(way, wide)) {
			graphics.drawString(font, line, left, y, 0xFF9A3B1C, false);
			y += 9;
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
