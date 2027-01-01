package com.lostworld.client;

import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.lostworld.LostWorld;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

/**
 * The field journal: chapters, articles and pages described by assets/lostworld/guide/guide.json. Recipes are read from the
 * recipe book of the running game and animals are drawn live, so neither can go out of date.
 */
public class GuideScreen extends Screen {
	private static final ResourceLocation CONTENT = LostWorld.id("guide/guide.json");
	private static final ResourceLocation BACKGROUND = LostWorld.id("textures/gui/guide.png");
	private static final int WIDTH = 292;
	private static final int HEIGHT = 200;
	private static final int PAGE = 122;
	/** Nothing on a page may go below this line; the buttons are under it. */
	private static final int BOTTOM = HEIGHT - 21;
	private static final int ROWS = 9;
	/** Half the length and the height of each animal in blocks, so that a long one fits the page as well as a tall one. */
	private static final Map<String, float[]> REACH = Map.ofEntries(Map.entry("brachiosaurus", new float[] {15, 27}), Map.entry("diplodocus", new float[] {25, 15}), Map.entry("triceratops", new float[] {7.5F, 8}),
		Map.entry("stegosaurus", new float[] {8.5F, 9}), Map.entry("kentrosaurus", new float[] {5.4F, 5}), Map.entry("ankylosaurus", new float[] {9, 5}), Map.entry("iguanodon", new float[] {8.5F, 7}),
		Map.entry("pachycephalosaurus", new float[] {5.4F, 5.5F}), Map.entry("archaeopteryx", new float[] {0.85F, 1.2F}), Map.entry("tyrannosaur", new float[] {12, 11.4F}), Map.entry("baryonyx", new float[] {10.4F, 8}),
		Map.entry("dilophosaurus", new float[] {6.4F, 6}), Map.entry("guanlong", new float[] {4.4F, 4.1F}), Map.entry("dakotaraptor", new float[] {5, 5}), Map.entry("troodon", new float[] {2.7F, 3}),
		Map.entry("pteranodon", new float[] {10, 6}), Map.entry("mammoth", new float[] {7.6F, 7.8F}), Map.entry("ashfang", new float[] {14, 14}), Map.entry("rimecrest", new float[] {13, 13}), Map.entry("cryolophosaurus", new float[] {7.4F, 7}), Map.entry("leaellynasaura", new float[] {4.4F, 2.6F}),
		Map.entry("plesiosaur", new float[] {9, 4}), Map.entry("ichthyosaur", new float[] {3.4F, 2}), Map.entry("mosasaur", new float[] {15, 5}), Map.entry("harker", new float[] {5, 5}),
		Map.entry("dunkleosteus", new float[] {5.5F, 4}), Map.entry("archelon", new float[] {6.5F, 4}), Map.entry("giant_squid", new float[] {13, 6}), Map.entry("ammonite", new float[] {1.2F, 1.4F}), Map.entry("trilobite", new float[] {1, 0.8F}),
		Map.entry("smilodon", new float[] {4.2F, 4.2F}), Map.entry("cave_lion", new float[] {5, 4.6F}), Map.entry("woolly_rhino", new float[] {7, 6.4F}), Map.entry("giant_sloth", new float[] {7, 7.4F}), Map.entry("meganeura", new float[] {2.6F, 1.6F}),
		Map.entry("arthropleura", new float[] {7.5F, 2.6F}), Map.entry("quetzalcoatlus", new float[] {14, 9}), Map.entry("dimorphodon", new float[] {3.4F, 2}), Map.entry("stormcrest", new float[] {16, 10}),
		Map.entry("helicoprion", new float[] {6.4F, 5}), Map.entry("basilosaurus", new float[] {15, 4}), Map.entry("anomalocaris", new float[] {2, 1.2F}));
	private static final int INK = 0xFF3A2A1C;
	private static final int FADED = 0xFF8A6B45;
	private static final int ACCENT = 0xFFB4551A;

	private record Page(String type, String value) {
	}

	private record Entry(String id, ItemStack icon, List<Page> pages, String group) {
	}

	/** A page of the list of articles: a heading and the articles from one to another. */
	private record Column(String title, int from, int to) {
	}

