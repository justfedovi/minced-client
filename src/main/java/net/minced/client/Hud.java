package net.minced.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public final class Hud {
	public static final Identifier STAR = MincedClient.id("textures/gui/star.png");
	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

	public static void render(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (player == null || mc.level == null || mc.options.hideGui || mc.getDebugOverlay().showDebugScreen()) return;

		HandFire.render(g);
		if (Feature.TOP_BAR.on) bar(g, mc);

		int y = 30;
		if (Feature.KEYBINDS.on) {
			y = panel(g, y, "Клавиши", List.of("Меню  R-Shift", "CatLean  H", "Небо  K", "Эффекты  J"));
		}
		if (Feature.POTIONS.on) {
			List<String> potions = new ArrayList<>();
			for (MobEffectInstance effect : player.getActiveEffects()) {
				potions.add(effect.getEffect().value().getDisplayName().getString() + " " + (effect.getAmplifier() + 1)
						+ "  " + MobEffectUtil.formatDuration(effect, 1, mc.level.tickRateManager().tickrate()).getString());
			}
			if (!potions.isEmpty()) y = panel(g, y, "Зелья", potions);
		}
		if (Feature.INVENTORY.on) inventory(g, mc, player, y);

		LivingEntity target = Effects.target();
		if (Feature.TARGET_HP.on && target != null) target(g, mc, target);
		Island.render(g);
	}

	private static void bar(GuiGraphics g, Minecraft mc) {
		String where = mc.hasSingleplayerServer() || mc.getCurrentServer() == null
				? "singleplayer" : mc.getCurrentServer().ip;
		String text = mc.getUser().getName() + "   " + where + "   "
				+ mc.getFps() + " fps   " + LocalTime.now().format(TIME);

		Ui.rounded(g, 6, 6, 18, 18, 6, 0xB0101018);
		star(g, 8, 8, 14, -1);
		int width = mc.font.width(text) + 14;
		Ui.rounded(g, 28, 6, width, 18, 6, 0xB0101018);
		g.fill(34, 23, 22 + width, 24, Sky.accent());
		g.drawString(mc.font, text, 35, 11, -1, true);
	}

	private static int panel(GuiGraphics g, int y, String title, List<String> lines) {
		Minecraft mc = Minecraft.getInstance();
		int width = mc.font.width(title);
		for (String line : lines) width = Math.max(width, mc.font.width(line));
		int height = 16 + lines.size() * 11;
		Ui.rounded(g, 6, y, width + 14, height, 6, 0x90101018);
		g.drawString(mc.font, title, 13, y + 4, Sky.accent(), true);
		for (int i = 0; i < lines.size(); i++) g.drawString(mc.font, lines.get(i), 13, y + 15 + i * 11, -1, true);
		return y + height + 4;
	}

	private static void inventory(GuiGraphics g, Minecraft mc, LocalPlayer player, int y) {
		Ui.rounded(g, 6, y, 9 * 17 + 8, 3 * 17 + 8, 6, 0x90101018);
		for (int slot = 9; slot < 36; slot++) {
			ItemStack stack = player.getInventory().getItem(slot);
			if (stack.isEmpty()) continue;
			int x = 10 + (slot - 9) % 9 * 17;
			int itemY = y + 4 + (slot - 9) / 9 * 17;
			g.renderItem(stack, x, itemY);
			g.renderItemDecorations(mc.font, stack, x, itemY);
		}
	}

	private static void target(GuiGraphics g, Minecraft mc, LivingEntity target) {
		int x = g.guiWidth() / 2 + 20;
		int y = g.guiHeight() / 2 + 14;
		Ui.rounded(g, x, y, 120, 30, 8, 0xC0101018);
		g.drawString(mc.font, mc.font.plainSubstrByWidth(target.getName().getString(), 108), x + 6, y + 5, -1, true);
		float health = Math.max(0, Math.min(1, target.getHealth() / target.getMaxHealth()));
		Ui.rounded(g, x + 6, y + 19, 108, 5, 2, 0xFF303040);
		if (health > 0) Ui.rounded(g, x + 6, y + 19, Math.max(4, (int) (108 * health)), 5, 2, Sky.accent());
	}

	public static void star(GuiGraphics g, int x, int y, int size, int color) {
		g.blit(RenderPipelines.GUI_TEXTURED, STAR, x, y, 0, 0, size, size, size, size, color);
	}
}
