package net.minced.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

public final class Ui {
	private static final Identifier SUNSET = MincedClient.id("textures/gui/sunset.png");

	private Ui() {}

	public static void background(GuiGraphics g, int width, int height, int dim) {
		// заполняем весь экран, сохраняя пропорции 16:9
		int w = Math.max(width, height * 16 / 9 + 1);
		int h = Math.max(height, w * 9 / 16);
		g.blit(RenderPipelines.GUI_TEXTURED, SUNSET, (width - w) / 2, (height - h) / 2, 0, 0, w, h, w, h);
		if (dim > 0) g.fill(0, 0, width, height, (Mth.clamp(dim, 0, 255) << 24) | 0x06050A);
	}

	/**
	 * Скруглённый прямоугольник с субпиксельным сглаживанием (Anti-Aliasing) в стиле Expensive.
	 * Полностью убирает пиксельную «лесенку» на углах.
	 */
	public static void rounded(GuiGraphics g, int x, int y, int w, int h, int radius, int color) {
		if (w <= 0 || h <= 0) return;
		int baseAlpha = (color >>> 24) & 0xFF;
		if (baseAlpha == 0) return;

		int r = Math.min(radius, Math.min(w, h) / 2);
		if (r <= 0) {
			g.fill(x, y, x + w, y + h, color);
			return;
		}

		int rgb = color & 0x00FFFFFF;

		// Центральная прямоугольная часть без углов
		if (h > r * 2) {
			g.fill(x, y + r, x + w, y + h - r, color);
		}

		// Построчная отрисовка верхних и нижних скруглений с альфа-сглаживанием края
		for (int i = 0; i < r; i++) {
			double dy = r - i - 0.5;
			double exactDist = r - Math.sqrt(Math.max(0.0, r * r - dy * dy));
			int inset = (int) Math.floor(exactDist);
			double frac = 1.0 - (exactDist - inset); // Доля заполнения крайнего пикселя (от 0.0 до 1.0)

			int edgeAlpha = (int) Math.round(baseAlpha * Mth.clamp(frac, 0.0, 1.0));
			int edgeColor = (edgeAlpha << 24) | rgb;

			int topY = y + i;
			int botY = y + h - i - 1;

			// Если верхняя и нижняя строки не схлопнулись в одну при нечётной высоте
			if (topY <= botY) {
				// Сглаженные крайние пиксели (левый и правый)
				if (edgeAlpha > 0 && x + inset < x + w - inset) {
					g.fill(x + inset, topY, x + inset + 1, topY + 1, edgeColor);
					g.fill(x + w - inset - 1, topY, x + w - inset, topY + 1, edgeColor);

					if (topY != botY) {
						g.fill(x + inset, botY, x + inset + 1, botY + 1, edgeColor);
						g.fill(x + w - inset - 1, botY, x + w - inset, botY + 1, edgeColor);
					}
				}

				// Основная сплошная полоса между углами
				int innerLeft = x + inset + 1;
				int innerRight = x + w - inset - 1;
				if (innerLeft < innerRight) {
					g.fill(innerLeft, topY, innerRight, topY + 1, color);
					if (topY != botY) {
						g.fill(innerLeft, botY, innerRight, botY + 1, color);
					}
				}
			}
		}
	}

