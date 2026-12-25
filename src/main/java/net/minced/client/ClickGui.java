package net.minced.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.Arrays;
import java.util.List;

/** Меню функций (правый Shift): четыре колонки и кнопки внизу. */
public class ClickGui extends Screen {
	private static final int COLUMN = 108;
	private static final int GAP = 6;
	private static final int ROW = 16;
	private static final int HEADER = 22;

	private final Screen parent;
	private final long opened = System.currentTimeMillis();
	private float scale = 1;

	public ClickGui(Screen parent) {
		super(Component.literal(MincedClient.NAME));
		this.parent = parent;
	}

	private static List<Feature> features(Feature.Group group) {
		return Arrays.stream(Feature.values()).filter(f -> f.group == group).toList();
	}

	private static int rows() {
		int max = 0;
		for (Feature.Group group : Feature.Group.values()) max = Math.max(max, features(group).size());
		return max;
	}

	private int menuWidth() {
		return Feature.Group.values().length * (COLUMN + GAP) - GAP;
	}

	private int menuHeight() {
		return HEADER + rows() * ROW + 6 + 26;
	}

	private int left() {
		return (int) ((width / scale - menuWidth()) / 2);
	}

	private int top() {
		return (int) ((height / scale - menuHeight()) / 2);
	}

	@Override
	protected void init() {
		// на маленьком окне меню уменьшается, чтобы влезть целиком
		scale = Math.min(1, Math.min((width - 8f) / menuWidth(), (height - 8f) / menuHeight()));
	}

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
		g.fill(0, 0, width, height, 0x90050309);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
		super.render(g, mouseX, mouseY, delta);
		double mx = mouseX / scale, my = mouseY / scale;
		float open = Math.min(1, (System.currentTimeMillis() - opened) / 220f);
		int slide = (int) ((1 - open) * (1 - open) * 24);

		g.pose().pushMatrix();
		g.pose().scale(scale, scale);
		int x = left(), y = top() + slide;
		for (Feature.Group group : Feature.Group.values()) {
			int cx = x + group.ordinal() * (COLUMN + GAP);
			Ui.rounded(g, cx, y, COLUMN, HEADER + rows() * ROW + 6, 9, 0xE816121F);
			g.drawString(font, group.title, cx + 9, y + 7, -1, false);
			g.fill(cx + 9, y + 18, cx + COLUMN - 9, y + 19, Sky.accent());
			List<Feature> list = features(group);
			for (int i = 0; i < list.size(); i++) {
				Feature f = list.get(i);
				int ry = y + HEADER + i * ROW;
				if (mx >= cx && mx < cx + COLUMN && my >= ry && my < ry + ROW) {
					Ui.rounded(g, cx + 3, ry + 1, COLUMN - 6, ROW - 1, 5, 0x40FFFFFF);
				}
				g.drawString(font, f.title, cx + 9, ry + 4, f.on ? -1 : 0xFF6E6A7C, false);
				if (f.on) Ui.rounded(g, cx + COLUMN - 12, ry + 6, 5, 5, 2, Sky.accent());
			}
		}
		int by = y + HEADER + rows() * ROW + 12;
		button(g, x, by, "CatLean: " + (CatLean.on ? "вкл" : "выкл"), mx, my);
		button(g, x + menuWidth() / 2 + 3, by, "Небо: " + Sky.themeName(), mx, my);
		g.pose().popMatrix();
		Island.render(g);
	}

	private void button(GuiGraphics g, int x, int y, String text, double mx, double my) {
		int w = menuWidth() / 2 - 3;
		boolean over = mx >= x && mx < x + w && my >= y && my < y + 20;
		Ui.rounded(g, x, y, w, 20, 8, over ? 0xF0332A48 : 0xE816121F);
		g.drawCenteredString(font, text, x + w / 2, y + 6, Sky.accent());
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() != 0) return super.mouseClicked(event, doubleClick);
		double mx = event.x() / scale, my = event.y() / scale;
		int x = left(), y = top();
		for (Feature.Group group : Feature.Group.values()) {
			int cx = x + group.ordinal() * (COLUMN + GAP);
			List<Feature> list = features(group);
			for (int i = 0; i < list.size(); i++) {
				int ry = y + HEADER + i * ROW;
				if (mx >= cx && mx < cx + COLUMN && my >= ry && my < ry + ROW) {
					list.get(i).on = !list.get(i).on;
					// пока включён CatLean, не перезаписываем сохранённые настройки
					if (!CatLean.on) Feature.save();
					return true;
				}
			}
		}
		int by = y + HEADER + rows() * ROW + 12;
		if (my >= by && my < by + 20) {
			if (mx >= x && mx < x + menuWidth() / 2.0 - 3) CatLean.toggle();
			else if (mx >= x + menuWidth() / 2.0 + 3 && mx < x + menuWidth()) Sky.next();
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == GLFW.GLFW_KEY_RIGHT_SHIFT) {
			onClose();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void onClose() {
		minecraft.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
