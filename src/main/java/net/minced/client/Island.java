package net.minced.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** Dynamic Island в стиле Expensive Client: пружинный морфинг, неоновое свечение и прогресс-бар. */
public final class Island {
	private static final long DURATION = 2800;
	private static String text = "";
	private static long start;

	private Island() {}

	public static void show(String message) {
		text = message;
		start = System.currentTimeMillis();
	}

	public static void render(GuiGraphics g) {
		long age = System.currentTimeMillis() - start;
		if (age >= DURATION || !Feature.NOTIFICATIONS.on || text.isEmpty()) return;

		Minecraft mc = Minecraft.getInstance();
		int accent = Sky.accent();
		int accentBright = Ui.lerpColor(accent, 0xFFFFFFFF, 0.45f);

		// Раздельные фазы появления и скрытия для максимально плавной физики
		float inProgress = Mth.clamp(age / 320f, 0f, 1f);
		float outProgress = Mth.clamp((DURATION - age) / 280f, 0f, 1f);

		float slide = age < DURATION / 2 ? easeOutBack(inProgress) : easeInCubic(outProgress);
		float expand = age < DURATION / 2
				? easeOutCubic(Mth.clamp((age - 70f) / 280f, 0f, 1f))
				: easeInCubic(Mth.clamp((DURATION - age - 40f) / 240f, 0f, 1f));
		float textAlpha = Mth.clamp((expand - 0.55f) / 0.45f, 0f, 1f);

		int h = 22;
		int fullW = mc.font.width(text) + 38;
		int w = h + (int) ((fullW - h) * expand);

		int x = (g.guiWidth() - w) / 2;
		int y = (int) (-26 + 38 * slide);

		int alpha = (int) (255 * Mth.clamp(slide, 0f, 1f));
		if (alpha <= 4) return;

		// 1. Внешнее мягкое акцентное свечение и основная стеклянная капсула
		Ui.glow(g, x, y, w, h, 11, 5, withAlpha(accent, (int) (65 * Mth.clamp(slide, 0f, 1f))));
		Ui.card(g, x, y, w, h, 11,
				withAlpha(0x100E17, (int) (0xEE * Mth.clamp(slide, 0f, 1f))),
				withAlpha(accent, (int) (130 * Mth.clamp(slide, 0f, 1f))));

		// 2. Левая круглая подложка под звезду
		Ui.rounded(g, x + 3, y + 3, 16, 16, 8, withAlpha(0x1B1726, alpha));
		Hud.star(g, x + 5, y + 5, 12, withAlpha(accentBright, alpha));

		// 3. Плавное появление текста уведомления без резких скачков
		if (textAlpha > 0.02f) {
			int txtAlpha = (int) (255 * textAlpha);
			int textOffsetX = (int) ((1f - textAlpha) * 6f);
			g.drawString(mc.font, text, x + 25 + textOffsetX, y + 7, withAlpha(0xFFFFFF, txtAlpha), false);
		}

		// 4. Тонкая градиентная полоска оставшегося времени внизу капсулы
		if (expand > 0.7f) {
			float lifeLeft = 1f - Mth.clamp((float) age / DURATION, 0f, 1f);
			int barMaxW = w - 22;
			int barW = (int) (barMaxW * lifeLeft);
			if (barW > 2) {
				int barAlpha = (int) (210 * textAlpha);
				Ui.roundedGradient(g, x + 11, y + h - 2, barW, 1, 0,
						withAlpha(accent, barAlpha),
						withAlpha(accentBright, barAlpha),
						true);
			}
		}
	}

	private static float easeOutCubic(float t) {
		float f = 1f - Mth.clamp(t, 0f, 1f);
		return 1f - f * f * f;
	}

	private static float easeInCubic(float t) {
		t = Mth.clamp(t, 0f, 1f);
		return t * t * t;
	}

	private static float easeOutBack(float t) {
		t = Mth.clamp(t, 0f, 1f);
		float c1 = 1.55f;
		float c3 = c1 + 1f;
		return 1f + c3 * (float) Math.pow(t - 1f, 3) + c1 * (float) Math.pow(t - 1f, 2);
	}

	private static int withAlpha(int rgb, int alpha) {
		return (Mth.clamp(alpha, 0, 255) << 24) | (rgb & 0x00FFFFFF);
	}
}
