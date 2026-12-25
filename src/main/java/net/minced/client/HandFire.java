package net.minced.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;

/** «Горящие руки»: пламя у рук от первого лица и искры от третьего. */
public final class HandFire {
	/** Рисуется на HUD поверх рук. */
	public static void render(GuiGraphics g) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (!Feature.HAND_FIRE.active() || player == null || player.isInvisible()
				|| !mc.options.getCameraType().isFirstPerson()) return;

		boolean rightMain = player.getMainArm() == HumanoidArm.RIGHT;
		float swing = (float) Math.sin(player.getAttackAnim(mc.getDeltaTracker().getGameTimeDeltaPartialTick(true)) * Math.PI);
		flame(g, rightMain, swing);
		// вторая рука видна, только если в ней что-то есть
		if (!player.getOffhandItem().isEmpty()) flame(g, !rightMain, 0);
	}

	private static void flame(GuiGraphics g, boolean right, float swing) {
		int w = g.guiWidth(), h = g.guiHeight();
		float side = right ? 1 : -1;
		float baseX = w * (0.5f + side * (0.29f - swing * 0.12f));
		float baseY = h * (0.90f - swing * 0.08f);
		float time = (System.currentTimeMillis() % 1_000_000L) / 1000f;
		int accent = Sky.accent() & 0xFFFFFF;

		for (int i = 0; i < 70; i++) {
			float life = (time * (0.9f + (i % 7) * 0.12f) + i * 0.137f) % 1f;
			float spread = ((i * 37) % 70 / 70f - 0.5f) * h * 0.22f;
			float x = baseX + spread * (1 - life * 0.7f) + (float) Math.sin(time * 5 + i) * 3 - side * life * h * 0.04f;
			float y = baseY + ((i * 23) % 20) - life * h * 0.24f;
			int size = Math.max(1, (int) (h / 45f * (1 - life)));
			int alpha = (int) (150 * (1 - life));
			int color = life < 0.18f ? 0xFFFFFF : accent;
			Ui.rounded(g, (int) x - size, (int) y - size, size * 2, size * 2, size, alpha << 24 | color);
		}
	}

	/** Искры у рук, когда камера от третьего лица. */
	public static void tick(Minecraft mc) {
		LocalPlayer player = mc.player;
		if (!Feature.HAND_FIRE.active() || player == null || mc.level == null || mc.isPaused()
				|| player.isInvisible() || mc.options.getCameraType().isFirstPerson()) return;

		double yaw = Math.toRadians(player.yBodyRot);
		Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
		for (int side = -1; side <= 1; side += 2) {
			Vec3 hand = player.position().add(right.scale(side * 0.38)).add(0, player.getBbHeight() * 0.42, 0);
			for (int i = 0; i < 2; i++) {
				mc.level.addParticle(new DustParticleOptions(Sky.accent() & 0xFFFFFF, 0.6f),
						hand.x + (Math.random() - 0.5) * 0.15, hand.y + Math.random() * 0.2,
						hand.z + (Math.random() - 0.5) * 0.15, 0, 0, 0);
			}
		}
	}
}
