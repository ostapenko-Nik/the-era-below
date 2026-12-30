package com.lostworld.client;

import com.lostworld.entity.Bond;
import com.lostworld.entity.Dinosaur;
import com.lostworld.entity.Genes;
import com.lostworld.entity.PetOrder;
import com.lostworld.entity.Pteranodon;
import com.lostworld.entity.Seat;
import com.lostworld.entity.Skill;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import org.joml.Quaternionf;
import org.joml.Vector3f;

/** All about one tame animal: how it is, what it wears, what it can do, and what it should do now. */
class PetScreen extends Screen {
	private static final int WIDTH = 252;
	private static final int HEIGHT = 176;
	private static final int INK = 0xFFEBDDC2;
	private static final int FADED = 0xFFA08C70;
	private final Dinosaur dino;
	private int left;
	private int top;
	private Button stay;
	private Button bags;
	private Button strip;
	private Button page;
	/** Turned over to the family side. */
	private boolean line;

	PetScreen(Dinosaur dino) {
		super(dino.getDisplayName());
		this.dino = dino;
	}

	private static Component text(String key, Object... values) {
		return Component.translatable("gui.lostworld.pet." + key, values);
	}

	private void order(int order) {
		ClientPlayNetworking.send(new PetOrder(dino.getId(), order));
	}

	@Override
	protected void init() {
		left = (width - WIDTH) / 2;
		top = (height - HEIGHT) / 2;
		int y = top + HEIGHT - 26;
		stay = addRenderableWidget(Button.builder(Component.empty(), button -> order(PetOrder.STAY)).bounds(left + 8, y, 76, 18).build());
		bags = addRenderableWidget(Button.builder(text("bags"), button -> order(PetOrder.BAGS)).bounds(left + 88, y, 76, 18).build());
		strip = addRenderableWidget(Button.builder(text("strip"), button -> order(PetOrder.STRIP)).bounds(left + 168, y, 76, 18).build());
		if (dino.breeds()) {
			page = addRenderableWidget(Button.builder(text(line ? "about" : "line"), button -> {
				line = !line;
				button.setMessage(text(line ? "about" : "line"));
			}).bounds(left + 8, top + HEIGHT - 48, 84, 14).build());
		}
		tick();
	}

