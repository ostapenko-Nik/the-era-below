package com.lostworld.client;

import com.lostworld.Glacier;
import com.lostworld.world.FateNote;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** The Heart asks what is to become of the ice. Nothing happens until one of the two answers has been pressed twice. */
public class FateScreen extends Screen {
	private static final int CARD = 176;
	private static final int TALL = 176;
	private static final int GAP = 12;
	private final BlockPos heart;
	private final Button[] answers = new Button[2];
	private int sure = -1;

	public FateScreen(BlockPos heart) {
		super(Component.translatable("gui.lostworld.fate"));
		this.heart = heart;
	}

	private int left(int i) {
		return width / 2 + (i == 0 ? -CARD - GAP / 2 : GAP / 2);
	}

	private int top() {
		return Math.max(48, (height - TALL) / 2 + 6);
	}

	private static String name(int i) {
		return i == 0 ? "keep" : "melt";
	}

	@Override
	protected void init() {
		for (int i = 0; i < 2; i++) {
			int which = i;
			answers[i] = addRenderableWidget(Button.builder(label(i), button -> press(which)).bounds(left(i) + 10, top() + TALL - 28, CARD - 20, 20).build());
		}
	}

	private Component label(int i) {
		return Component.translatable("gui.lostworld.fate." + (sure == i ? "sure" : name(i)));
	}

	private void press(int i) {
		if (sure == i) {
			ClientPlayNetworking.send(new FateNote(heart, i == 1));
			onClose();
			return;
		}
		sure = i;
		answers[0].setMessage(label(0));
		answers[1].setMessage(label(1));
	}

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		super.renderBackground(g, mouseX, mouseY, partialTick);
		for (int i = 0; i < 2; i++) {
			int x = left(i);
			int y = top();
			int edge = i == 0 ? 0xFF7FC8E8 : 0xFFF09A48;
			g.fill(x - 1, y - 1, x + CARD + 1, y + TALL + 1, edge);
			g.fillGradient(x, y, x + CARD, y + TALL, i == 0 ? 0xF0142638 : 0xF0321A12, i == 0 ? 0xF0223E54 : 0xF04E2C16);
		}
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		super.render(g, mouseX, mouseY, partialTick);
		g.drawCenteredString(font, title, width / 2, top() - 34, 0xFFF4EAD2);
		g.drawCenteredString(font, Component.translatable("gui.lostworld.fate.once"), width / 2, top() - 20, 0xFFB8AA90);
		Item[] gifts = {Glacier.WINTER_HEART, Glacier.LIVING_EMBER};
		for (int i = 0; i < 2; i++) {
			int x = left(i) + 10;
			int y = top() + 8;
			g.renderItem(new ItemStack(gifts[i]), x, y);
			g.drawString(font, Component.translatable("gui.lostworld.fate." + name(i)), x + 22, y + 4, i == 0 ? 0xFFBDE8FA : 0xFFFFC98A);
			y += 24;
			for (FormattedCharSequence line : font.split(Component.translatable("gui.lostworld.fate." + name(i) + ".about"), CARD - 20)) {
				g.drawString(font, line, x, y, 0xFFE8E0D0, false);
				y += 10;
			}
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
