package net.minced.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public final class Hud {
	public static final Identifier STAR = MincedClient.id("textures/gui/star.png");
	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

	public static boolean enabled = true;

	public static void render(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.options.hideGui || mc.getDebugOverlay().showDebugScreen()) return;

		if (enabled) bar(g, mc);
		CatLean.render(g);
		Island.render(g);
		HandFire.render(g);
	}

	private static void bar(GuiGraphics g, Minecraft mc) {
		String where = mc.hasSingleplayerServer() || mc.getCurrentServer() == null
				? "singleplayer" : mc.getCurrentServer().ip;
		String text = mc.getUser().getName() + "   " + where + "   "
				+ mc.getFps() + " fps   " + LocalTime.now().format(TIME);

		g.fill(6, 6, 24, 24, 0x80101020);
		star(g, 8, 8, 14, -1);
		int width = mc.font.width(text) + 14;
		g.fill(28, 6, 28 + width, 24, 0x80101020);
		g.fill(28, 23, 28 + width, 24, Sky.accent());
		g.drawString(mc.font, text, 35, 11, -1, true);
	}

	public static void star(GuiGraphics g, int x, int y, int size, int color) {
		g.blit(RenderPipelines.GUI_TEXTURED, STAR, x, y, 0, 0, size, size, size, size, color);
	}
}