	@Override
	public void tick() {
		if (!dino.isAlive() || dino.isRemoved() || minecraft.player.distanceTo(dino) > 12 + dino.getBbWidth()) {
			onClose();
			return;
		}
		Bond bond = dino.bond();
		stay.setMessage(text(bond.stays() ? "come" : dino instanceof Pteranodon ? "rest" : "stay"));
		bags.active = bond.wears(Bond.BAGS);
		strip.active = bond.wears(Bond.SADDLE | Bond.BAGS | Bond.ARMOR);
	}

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
		renderTransparentBackground(g);
		g.fill(left, top, left + WIDTH, top + HEIGHT, 0xF0171310);
		g.fill(left + 1, top + 1, left + WIDTH - 1, top + HEIGHT - 1, 0xFF6B4A2C);
		g.fill(left + 3, top + 3, left + WIDTH - 3, top + HEIGHT - 3, 0xF0241B14);
		g.fill(left + 8, top + 22, left + 92, top + HEIGHT - (dino.breeds() ? 50 : 32), 0xFF15110D);
	}

	private void bar(GuiGraphics g, Component label, float share, int color, int y, String value) {
		int x = left + 100;
		g.drawString(font, label, x, y, FADED, false);
		g.drawString(font, value, left + WIDTH - 9 - font.width(value), y, INK, false);
		g.fill(x, y + 10, left + WIDTH - 9, y + 14, 0xFF0E0B08);
		g.fill(x, y + 10, x + (int) ((WIDTH - 109) * Math.clamp(share, 0, 1)), y + 14, color);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
		super.render(g, mouseX, mouseY, partial);
		Bond bond = dino.bond();
		g.drawString(font, title, left + 9, top + 9, 0xFFFFB347, false);
		Component kind = dino.hasCustomName() ? dino.getType().getDescription() : Component.empty();
		g.drawString(font, kind, left + WIDTH - 9 - font.width(kind), top + 9, FADED, false);

		g.enableScissor(left + 8, top + 22, left + 92, top + HEIGHT - (dino.breeds() ? 50 : 32));
		float size = 74 / Math.max(dino.getBbHeight() * 1.25F, dino.getBbWidth() * 3.4F);
		float turn = (dino.tickCount + partial) * 0.012F;
		float yaw = dino.yBodyRot;
		float before = dino.yBodyRotO;
		float head = dino.yHeadRot;
		float headBefore = dino.yHeadRotO;
		dino.yBodyRot = dino.yBodyRotO = dino.yHeadRot = dino.yHeadRotO = 180;
		InventoryScreen.renderEntityInInventory(g, left + 50, top + (dino.breeds() ? 77 : 86), size, new Vector3f(0, dino.getBbHeight() / 2, 0), new Quaternionf().rotateZ((float) Math.PI).rotateX(0.18F).rotateY(turn), null, dino);
		dino.yBodyRot = yaw;
		dino.yBodyRotO = before;
		dino.yHeadRot = head;
		dino.yHeadRotO = headBefore;
		g.disableScissor();

		int y = top + 24;
		if (line) {
			family(g, y);
			return;
		}
		bar(g, text("health"), dino.getHealth() / dino.getMaxHealth(), 0xFFC43C2C, y, (int) Math.ceil(dino.getHealth()) + " / " + (int) dino.getMaxHealth());
		bar(g, text("trust"), bond.trust() / 100F, 0xFFE0A030, y + 19, bond.trust() + " / 100");
		if (bond.growth() < 100) {
			bar(g, text("growth"), bond.growth() / 100F, 0xFF6FA84A, y + 38, bond.growth() + " %");
		} else if (Seat.of(dino.getType()) != null && !(dino instanceof Pteranodon)) {
			int[] pieces = {Bond.SADDLE, Bond.BAGS, Bond.ARMOR};
			int[] needs = {Bond.SADDLE_TRUST, Bond.BAGS_TRUST, Bond.ARMOR_TRUST};
			String[] names = {"saddle", "pack", "armor"};
			for (int i = 0; i < 3; i++) {
				boolean on = bond.wears(pieces[i]);
				boolean may = bond.trust() >= needs[i];
				Component line = Component.literal(on ? "■ " : "□ ").append(text(names[i]));
				g.drawString(font, line, left + 100, y + 39 + i * 10, on ? 0xFF9CCB62 : may ? INK : FADED, false);
				Component state = on ? text("on") : may ? text("may") : text("needs", needs[i]);
				g.drawString(font, state, left + WIDTH - 9 - font.width(state), y + 39 + i * 10, on ? 0xFF9CCB62 : FADED, false);
			}
		}
		Skill skill = Skill.of(dino.getType());
		if (skill != null) {
			float small = 0.8F;
			String id = skill.name().toLowerCase(java.util.Locale.ROOT);
			g.drawString(font, text("skill").copy().append(" ").append(text("skill." + id)), left + 100, y + 73, 0xFFFFB347, false);
			g.pose().pushPose();
			g.pose().translate(left + 100, y + 84, 0);
			g.pose().scale(small, small, 1);
			int row = 0;
			for (FormattedCharSequence line : font.split(text("skill." + id + ".about"), (int) ((WIDTH - 109) / small))) {
				g.drawString(font, line, 0, row++ * 10, INK, false);
			}
			g.pose().popPose();
		}
	}

	/** Where it comes from and what it was born with. */
	private void family(GuiGraphics g, int y) {
		Genes genes = dino.genes();
		Bond bond = dino.bond();
		String[] names = {"vigor", "might", "pace", "build"};
		int[] gifts = {genes.vigor(), genes.might(), genes.pace(), genes.build()};
		int[] colors = {0xFFC43C2C, 0xFFE0A030, 0xFF58A8C8, 0xFF6FA84A};
		for (int i = 0; i < 4; i++) {
			int x = left + 100;
			int row = y + i * 12;
			g.drawString(font, line(names[i]), x, row, FADED, false);
			for (int k = 0; k < Genes.BEST; k++) {
				int at = left + WIDTH - 9 - (Genes.BEST - k) * 11;
				g.fill(at, row + 1, at + 9, row + 7, k < gifts[i] ? colors[i] : 0xFF0E0B08);
			}
		}
		row(g, "coat", line(genes.mutation() == Genes.Mutation.NONE || genes.mutation() == Genes.Mutation.GIANT ? (genes.mutation() == Genes.Mutation.GIANT ? "mutation.giant" : "coat." + genes.coat()) : "mutation." + genes.mutation().id()), y + 52, INK);
		row(g, "nature", line("temper." + genes.temper().id()), y + 63, INK);
		row(g, "born", genes.generation() > 0 ? line("generation", genes.generation()) : line(bond.hatched() ? "found" : "wild"), y + 74, INK);
		if (!bond.father().isEmpty()) {
			String both = bond.father() + " + " + bond.mother();
			if (font.width(both) <= WIDTH - 109) {
				g.drawString(font, both, left + 100, y + 85, INK, false);
			} else {
				g.drawString(font, font.plainSubstrByWidth(bond.father(), WIDTH - 109), left + 100, y + 85, INK, false);
				g.drawString(font, font.plainSubstrByWidth("+ " + bond.mother(), WIDTH - 109), left + 100, y + 95, INK, false);
			}
		}
		row(g, "arena", line("rank", bond.rank(), com.lostworld.entity.Arena.BEST), y + 107, bond.rank() >= com.lostworld.entity.Arena.BEST ? 0xFFFFD24A : INK);
	}

	private static Component line(String key, Object... values) {
		return Component.translatable("gui.lostworld.line." + key, values);
	}

	private void row(GuiGraphics g, String key, Component value, int y, int color) {
		g.drawString(font, line(key), left + 100, y, FADED, false);
		g.drawString(font, value, left + WIDTH - 9 - font.width(value), y, color, false);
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
