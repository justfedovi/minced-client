package net.minced.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Игровой HUD в стиле Expensive Client: Watermark, Keybinds, Potions, Inventory и TargetHUD. */
public final class Hud {
	public static final Identifier STAR = MincedClient.id("textures/gui/star.png");
	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

	// Состояния плавных анимаций для TargetHUD
	private static float smoothHealth = 1f;
	private static float damageTrail = 1f;
	private static float targetAnim = 0f;
	private static LivingEntity lastTarget = null;
	private static long lastFrame = System.nanoTime();

	private Hud() {}

	public static void render(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (player == null || mc.level == null || mc.options.hideGui || mc.getDebugOverlay().showDebugScreen()) return;

		long now = System.nanoTime();
		float dt = Mth.clamp((now - lastFrame) / 1_000_000_000f, 0.001f, 0.05f);
		lastFrame = now;

		HandFire.render(g);
		if (Feature.TOP_BAR.on) bar(g, mc);

		int y = 32;
		if (Feature.KEYBINDS.on) {
			y = panel(g, y, "Keybinds", List.of(
					new Entry("ClickGui", "R-Shift"),
					new Entry("CatLean", "H"),
					new Entry("Sky Theme", "K"),
					new Entry("Effects", "J")
			));
		}
		if (Feature.POTIONS.on) {
			List<Entry> potions = new ArrayList<>();
			for (MobEffectInstance effect : player.getActiveEffects()) {
				String name = effect.getEffect().value().getDisplayName().getString() + " " + (effect.getAmplifier() + 1);
				String time = MobEffectUtil.formatDuration(effect, 1, mc.level.tickRateManager().tickrate()).getString();
				potions.add(new Entry(name, time));
			}
			if (!potions.isEmpty()) {
				y = panel(g, y, "Potions", potions);
			}
		}
		if (Feature.INVENTORY.on) {
			inventory(g, mc, player, y);
		}

		// Плавное появление и исчезновение TargetHUD
		LivingEntity currentTarget = Feature.TARGET_HP.on ? Effects.target() : null;
		if (currentTarget != null) {
			lastTarget = currentTarget;
			targetAnim = lerp(targetAnim, 1f, dt * 14f);
		} else {
			targetAnim = lerp(targetAnim, 0f, dt * 12f);
			if (targetAnim < 0.02f) lastTarget = null;
		}

		if (lastTarget != null && targetAnim > 0.02f) {
			target(g, mc, lastTarget, targetAnim, dt);
		}

		Island.render(g);
	}

	/** Фирменный Watermark Expensive: блок логотипа со свечением + капсула с информацией. */
	private static void bar(GuiGraphics g, Minecraft mc) {
		int accent = Sky.accent();
		int accentBright = Ui.lerpColor(accent, 0xFFFFFFFF, 0.4f);

		String user = mc.getUser().getName();
		String where = mc.hasSingleplayerServer() || mc.getCurrentServer() == null
				? "Singleplayer" : mc.getCurrentServer().ip;
		String fps = mc.getFps() + " FPS";
		String clock = LocalTime.now().format(TIME);

		// 1. Левый квадратный блок со звездой и мягким неоновым ореолом
		Ui.glow(g, 6, 6, 20, 20, 6, 4, withAlpha(accent, 90));
		Ui.card(g, 6, 6, 20, 20, 6, 0xE6100E17, withAlpha(accent, 140));
		star(g, 9, 9, 14, accentBright);

		// 2. Правая информационная плашка
		String sep = "  •  ";
		String fullText = user + sep + where + sep + fps + sep + clock;
		int textW = mc.font.width(fullText);
		int boxW = textW + 16;

		Ui.card(g, 30, 6, boxW, 20, 6, 0xE6100E17, 0xB02A2738);
		// Тонкая акцентная линия сверху плашки
		Ui.roundedGradient(g, 36, 6, boxW - 12, 1, 0, accent, accentBright, true);

		int curX = 38;
		curX = drawSegment(g, mc, user, curX, 12, 0xFFFFFFFF);
		curX = drawSegment(g, mc, sep, curX, 12, 0xFF6B667D);
		curX = drawSegment(g, mc, where, curX, 12, 0xFFD5D0E6);
		curX = drawSegment(g, mc, sep, curX, 12, 0xFF6B667D);
		curX = drawSegment(g, mc, fps, curX, 12, accentBright);
		curX = drawSegment(g, mc, sep, curX, 12, 0xFF6B667D);
		drawSegment(g, mc, clock, curX, 12, 0xFFB5B0C7);
	}

	private static int drawSegment(GuiGraphics g, Minecraft mc, String text, int x, int y, int color) {
		g.drawString(mc.font, text, x, y, color, false);
		return x + mc.font.width(text);
	}

	private record Entry(String left, String right) {}

	/** Стильная карточка для Keybinds и Potions с выравниванием значений по правому краю. */
	private static int panel(GuiGraphics g, int y, String title, List<Entry> entries) {
		Minecraft mc = Minecraft.getInstance();
		int accent = Sky.accent();
		int accentBright = Ui.lerpColor(accent, 0xFFFFFFFF, 0.35f);

		int width = mc.font.width(title) + 24;
		for (Entry e : entries) {
			int lineW = mc.font.width(e.left) + mc.font.width(e.right) + 18;
			width = Math.max(width, lineW);
		}

		int headerH = 17;
		int height = headerH + 4 + entries.size() * 12;

		Ui.card(g, 6, y, width + 12, height, 7, 0xE2100E17, 0xB02A2738);
		// Подложка шапки
		Ui.rounded(g, 8, y + 2, width + 8, headerH - 2, 5, 0xF0171422);
		// Акцентный индикатор слева от заголовка
		Ui.rounded(g, 11, y + 5, 2, 9, 1, accentBright);
		g.drawString(mc.font, title, 16, y + 5, 0xFFFFFFFF, false);

		for (int i = 0; i < entries.size(); i++) {
			Entry e = entries.get(i);
			int rowY = y + headerH + 3 + i * 12;
			g.drawString(mc.font, e.left, 12, rowY, 0xFFD2CEE0, false);

			int rightW = mc.font.width(e.right);
			g.drawString(mc.font, e.right, 6 + width + 6 - rightW, rowY, accentBright, false);
		}

		return y + height + 6;
	}

