package net.minced.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** «Островок» уведомлений вверху экрана: плавно выезжает и прячется. */
public final class Island {
	private static final long DURATION = 2600;
	private static String text = "";
	private static long start;

	public static void show(String message) {
		text = message;
		start = System.currentTimeMillis();
	}

	public static void render(GuiGraphics g) {
		long age = System.currentTimeMillis() - start;
		if (age >= DURATION || !Feature.NOTIFICATIONS.on) return;
		float open = Math.min(1, Math.min(age, DURATION - age) / 250f);
		open = 1 - (1 - open) * (1 - open);
		Minecraft mc = Minecraft.getInstance();
		int full = mc.font.width(text) + 36;
		int w = 20 + (int) ((full - 20) * open);
		int x = (g.guiWidth() - w) / 2;
		int y = -22 + (int) (52 * open) - 22;
		Ui.rounded(g, x, y + 22, w, 20, 10, 0xE0101018);
		if (open > 0.9f) {
			Hud.star(g, x + 9, y + 26, 12, Sky.accent());
			g.drawString(mc.font, text, x + 27, y + 28, -1, false);
		}
	}
}
