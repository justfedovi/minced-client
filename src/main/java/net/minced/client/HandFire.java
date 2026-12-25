package net.minced.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;

/** Неоновое пламя на руках в стиле Expensive Client (от 1-го и 3-го лица). */
public final class HandFire {

	private HandFire() {}

	/** Рисуется на HUD поверх рук от первого лица. */
	public static void render(GuiGraphics g) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (!Feature.HAND_FIRE.active() || player == null || player.isInvisible()
				|| !mc.options.getCameraType().isFirstPerson()) return;

		float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
		boolean rightMain = player.getMainArm() == HumanoidArm.RIGHT;
		float swing = (float) Math.sin(player.getAttackAnim(partial) * Math.PI);

		// Лёгкое смещение пламени при ходьбе для живости
		float walkSway = (float) Math.sin(player.walkAnimation.position(partial) * 0.7f)
				* player.walkAnimation.speed(partial) * 8f;

		flame(g, rightMain, swing, walkSway);

		// Вторая рука подсвечивается, если в ней есть предмет
		if (!player.getOffhandItem().isEmpty()) {
			flame(g, !rightMain, 0f, -walkSway * 0.6f);
		}
	}

	private static void flame(GuiGraphics g, boolean right, float swing, float sway) {
		int w = g.guiWidth();
		int h = g.guiHeight();
		float side = right ? 1f : -1f;

		float baseX = w * (0.5f + side * (0.295f - swing * 0.13f)) + sway;
		float baseY = h * (0.91f - swing * 0.09f);
		float time = (System.currentTimeMillis() % 1_000_000L) / 1000f;

		int accent = Sky.accent() & 0xFFFFFF;
		int brightAccent = Draw.brighten(0xFF000000 | accent, 0.5f) & 0xFFFFFF;

		// 1. Мягкое базовое неоновое свечение у основания руки
		int glowRadius = (int) (h * (0.045f + swing * 0.015f));
		int glowAlpha = (int) (55 + swing * 45 + Math.sin(time * 5f) * 10);
		Ui.glow(g, (int) baseX - glowRadius / 2, (int) baseY - glowRadius / 2,
				glowRadius, glowRadius, glowRadius / 2, 10,
				(Mth.clamp(glowAlpha, 0, 255) << 24) | accent);

		// 2. Поток восходящих языков пламени и искр
		int count = 56;
		for (int i = 0; i < count; i++) {
			float seed = (i * 0.6180339f) % 1f; // Золотое сечение для равномерного распределения
			float speed = 0.85f + (i % 6) * 0.11f;
			float life = (time * speed + seed) % 1f;
			float invLife = 1f - life;

			// Сужение факела кверху + волнообразное колебание
			float spread = ((i % 19) / 18f - 0.5f) * h * 0.17f * (1f - life * 0.72f);
			float wave = (float) Math.sin(time * 5.5f + i * 0.9f) * (3.5f + life * 5f);
			float pullCenter = -side * life * h * 0.045f;

			float x = baseX + spread + wave + pullCenter;
			float y = baseY + ((i % 7) - 3) * 2.5f - life * h * (0.23f + swing * 0.05f);

			// Плавный размер и затухание альфы
			int size = Math.max(1, (int) ((h / 52f) * Math.pow(invLife, 0.75)));
			int alpha = (int) (185 * (invLife * invLife));
			if (alpha <= 3) continue;

			// Градиент цвета по времени жизни частицы
			int color;
			if (life < 0.22f) {
				color = Draw.lerpColor(0xFFFFFFFF, 0xFF000000 | brightAccent, life / 0.22f) & 0xFFFFFF;
			} else {
				color = Draw.lerpColor(0xFF000000 | brightAccent, 0xFF000000 | accent, (life - 0.22f) / 0.78f) & 0xFFFFFF;
			}

			Ui.rounded(g, (int) x - size, (int) y - size, size * 2, size * 2, size, (alpha << 24) | color);
		}
	}

	/** Восходящие неоновые искры у рук от третьего лица. */
	public static void tick(Minecraft mc) {
		LocalPlayer player = mc.player;
		if (!Feature.HAND_FIRE.active() || player == null || mc.level == null || mc.isPaused()
				|| player.isInvisible() || mc.options.getCameraType().isFirstPerson()) return;

		double yaw = Math.toRadians(player.yBodyRot);
		Vec3 right = new Vec3(-Math.cos(yaw), 0.0, -Math.sin(yaw));
		double time = player.tickCount * 0.25;

		int accent = Sky.accent() & 0xFFFFFF;
		int brightAccent = Draw.brighten(0xFF000000 | accent, 0.45f) & 0xFFFFFF;

		for (int side = -1; side <= 1; side += 2) {
			Vec3 hand = player.position()
					.add(right.scale(side * 0.38))
					.add(0.0, player.getBbHeight() * 0.44, 0.0);

			for (int i = 0; i < 2; i++) {
				double angle = time + i * Math.PI + side;
				double ox = Math.cos(angle) * 0.07;
				double oz = Math.sin(angle) * 0.07;
				int col = i == 0 ? brightAccent : accent;

				mc.level.addParticle(new DustParticleOptions(col, 0.65f),
						hand.x + ox, hand.y + Math.random() * 0.18, hand.z + oz,
						0.0, 0.025, 0.0);
			}

			if (player.tickCount % 5 == 0) {
				mc.level.addParticle(ParticleTypes.END_ROD,
						hand.x + (Math.random() - 0.5) * 0.1,
						hand.y + 0.1,
						hand.z + (Math.random() - 0.5) * 0.1,
						0.0, 0.03, 0.0);
			}
		}
	}
}
