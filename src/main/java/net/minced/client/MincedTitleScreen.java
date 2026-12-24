package net.minced.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerSkinWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Главное меню: приветствие, экран блокировки с часами, затем круглые кнопки. */
public class MincedTitleScreen extends Screen {
	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.forLanguageTag("ru"));
	private static final String[] ICONS = {"▶", "☰", "★", "⚙", "✖"};
	private static final String[] LABELS = {"Одиночная игра", "Сетевая игра", "Visuals", "Настройки", "Выйти"};
	private static final int SIZE = 30;
	private static final int GAP = 10;

	private static long greetingStart;
	private static boolean unlocked;
	private static long unlockedAt;
	private PlayerSkinWidget model;

	public MincedTitleScreen() {
		super(Component.literal(MincedClient.NAME));
	}

	@Override
	protected void init() {
		int modelHeight = Math.min(110, height / 2);
		model = new PlayerSkinWidget(60, modelHeight, minecraft.getEntityModels(),
				minecraft.getSkinManager().createLookup(minecraft.getGameProfile(), false));
		model.setPosition(width - 70, height - modelHeight - 10);
		model.visible = unlocked;
		addRenderableWidget(model);
	}

	private long greetingAge() {
		// отсчёт начинается, когда пропал красный экран загрузки
		if (greetingStart == 0 && minecraft.getOverlay() == null) greetingStart = System.currentTimeMillis();
		return greetingStart == 0 ? 0 : System.currentTimeMillis() - greetingStart;
	}

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
		Ui.background(g, width, height, unlocked ? 60 : 0);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
		super.render(g, mouseX, mouseY, delta);
		long age = greetingAge();
		int cx = width / 2;
		if (age < 2200) {
			int alpha = (int) (255 * Math.max(0.02f, Math.min(1, Math.min(age, 2200 - age) / 600f)));
			Ui.bigText(g, font, "Здравствуйте, " + minecraft.getUser().getName(), cx, height / 2 - 10, 2,
					alpha << 24 | 0xFFFFFF);
			return;
		}
		LocalDateTime now = LocalDateTime.now();
		if (!unlocked) {
			g.drawCenteredString(font, DATE.format(now), cx, height / 4 - 4, 0xFFFFFFFF);
			Ui.bigText(g, font, TIME.format(now), cx, height / 4 + 10, 4, 0xFFFFFFFF);
			int pulse = 120 + (int) (100 * Math.abs(Math.sin(System.currentTimeMillis() / 600.0)));
			g.drawCenteredString(font, "Нажмите, чтобы разблокировать", cx, height - 30, pulse << 24 | 0xFFFFFF);
		} else {
			float open = Math.min(1, (System.currentTimeMillis() - unlockedAt) / 300f);
			int slide = (int) ((1 - open) * (1 - open) * 30);
			g.drawCenteredString(font, DATE.format(now), cx, 14, 0xFFFFFFFF);
			Ui.bigText(g, font, TIME.format(now), cx, 26, 2.5f, 0xFFFFFFFF);
			for (int i = 0; i < ICONS.length; i++) {
				boolean over = button(mouseX, mouseY) == i;
				int x = buttonX(i);
				int y = height / 2 - SIZE / 2 + slide - (over ? 3 : 0);
				Ui.rounded(g, x, y, SIZE, SIZE, SIZE / 2, over ? 0xF0FFFFFF : 0x70FFFFFF);
				Ui.bigText(g, font, ICONS[i], x + SIZE / 2, y + 9, 1.5f, over ? 0xFF4A2860 : 0xFFFFFFFF);
				if (over) g.drawCenteredString(font, LABELS[i], cx, height / 2 + SIZE, 0xFFFFFFFF);
			}
		}
		Island.render(g);
	}

	private int buttonX(int i) {
		int total = ICONS.length * SIZE + (ICONS.length - 1) * GAP;
		return (width - total) / 2 + i * (SIZE + GAP);
	}

	private int button(double mx, double my) {
		for (int i = 0; i < ICONS.length; i++) {
			if (mx >= buttonX(i) && mx < buttonX(i) + SIZE && my >= height / 2 - SIZE / 2 - 3 && my < height / 2 + SIZE / 2) {
				return i;
			}
		}
		return -1;
	}

	private void unlock() {
		unlocked = true;
		unlockedAt = System.currentTimeMillis();
		model.visible = true;
		Island.show("Добро пожаловать в " + MincedClient.NAME);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == 0 && greetingAge() >= 2200) {
			if (!unlocked) {
				unlock();
				return true;
			}
			switch (button(event.x(), event.y())) {
				case 0 -> minecraft.setScreen(new WorldsScreen(this));
				case 1 -> minecraft.setScreen(new JoinMultiplayerScreen(this));
				case 2 -> minecraft.setScreen(new ClickGui(this));
				case 3 -> minecraft.setScreen(new OptionsScreen(this, minecraft.options));
				case 4 -> minecraft.stop();
				default -> {
					return super.mouseClicked(event, doubleClick);
				}
			}
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (!unlocked && greetingAge() >= 2200) {
			unlock();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return false;
	}
}
