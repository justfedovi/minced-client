package net.minced.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

public final class Ui {
	private static final Identifier SUNSET = MincedClient.id("textures/gui/sunset.png");

	public static void background(GuiGraphics g, int width, int height, int dim) {
		// заполняем весь экран, сохраняя пропорции 16:9
		int w = Math.max(width, height * 16 / 9 + 1);
		int h = Math.max(height, w * 9 / 16);
		g.blit(RenderPipelines.GUI_TEXTURED, SUNSET, (width - w) / 2, (height - h) / 2, 0, 0, w, h, w, h);
		if (dim > 0) g.fill(0, 0, width, height, dim << 24 | 0x0A0614);
	}

	/** Прямоугольник со скруглёнными углами. */
	public static void rounded(GuiGraphics g, int x, int y, int w, int h, int radius, int color) {
		int r = Math.min(radius, Math.min(w, h) / 2);
		for (int i = 0; i < r; i++) {
			double dy = r - i - 0.5;
			int inset = r - (int) Math.round(Math.sqrt(r * r - dy * dy));
			g.fill(x + inset, y + i, x + w - inset, y + i + 1, color);
			g.fill(x + inset, y + h - i - 1, x + w - inset, y + h - i, color);
		}
		g.fill(x, y + r, x + w, y + h - r, color);
	}

	public static void bigText(GuiGraphics g, Font font, String text, int centerX, int y, float scale, int color) {
		g.pose().pushMatrix();
		g.pose().translate(centerX, y);
		g.pose().scale(scale, scale);
		g.drawString(font, text, -font.width(text) / 2, 0, color, false);
		g.pose().popMatrix();
	}
}