	/** Карточка инвентаря в стиле Expensive. */
	private static void inventory(GuiGraphics g, Minecraft mc, LocalPlayer player, int y) {
		int accent = Sky.accent();
		int w = 9 * 17 + 10;
		int h = 17 + 3 * 17 + 6;

		Ui.card(g, 6, y, w, h, 7, 0xE2100E17, 0xB02A2738);
		Ui.rounded(g, 8, y + 2, w - 4, 15, 5, 0xF0171422);
		Ui.rounded(g, 11, y + 5, 2, 9, 1, accent);
		g.drawString(mc.font, "Inventory", 16, y + 5, 0xFFFFFFFF, false);

		for (int slot = 9; slot < 36; slot++) {
			ItemStack stack = player.getInventory().getItem(slot);
			if (stack.isEmpty()) continue;
			int x = 11 + (slot - 9) % 9 * 17;
			int itemY = y + 19 + (slot - 9) / 9 * 17;
			g.renderItem(stack, x, itemY);
			g.renderItemDecorations(mc.font, stack, x, itemY);
		}
	}

	/** TargetHUD в стиле Expensive: аватарка цели, плавная полоска HP, след урона и свечение. */
	private static void target(GuiGraphics g, Minecraft mc, LivingEntity target, float anim, float dt) {
		int accent = Sky.accent();
		int accentBright = Ui.lerpColor(accent, 0xFFFFFFFF, 0.45f);

		float rawHp = Mth.clamp(target.getHealth() / Math.max(1f, target.getMaxHealth()), 0f, 1f);
		smoothHealth = lerp(smoothHealth, rawHp, dt * 14f);
		// След урона плавно догоняет текущее здоровье (фирменный эффект Expensive)
		if (damageTrail < smoothHealth) {
			damageTrail = smoothHealth;
		} else {
			damageTrail = lerp(damageTrail, smoothHealth, dt * 4.5f);
		}

		int boxW = 142;
		int boxH = 38;
		int x = g.guiWidth() / 2 + 22;
		int y = g.guiHeight() / 2 + 16 + (int) ((1f - anim) * 8f);
		int alpha = (int) (255 * anim);

		Ui.glow(g, x, y, boxW, boxH, 8, 5, withAlpha(accent, (int) (55 * anim)));
		Ui.card(g, x, y, boxW, boxH, 8, withAlpha(0x100E17, (int) (0xEC * anim)), withAlpha(0x2A2738, (int) (0xD0 * anim)));

		// Аватарка игрока или стилизованный бейдж для моба
		int headX = x + 6;
		int headY = y + 6;
		int headSize = 26;
		Ui.rounded(g, headX - 1, headY - 1, headSize + 2, headSize + 2, 6, withAlpha(accent, (int) (160 * anim)));
		Ui.rounded(g, headX, headY, headSize, headSize, 5, withAlpha(0x1A1726, alpha));

		boolean drewFace = false;
		if (target instanceof Player p && mc.getConnection() != null) {
			PlayerInfo info = mc.getConnection().getPlayerInfo(p.getUUID());
			if (info != null) {
				PlayerFaceRenderer.draw(g, info.getSkin(), headX + 1, headY + 1, headSize - 2);
				drewFace = true;
			}
		}
		if (!drewFace) {
			star(g, headX + 5, headY + 5, 16, withAlpha(accentBright, alpha));
		}

		// Имя цели и точное значение HP
		int contentX = headX + headSize + 7;
		int contentW = boxW - (headSize + 19);

		String hpText = String.format("%.1f", target.getHealth());
		int hpTextW = mc.font.width(hpText);
		String name = mc.font.plainSubstrByWidth(target.getName().getString(), contentW - hpTextW - 4);

		g.drawString(mc.font, name, contentX, y + 7, withAlpha(0xFFFFFF, alpha), false);
		g.drawString(mc.font, hpText, contentX + contentW - hpTextW, y + 7, withAlpha(accentBright, alpha), false);

		// Полоска здоровья (фон + след урона + градиент HP)
		int barY = y + 21;
		int barH = 8;
		Ui.rounded(g, contentX, barY, contentW, barH, 3, withAlpha(0x1E1B2B, alpha));

		if (damageTrail > 0.01f) {
			int trailW = Math.max(4, (int) (contentW * damageTrail));
			Ui.rounded(g, contentX, barY, trailW, barH, 3, withAlpha(0xFF4B5C, (int) (135 * anim)));
		}

		if (smoothHealth > 0.01f) {
			int hpW = Math.max(4, (int) (contentW * smoothHealth));
			Ui.roundedGradient(g, contentX, barY, hpW, barH, 3,
					withAlpha(accent, alpha),
					withAlpha(accentBright, alpha),
					true);
		}
	}

	public static void star(GuiGraphics g, int x, int y, int size, int color) {
		g.blit(RenderPipelines.GUI_TEXTURED, STAR, x, y, 0, 0, size, size, size, size, color);
	}

	private static float lerp(float current, float target, float speed) {
		return current + (target - current) * Mth.clamp(speed, 0f, 1f);
	}

	private static int withAlpha(int rgb, int alpha) {
