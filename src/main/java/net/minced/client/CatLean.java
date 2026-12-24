package net.minced.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.List;

/** Режим CatLean: все визуалы разом. */
public final class CatLean {
	public static final int COLOR = 0x20E0FF;
	public static boolean on;

	public static void toggle() {
		on = !on;
		if (on) MincedClient.effects = true;
		Island.show(on ? "CatLean включён" : "CatLean выключен");
	}

	/** Парящие в воздухе огоньки вокруг игрока. */
	public static void tick(Minecraft mc) {
		LocalPlayer player = mc.player;
		if (!on || player == null || mc.level == null || mc.isPaused()) return;
		for (int i = 0; i < 4; i++) {
			double x = player.getX() + (Math.random() - 0.5) * 24;
			double y = player.getY() + Math.random() * 8;
			double z = player.getZ() + (Math.random() - 0.5) * 24;
			mc.level.addParticle(new DustParticleOptions(i == 0 ? 0xFFFFFF : COLOR, 0.5f), x, y, z, 0, 0, 0);
		}
	}

	/** Крестики и звёздочки при ударе. */
	public static void hit(Entity entity) {
		Minecraft mc = Minecraft.getInstance();
		if (!on || mc.level == null) return;
		for (int i = 0; i < 12; i++) {
			double vx = (Math.random() - 0.5) * 0.6, vy = Math.random() * 0.4, vz = (Math.random() - 0.5) * 0.6;
			double y = entity.getY() + entity.getBbHeight() * 0.6;
			mc.level.addParticle(ParticleTypes.ENCHANTED_HIT, entity.getX(), y, entity.getZ(), vx, vy, vz);
			mc.level.addParticle(ParticleTypes.CRIT, entity.getX(), y, entity.getZ(), vx, vy, vz);
			mc.level.addParticle(ParticleTypes.FIREWORK, entity.getX(), y, entity.getZ(), vx / 2, vy / 2, vz / 2);
		}
	}

	/** Панели: эффекты зелий, клавиши и цель. */
	public static void render(GuiGraphics g) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (!on || player == null || mc.level == null) return;

		panel(g, 6, 30, "Клавиши", List.of("CatLean  H", "Небо  K", "Эффекты  J"));

		List<String> potions = new ArrayList<>();
		for (MobEffectInstance effect : player.getActiveEffects()) {
			potions.add(effect.getEffect().value().getDisplayName().getString() + " " + (effect.getAmplifier() + 1) + "  "
					+ MobEffectUtil.formatDuration(effect, 1, mc.level.tickRateManager().tickrate()).getString());
		}
		if (!potions.isEmpty()) panel(g, 6, 88, "Зелья", potions);

		LivingEntity target = Effects.target();
		if (target != null) {
			int x = g.guiWidth() - 126;
			Ui.rounded(g, x, 6, 120, 30, 6, 0xB0101018);
			g.drawString(mc.font, mc.font.plainSubstrByWidth(target.getName().getString(), 108), x + 6, 11, -1, true);
			float health = Math.max(0, Math.min(1, target.getHealth() / target.getMaxHealth()));
			g.fill(x + 6, 25, x + 114, 29, 0xFF303040);
			g.fill(x + 6, 25, x + 6 + (int) (108 * health), 29, 0xFF000000 | COLOR);
		}
	}

	private static void panel(GuiGraphics g, int x, int y, String title, List<String> lines) {
		Minecraft mc = Minecraft.getInstance();
		int width = mc.font.width(title);
		for (String line : lines) width = Math.max(width, mc.font.width(line));
		Ui.rounded(g, x, y, width + 14, 16 + lines.size() * 11, 6, 0x90101018);
		g.drawString(mc.font, title, x + 7, y + 4, 0xFF000000 | COLOR, true);
		for (int i = 0; i < lines.size(); i++) {
			g.drawString(mc.font, lines.get(i), x + 7, y + 15 + i * 11, -1, true);
		}
	}
}
