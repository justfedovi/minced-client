package net.minced.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.LevelSummary;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Миры карточками. */
public class WorldsScreen extends Screen {
	private static final int CARD = 56;
	private static final int GAP = 14;
	private static final int[] COLORS = {0xFF4E9A48, 0xFF2F7F8F, 0xFF8A5A3C, 0xFF5B4B9A, 0xFFA8485C};

	private final Screen parent;
	private List<LevelSummary> worlds = new ArrayList<>();
	private int page;

	public WorldsScreen(Screen parent) {
		super(Component.literal("Одиночная игра"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		try {
			LevelStorageSource source = minecraft.getLevelSource();
			source.loadLevelSummaries(source.findLevelCandidates()).thenAcceptAsync(list -> {
				List<LevelSummary> sorted = new ArrayList<>(list);
				sorted.sort(Comparator.comparingLong(LevelSummary::getLastPlayed).reversed());
				worlds = sorted;
			}, minecraft);
		} catch (Exception e) {
			Island.show("Не удалось прочитать список миров");
		}
	}

	private int columns() {
		return Math.max(2, Math.min(5, (width - 40) / (CARD + GAP)));
	}

	private int perPage() {
		return columns() * Math.max(1, (height - 100) / (CARD + 26));
	}

	/** Карточки: сначала миры страницы, затем «Новый мир». */
	private int shown() {
		return Math.max(0, Math.min(perPage() - 1, worlds.size() - page * (perPage() - 1))) + 1;
	}

	private int cardX(int i) {
		int cols = Math.min(columns(), shown());
		return (width - cols * CARD - (cols - 1) * GAP) / 2 + (i % columns()) * (CARD + GAP);
	}

	private int cardY(int i) {
		return 52 + (i / columns()) * (CARD + 26);
	}

	private int card(double mx, double my) {
		for (int i = 0; i < shown(); i++) {
			if (mx >= cardX(i) && mx < cardX(i) + CARD && my >= cardY(i) && my < cardY(i) + CARD) return i;
		}
		return -1;
	}

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
		Ui.background(g, width, height, 140);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
		super.render(g, mouseX, mouseY, delta);
		Ui.bigText(g, font, "Одиночная игра", width / 2, 14, 1.6f, 0xFFFFFFFF);
		g.drawCenteredString(font, "Колесо мыши — листать, Esc — назад", width / 2, 32, 0xA0FFFFFF);
		for (int i = 0; i < shown(); i++) {
			boolean create = i == shown() - 1;
			boolean over = card(mouseX, mouseY) == i;
			int x = cardX(i);
			int y = cardY(i) - (over ? 3 : 0);
			LevelSummary world = create ? null : worlds.get(page * (perPage() - 1) + i);
			if (over) Ui.rounded(g, x - 2, y - 2, CARD + 4, CARD + 4, 14, 0xFFFFFFFF);
			Ui.rounded(g, x, y, CARD, CARD, 12,
					create ? 0x60FFFFFF : COLORS[Math.floorMod(world.getLevelId().hashCode(), COLORS.length)]);
			String big = create ? "+" : world.getLevelName().isEmpty() ? "?"
					: world.getLevelName().substring(0, world.getLevelName().offsetByCodePoints(0, 1));
			Ui.bigText(g, font, big, x + CARD / 2, y + 17, 3, 0xFFFFFFFF);
			String name = create ? "Новый мир" : font.plainSubstrByWidth(world.getLevelName(), CARD + GAP - 4);
			g.drawCenteredString(font, name, x + CARD / 2, cardY(i) + CARD + 6, 0xFFFFFFFF);
		}
		int bottom = height - 24;
		Ui.rounded(g, width / 2 - 70, bottom - 6, 140, 20, 10, 0x60FFFFFF);
		g.drawCenteredString(font, "Управление мирами", width / 2, bottom, 0xFFFFFFFF);
		Island.render(g);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == 0) {
			int i = card(event.x(), event.y());
			if (i >= 0) {
				if (i == shown() - 1) {
					CreateWorldScreen.openFresh(minecraft, () -> minecraft.setScreen(this));
				} else {
					LevelSummary world = worlds.get(page * (perPage() - 1) + i);
					if (world.isDisabled()) {
						minecraft.setScreen(new SelectWorldScreen(this));
					} else {
						minecraft.createWorldOpenFlows().openWorld(world.getLevelId(), () -> minecraft.setScreen(this));
					}
				}
				return true;
			}
			if (Math.abs(event.x() - width / 2.0) < 70 && event.y() >= height - 30 && event.y() < height - 10) {
				minecraft.setScreen(new SelectWorldScreen(this));
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		int last = Math.max(0, (worlds.size() - 1) / Math.max(1, perPage() - 1));
		page = Math.max(0, Math.min(last, page - (int) Math.signum(scrollY)));
		return true;
	}

	@Override
	public void onClose() {
		minecraft.setScreen(parent);
	}
}
