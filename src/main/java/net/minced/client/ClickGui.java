package net.minced.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/** Меню с функциями (правый Shift). */
public class ClickGui extends Screen {
	private record Module(Supplier<String> name, String info, BooleanSupplier enabled, Runnable click) {}

	private static final int WIDTH = 190;
	private static final int ROW = 30;

	private final Screen parent;
	private final List<Module> modules = List.of(
			new Module(() -> "CatLean", "все визуалы разом", () -> CatLean.on, CatLean::toggle),
			new Module(() -> "Эффекты", "круги, шляпа, след, огонь", () -> MincedClient.effects,
					() -> MincedClient.effects = !MincedClient.effects),
			new Module(() -> "Небо: " + Sky.themeName(), "нажмите, чтобы сменить", () -> Sky.custom(), Sky::next),
			new Module(() -> "HUD", "ник, fps и время", () -> Hud.enabled, () -> Hud.enabled = !Hud.enabled));

	public ClickGui(Screen parent) {
		super(Component.literal(MincedClient.NAME));
		this.parent = parent;
	}

	private int left() {
		return (width - WIDTH) / 2;
	}

	private int top() {
		return (height - 30 - modules.size() * ROW) / 2;
	}

	private int row(double mx, double my) {
		for (int i = 0; i < modules.size(); i++) {
			int y = top() + 28 + i * ROW;
			if (mx >= left() + 6 && mx < left() + WIDTH - 6 && my >= y && my < y + ROW - 4) return i;
		}
		return -1;
	}

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
		g.fill(0, 0, width, height, 0x80000000);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
		super.render(g, mouseX, mouseY, delta);
		int x = left(), y = top();
		Ui.rounded(g, x, y, WIDTH, 32 + modules.size() * ROW, 10, 0xF0121218);
		Hud.star(g, x + 10, y + 8, 14, Sky.accent());
		g.drawString(font, "Visuals", x + 30, y + 11, -1, false);
		for (int i = 0; i < modules.size(); i++) {
			Module module = modules.get(i);
			boolean on = module.enabled.getAsBoolean();
			int ry = y + 28 + i * ROW;
			Ui.rounded(g, x + 6, ry, WIDTH - 12, ROW - 4, 6, row(mouseX, mouseY) == i ? 0xFF2A2A36 : 0xFF1C1C26);
			g.drawString(font, module.name.get(), x + 14, ry + 4, on ? Sky.accent() : 0xFFD0D0D8, false);
			g.drawString(font, module.info, x + 14, ry + 15, 0xFF808090, false);
			// переключатель
			int sx = x + WIDTH - 40;
			Ui.rounded(g, sx, ry + 7, 24, 12, 6, on ? Sky.accent() : 0xFF404050);
			Ui.rounded(g, on ? sx + 14 : sx + 2, ry + 9, 8, 8, 4, 0xFFFFFFFF);
		}
		Island.render(g);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		int i = row(event.x(), event.y());
		if (event.button() == 0 && i >= 0) {
			modules.get(i).click.run();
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