	/**
	 * Скруглённый прямоугольник с плавным градиентом (фирменный стиль Expensive для кнопок и полосок).
	 * @param horizontal true = слева направо, false = сверху вниз
	 */
	public static void roundedGradient(GuiGraphics g, int x, int y, int w, int h, int radius, int colorStart, int colorEnd, boolean horizontal) {
		if (w <= 0 || h <= 0) return;
		int r = Math.min(radius, Math.min(w, h) / 2);

		if (horizontal) {
			// Горизонтальный градиент с обрезкой по радиусу углов
			for (int col = 0; col < w; col++) {
				float t = w > 1 ? (float) col / (w - 1) : 0f;
				int c = lerpColor(colorStart, colorEnd, t);
				int baseAlpha = (c >>> 24) & 0xFF;
				if (baseAlpha == 0) continue;

				int topTrim = 0;
				double edgeFrac = 1.0;

				if (col < r) {
					double dx = r - col - 0.5;
					double exact = r - Math.sqrt(Math.max(0.0, r * r - dx * dx));
					topTrim = (int) Math.floor(exact);
					edgeFrac = 1.0 - (exact - topTrim);
				} else if (col >= w - r) {
					double dx = col - (w - r) + 0.5;
					double exact = r - Math.sqrt(Math.max(0.0, r * r - dx * dx));
					topTrim = (int) Math.floor(exact);
					edgeFrac = 1.0 - (exact - topTrim);
				}

				int y1 = y + topTrim;
				int y2 = y + h - topTrim;
				if (y1 < y2) {
					if (topTrim > 0 && edgeFrac < 0.99) {
						int edgeCol = ((int) (baseAlpha * edgeFrac) << 24) | (c & 0x00FFFFFF);
						g.fill(x + col, y1, x + col + 1, y1 + 1, edgeCol);
						if (y2 - 1 > y1) {
							g.fill(x + col, y2 - 1, x + col + 1, y2, edgeCol);
						}
						if (y1 + 1 < y2 - 1) {
							g.fill(x + col, y1 + 1, x + col + 1, y2 - 1, c);
						}
					} else {
						g.fill(x + col, y1, x + col + 1, y2, c);
					}
				}
			}
		} else {
			// Вертикальный градиент
			for (int row = 0; row < h; row++) {
				float t = h > 1 ? (float) row / (h - 1) : 0f;
				int c = lerpColor(colorStart, colorEnd, t);
				int baseAlpha = (c >>> 24) & 0xFF;
				if (baseAlpha == 0) continue;

				int sideTrim = 0;
				double edgeFrac = 1.0;

				if (row < r) {
					double dy = r - row - 0.5;
					double exact = r - Math.sqrt(Math.max(0.0, r * r - dy * dy));
					sideTrim = (int) Math.floor(exact);
					edgeFrac = 1.0 - (exact - sideTrim);
				} else if (row >= h - r) {
					double dy = row - (h - r) + 0.5;
					double exact = r - Math.sqrt(Math.max(0.0, r * r - dy * dy));
					sideTrim = (int) Math.floor(exact);
					edgeFrac = 1.0 - (exact - sideTrim);
				}

				int x1 = x + sideTrim;
				int x2 = x + w - sideTrim;
				if (x1 < x2) {
					if (sideTrim > 0 && edgeFrac < 0.99) {
						int edgeCol = ((int) (baseAlpha * edgeFrac) << 24) | (c & 0x00FFFFFF);
						g.fill(x1, y + row, x1 + 1, y + row + 1, edgeCol);
						if (x2 - 1 > x1) {
							g.fill(x2 - 1, y + row, x2, y + row + 1, edgeCol);
						}
						if (x1 + 1 < x2 - 1) {
							g.fill(x1 + 1, y + row, x2 - 1, y + row + 1, c);
						}
					} else {
						g.fill(x1, y + row, x2, y + row + 1, c);
					}
				}
			}
		}
	}

	/**
	 * Мягкое внешнее свечение (Bloom / Glow) или тень вокруг элемента в стиле Expensive.
	 * @param spread радиус рассеивания свечения в пикселях (обычно 4-8)
	 */
	public static void glow(GuiGraphics g, int x, int y, int w, int h, int radius, int spread, int color) {
		int maxAlpha = (color >>> 24) & 0xFF;
		if (maxAlpha == 0 || spread <= 0) return;
		int rgb = color & 0x00FFFFFF;

		for (int i = spread; i >= 1; i--) {
			float norm = 1f - (float) i / (spread + 1);
			// Квадратичное затухание для мягкого неонового ореола
			int layerAlpha = (int) (maxAlpha * (norm * norm) * 0.35f);
			if (layerAlpha > 0) {
				rounded(g, x - i, y - i, w + i * 2, h + i * 2, radius + i, (layerAlpha << 24) | rgb);
			}
		}
	}

	/**
	 * Готовый контейнер-карточка в стиле Expensive:
	 * мягкая тень + тёмная подложка + тонкая 1px обводка.
	 */
	public static void card(GuiGraphics g, int x, int y, int w, int h, int radius, int bgColor, int borderColor) {
		glow(g, x, y, w, h, radius, 5, 0x90000000);
		rounded(g, x - 1, y - 1, w + 2, h + 2, radius + 1, borderColor);
		rounded(g, x, y, w, h, radius, bgColor);
	}

	public static void bigText(GuiGraphics g, Font font, String text, int centerX, int y, float scale, int color) {
		g.pose().pushMatrix();
		g.pose().translate(centerX, y);
		g.pose().scale(scale, scale);
		g.drawString(font, text, -font.width(text) / 2, 0, color, false);
		g.pose().popMatrix();
	}

	public static int lerpColor(int c1, int c2, float t) {
		t = Mth.clamp(t, 0f, 1f);
		int a1 = (c1 >>> 24) & 0xFF, r1 = (c1 >> 16) & 0xFF, g1 = (c1 >> 8) & 0xFF, b1 = c1 & 0xFF;
		int a2 = (c2 >>> 24) & 0xFF, r2 = (c2 >> 16) & 0xFF, g2 = (c2 >> 8) & 0xFF, b2 = c2 & 0xFF;

		int a = (int) (a1 + (a2 - a1) * t);
		int r = (int) (r1 + (r2 - r1) * t);
		int g = (int) (g1 + (g2 - g1) * t);
		int b = (int) (b1 + (b2 - b1) * t);
		return (a << 24) | (r << 16) | (g << 8) | b;
	}
}