	private record Chapter(String id, ItemStack icon, List<Entry> entries, List<Column> columns) {
		/** The first spread has room for one column beside the words about the chapter, each further one for two. */
		int spreads() {
			return 1 + columns.size() / 2;
		}
	}

	private record Spot(int x, int y, int w, int h, Runnable click, Component tip) {
	}

	private final List<Chapter> chapters = new ArrayList<>();
	private final List<Spot> spots = new ArrayList<>();
	private static int chapter = -1;
	private static int entry = -1;
	private static int spread;
	/** Every spread of the book in reading order: title, then each chapter with its articles. */
	private final List<int[]> order = new ArrayList<>();
	private LivingEntity model;
	private String modelId;
	private int left;
	private int top;
	private int age;
	private ItemStack hovered = ItemStack.EMPTY;

	public GuideScreen() {
		super(Component.translatable("item.lostworld.guide_book"));
	}

	/** Opens a given place in the book; used by the screenshot robot. */
	public static void openAt(int chapterIndex, int entryIndex, int spreadIndex) {
		chapter = chapterIndex;
		entry = entryIndex;
		spread = spreadIndex;
		open();
	}

	public static void open() {
		Minecraft.getInstance().setScreen(new GuideScreen());
	}

	private static ItemStack stack(String id) {
		return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));
	}

	@Override
	protected void init() {
		left = (width - WIDTH) / 2;
		top = (height - HEIGHT) / 2;
		if (!chapters.isEmpty()) {
			return;
		}
		try (Reader reader = minecraft.getResourceManager().openAsReader(CONTENT)) {
			for (JsonElement c : JsonParser.parseReader(reader).getAsJsonArray()) {
				JsonObject one = c.getAsJsonObject();
				List<Entry> entries = new ArrayList<>();
				for (JsonElement e : one.getAsJsonArray("entries")) {
					JsonObject article = e.getAsJsonObject();
					List<Page> pages = new ArrayList<>();
					for (JsonElement p : article.getAsJsonArray("pages")) {
						JsonArray pair = p.getAsJsonArray();
						pages.add(new Page(pair.get(0).getAsString(), pair.get(1).getAsString()));
					}
					entries.add(new Entry(article.get("id").getAsString(), stack(article.get("icon").getAsString()), pages, article.has("group") ? article.get("group").getAsString() : "articles"));
				}
				chapters.add(new Chapter(one.get("id").getAsString(), stack(one.get("icon").getAsString()), entries, columns(entries)));
			}
		} catch (java.io.IOException e) {
			throw new IllegalStateException("Missing " + CONTENT, e);
		}
		order.add(new int[] {-1, -1, 0});
		for (int c = 0; c < chapters.size(); c++) {
			for (int s = 0; s < chapters.get(c).spreads(); s++) {
				order.add(new int[] {c, -1, s});
			}
			for (int e = 0; e < chapters.get(c).entries().size(); e++) {
				for (int s = 0; s * 2 < chapters.get(c).entries().get(e).pages().size(); s++) {
					order.add(new int[] {c, e, s});
				}
			}
		}
		if (chapter >= chapters.size() || chapter >= 0 && entry >= chapters.get(chapter).entries().size()) {
			chapter = entry = -1;
			spread = 0;
		}
	}

	/** Nine articles to a page; a new group begins on a new page. */
	private static List<Column> columns(List<Entry> entries) {
		List<Column> columns = new ArrayList<>();
		int from = 0;
		for (int i = 1; i <= entries.size(); i++) {
			if (i == entries.size() || i - from == ROWS || !entries.get(i).group().equals(entries.get(from).group())) {
				columns.add(new Column(entries.get(from).group(), from, i));
				from = i;
			}
		}
		return columns;
	}

	private void go(int newChapter, int newEntry, int newSpread) {
		chapter = newChapter;
		entry = newEntry;
		spread = newSpread;
		minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1));
	}

	private int place() {
		for (int i = 0; i < order.size(); i++) {
			int[] at = order.get(i);
			if (at[0] == chapter && at[1] == entry && at[2] == spread) {
				return i;
			}
		}
		return 0;
	}

	/** Turns to the next or previous spread, across articles and chapters. */
	private boolean leaf(int by) {
		int to = Math.clamp(place() + by, 0, order.size() - 1);
		if (to == place()) {
			return false;
		}
		int[] at = order.get(to);
		go(at[0], at[1], at[2]);
		return true;
	}

	private static Component text(String key) {
		return Component.translatable("guide.lostworld." + key);
	}

	@Override
	public void tick() {
		age++;
		if (model != null) {
			model.tickCount++;
			if (model instanceof com.lostworld.entity.Winged flyer) {
				flyer.wings().beatBefore = flyer.wings().beat;
				flyer.wings().beat += 0.28F;
			}
		}
	}

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
		super.renderBackground(g, mouseX, mouseY, partial);
		g.blit(BACKGROUND, left, top, 0, 0, WIDTH, HEIGHT, 512, 256);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
		super.render(g, mouseX, mouseY, partial);
		spots.clear();
		hovered = ItemStack.EMPTY;
		int leftPage = left + 16;
		int rightPage = left + WIDTH / 2 + 8;
		bookmarks(g);
		if (chapter < 0) {
			title(g, text("title"), leftPage);
			body(g, text("intro"), leftPage, top + 34);
			title(g, text("contents"), rightPage);
			com.lostworld.world.SeasonNote season = Weather.note();
			if (season != null) {
				// What the wild is like today.
				small(g, Component.translatable("guide.lostworld.herds", text("many." + many(season.prey())), text("many." + many(season.hunters()))), leftPage, top + HEIGHT - 50, PAGE);
				small(g, Component.translatable("guide.lostworld.season", Component.translatable("event.lostworld." + Weather.event().id() + ".name")), leftPage, top + HEIGHT - 40, PAGE);
			}
			small(g, Component.translatable("guide.lostworld.progress", Journal.count(), Journal.total()), leftPage, top + HEIGHT - 30, PAGE);
			for (int i = 0; i < chapters.size(); i++) {
				int target = i;
				Chapter c = chapters.get(i);
				row(g, c.icon(), text(c.id()), rightPage, top + 32 + i * Math.min(19, 146 / chapters.size()), mouseX, mouseY, () -> go(target, -1, 0));
			}
		} else if (entry < 0) {
			Chapter c = chapters.get(chapter);
			if (spread == 0) {
				title(g, text(c.id()), leftPage);
				body(g, text(c.id() + ".about"), leftPage, top + 34);
				list(g, c, 0, rightPage, mouseX, mouseY);
			} else {
				list(g, c, spread * 2 - 1, leftPage, mouseX, mouseY);
				list(g, c, spread * 2, rightPage, mouseX, mouseY);
			}
		} else {
			Entry e = chapters.get(chapter).entries().get(entry);
			page(g, e, spread * 2, leftPage, mouseX, mouseY, partial);
			page(g, e, spread * 2 + 1, rightPage, mouseX, mouseY, partial);
		}
		buttons(g, mouseX, mouseY);
		for (Spot spot : spots) {
			if (spot.tip() != null && over(spot, mouseX, mouseY)) {
				g.renderTooltip(font, spot.tip(), mouseX, mouseY);
			}
		}
		if (!hovered.isEmpty()) {
			g.renderTooltip(font, hovered, mouseX, mouseY);
		}
	}

	private static int many(int percent) {
		return percent < 20 ? 0 : percent < 50 ? 1 : percent < 85 ? 2 : percent <= 105 ? 3 : 4;
	}

	private void list(GuiGraphics g, Chapter c, int number, int x, int mouseX, int mouseY) {
		if (number >= c.columns().size()) {
			return;
		}
		Column column = c.columns().get(number);
		title(g, text(column.title()), x);
		for (int i = column.from(); i < column.to(); i++) {
			int target = i;
			Entry e = c.entries().get(i);
			row(g, e.icon(), text(e.id()), x, top + 31 + (i - column.from()) * 16, mouseX, mouseY, () -> go(chapter, target, 0));
		}
	}

	/** Chapter tabs along the right edge. */
	private void bookmarks(GuiGraphics g) {
		for (int i = 0; i < chapters.size(); i++) {
			int target = i;
			int x = left + WIDTH - 4 + (i == chapter ? 3 : 0);
			int y = top + 8 + i * 21;
			g.fill(x, y, x + 22, y + 19, 0xFF2B1D12);
			g.fill(x, y + 1, x + 21, y + 18, i == chapter ? 0xFFD8843A : 0xFF8C5A33);
			g.renderItem(chapters.get(i).icon(), x + 2, y + 1);
			spots.add(new Spot(x, y, 22, 19, () -> go(target, -1, 0), text(chapters.get(i).id())));
		}
	}

	private void title(GuiGraphics g, Component title, int x) {
		Component bold = title.copy().withStyle(net.minecraft.ChatFormatting.BOLD);
		float size = Math.min(1, (float) PAGE / font.width(bold));
		g.pose().pushPose();
		g.pose().translate(x, top + 16 + (1 - size) * 4, 0);
		g.pose().scale(size, size, 1);
		g.drawString(font, bold, 0, 0, ACCENT, false);
		g.pose().popPose();
		g.fill(x, top + 27, x + PAGE, top + 28, 0x808A6B45);
	}

	private int body(GuiGraphics g, Component text, int x, int y) {
		// Russian runs long, so body text is a little smaller than the vanilla font.
		return fit(g, text, x, y, PAGE, top + BOTTOM - y, 0.8F);
	}

	private int small(GuiGraphics g, Component text, int x, int y, int wide) {
		return fit(g, text, x, y, wide, top + HEIGHT - y, 0.72F);
	}

	/** Writes text into a box and makes the letters smaller until the last line fits. Returns the y below the text. */
	private int fit(GuiGraphics g, Component text, int x, int y, int wide, int high, float size) {
		List<FormattedCharSequence> rows = font.split(text, (int) (wide / size));
		while (rows.size() * 10 * size > high && size > 0.4F) {
			size -= 0.04F;
			rows = font.split(text, (int) (wide / size));
		}
		g.pose().pushPose();
		g.pose().translate(x, y, 0);
		g.pose().scale(size, size, 1);
		for (int i = 0; i < rows.size(); i++) {
			g.drawString(font, rows.get(i), 0, i * 10, INK, false);
		}
		g.pose().popPose();
		return y + (int) (rows.size() * 10 * size);
	}

	private void row(GuiGraphics g, ItemStack icon, Component label, int x, int y, int mouseX, int mouseY, Runnable click) {
		Spot spot = new Spot(x, y, PAGE, 16, click, null);
		spots.add(spot);
		boolean over = over(spot, mouseX, mouseY);
		if (over) {
			g.fill(x - 2, y - 1, x + PAGE, y + 16, 0x30B4551A);
		}
		g.renderItem(icon, x, y);
		g.pose().pushPose();
		g.pose().translate(x + 20, y + 5, 0);
		float size = Math.min(1, (PAGE - 20F) / font.width(label));
		g.pose().scale(size, size, 1);
		g.drawString(font, label, 0, 0, over ? ACCENT : INK, false);
		g.pose().popPose();
	}

	private void page(GuiGraphics g, Entry e, int index, int x, int mouseX, int mouseY, float partial) {
		if (index == 0) {
			title(g, text(e.id()), x);
		}
		if (index >= e.pages().size()) {
			return;
		}
		Page page = e.pages().get(index);
		int y = top + (index == 0 ? 34 : 18);
		switch (page.type()) {
			case "text" -> body(g, text(page.value()), x, y);
			case "entity" -> entity(g, page.value(), x, y, partial);
			case "recipe" -> {
				String[] ids = page.value().split(",");
				int pitch = Math.min(80, (top + BOTTOM - y) / ids.length);
				for (int i = 0; i < ids.length; i++) {
					recipe(g, ids[i], x, y + i * pitch, mouseX, mouseY);
				}
			}
			case "items" -> {
				// "item=text key" pairs, one under another.
				String[] pairs = page.value().split(",");
				int share = (top + BOTTOM - y) / pairs.length;
				for (String pair : pairs) {
					String[] kv = pair.split("=");
					ItemStack stack = stack(kv[0]);
					item(g, stack, x, y, mouseX, mouseY);
					int end = fit(g, text(kv[1]), x + 20, y + 1, PAGE - 20, Math.max(16, share - 3), 0.72F);
					y = Math.max(end, y + 18) + 4;
				}
			}
			default -> throw new IllegalStateException("Unknown page " + page.type());
		}
	}

	private void item(GuiGraphics g, ItemStack stack, int x, int y, int mouseX, int mouseY) {
		g.renderItem(stack, x, y);
		g.renderItemDecorations(font, stack, x, y);
		if (mouseX >= x && mouseY >= y && mouseX < x + 16 && mouseY < y + 16) {
			hovered = stack;
		}
	}

	private void recipe(GuiGraphics g, String id, int x, int y, int mouseX, int mouseY) {
		RecipeHolder<?> holder = minecraft.level.getRecipeManager().byKey(ResourceLocation.parse(id)).orElse(null);
		if (holder == null) {
			return;
		}
		ItemStack result = holder.value().getResultItem(minecraft.level.registryAccess());
		small(g, result.getHoverName(), x + 2, y, PAGE);
		int gridY = y + 11;
		List<Ingredient> parts = holder.value().getIngredients();
		boolean crafting = holder.value() instanceof CraftingRecipe;
		int columns = holder.value() instanceof ShapedRecipe shaped ? shaped.getWidth() : crafting ? 3 : 1;
		int cells = crafting ? 9 : 1;
		for (int i = 0; i < cells; i++) {
			int cx = x + 4 + i % 3 * 19;
			int cy = gridY + i / 3 * 19 + (crafting ? 0 : 19);
			g.fill(cx - 1, cy - 1, cx + 17, cy + 17, 0x608A6B45);
			g.fill(cx, cy, cx + 16, cy + 16, 0x50FFF3D8);
		}
		for (int i = 0; i < parts.size(); i++) {
			ItemStack[] options = parts.get(i).getItems();
			if (options.length > 0) {
				item(g, options[age / 20 % options.length], x + 4 + i % columns * 19, gridY + i / columns * 19 + (crafting ? 0 : 19), mouseX, mouseY);
			}
		}
		g.drawString(font, "→", x + 68, gridY + 23, FADED, false);
		if (!crafting) {
			item(g, new ItemStack(net.minecraft.world.item.Items.FURNACE), x + 40, gridY + 19, mouseX, mouseY);
		}
		g.fill(x + 85, gridY + 15, x + 111, gridY + 41, 0x808A6B45);
		g.fill(x + 86, gridY + 16, x + 110, gridY + 40, 0x70FFF3D8);
		item(g, result, x + 90, gridY + 20, mouseX, mouseY);
	}

	private void entity(GuiGraphics g, String id, int x, int y, float partial) {
		if (!id.equals(modelId)) {
			modelId = id;
			model = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(id)).create(minecraft.level) instanceof LivingEntity living ? living : null;
		}
		if (model == null) {
			return;
		}
		int bottom = top + HEIGHT - 24;
		g.fill(x, y, x + PAGE, bottom, 0x288A6B45);
		float turn = (age + partial) * 0.02F;
		// Long bodies need as much room as tall ones.
		float[] reach = REACH.getOrDefault(id.substring(id.indexOf(':') + 1), new float[] {Math.max(model.getBbHeight() * 0.62F, model.getBbWidth() * 1.9F), model.getBbHeight()});
		float size = Math.min(PAGE * 0.52F / reach[0], (bottom - y - 22) / (reach[1] * 1.15F));
		model.setYRot(0);
		model.yBodyRot = model.yBodyRotO = 180;
		model.yHeadRot = model.yHeadRotO = 180;
		g.enableScissor(x, y, x + PAGE, bottom);
		Quaternionf pose = new Quaternionf().rotateZ((float) Math.PI).rotateX(0.2F).rotateY(turn);
		// Lifted off the page, or the far end of a long body would sink into the paper.
		g.pose().pushPose();
		g.pose().translate(0, 0, 160);
		InventoryScreen.renderEntityInInventory(g, x + PAGE / 2F, y + (bottom - 12 - y) * 0.5F, size, new Vector3f(0, reach[1] / 2, 0), pose, null, model);
		g.pose().popPose();
		g.disableScissor();
		small(g, Component.translatable("guide.lostworld.health", (int) model.getMaxHealth()), x + 4, bottom - 9, PAGE);
		if (Journal.known(id.substring(id.indexOf(':') + 1))) {
			small(g, text("studied").copy().withStyle(net.minecraft.ChatFormatting.DARK_GREEN), x + 4, y + 3, PAGE);
		} else {
			small(g, text("unstudied").copy().withStyle(net.minecraft.ChatFormatting.DARK_GRAY), x + 4, y + 3, PAGE - 6);
		}
	}

	private void buttons(GuiGraphics g, int mouseX, int mouseY) {
		int y = top + HEIGHT - 17;
		if (entry >= 0) {
			button(g, "↩", left + 34 + (int) (font.width(Component.literal("« ").append(text("start"))) * 0.8F) + 10, y, mouseX, mouseY, () -> go(chapter, -1, 0), text("back"));
		}
		if (chapter >= 0) {
			label(g, Component.literal("« ").append(text("start")), left + 34, y, mouseX, mouseY, () -> go(-1, -1, 0));
		}
		int here = place();
		if (here > 0) {
			button(g, "◀", left + 18, y, mouseX, mouseY, () -> leaf(-1), null);
		}
		if (here < order.size() - 1) {
			button(g, "▶", left + WIDTH - 28, y, mouseX, mouseY, () -> leaf(1), null);
		}
		String number = here + 1 + " / " + order.size();
		small(g, Component.literal(number), left + WIDTH - 34 - (int) (font.width(number) * 0.72F), y + 1, PAGE);
	}

	/** A worded button at the bottom of the left page. */
	private void label(GuiGraphics g, Component text, int x, int y, int mouseX, int mouseY, Runnable click) {
		float size = 0.8F;
		int wide = (int) (font.width(text) * size);
		Spot spot = new Spot(x - 3, y - 3, wide + 6, 13, click, null);
		spots.add(spot);
		boolean over = over(spot, mouseX, mouseY);
		g.fill(x - 3, y - 3, x + wide + 3, y + 10, over ? 0x50B4551A : 0x288A6B45);
		g.pose().pushPose();
		g.pose().translate(x, y + 0.5F, 0);
		g.pose().scale(size, size, 1);
		g.drawString(font, text, 0, 0, over ? ACCENT : INK, false);
		g.pose().popPose();
	}

	private void button(GuiGraphics g, String sign, int x, int y, int mouseX, int mouseY, Runnable click, Component tip) {
		Spot spot = new Spot(x - 3, y - 3, 14, 14, click, tip);
		spots.add(spot);
		g.drawString(font, sign, x, y, over(spot, mouseX, mouseY) ? ACCENT : FADED, false);
	}

	private static boolean over(Spot s, double x, double y) {
		return x >= s.x() && y >= s.y() && x < s.x() + s.w() && y < s.y() + s.h();
	}

	@Override
	public boolean mouseClicked(double x, double y, int button) {
		if (button == 1 && chapter >= 0) {
			go(entry < 0 ? -1 : chapter, -1, 0);
			return true;
		}
		for (Spot spot : List.copyOf(spots)) {
			if (over(spot, x, y)) {
				spot.click().run();
				return true;
			}
		}
		return super.mouseClicked(x, y, button);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double dx, double dy) {
		if (dy != 0) {
			leaf(dy > 0 ? -1 : 1);
		}
		return true;
	}

	@Override
	public boolean keyPressed(int key, int scan, int modifiers) {
		if (minecraft.options.keyInventory.matches(key, scan)) {
			onClose();
			return true;
		}
		switch (key) {
			case GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_PAGE_DOWN, GLFW.GLFW_KEY_D -> {
				leaf(1);
				return true;
			}
			case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_PAGE_UP, GLFW.GLFW_KEY_A -> {
				leaf(-1);
				return true;
			}
			case GLFW.GLFW_KEY_HOME -> {
				go(-1, -1, 0);
				return true;
			}
			default -> {
			}
		}
		return super.keyPressed(key, scan, modifiers);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
