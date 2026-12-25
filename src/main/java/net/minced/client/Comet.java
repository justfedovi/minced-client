package net.minced.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Неоновая комета с двойной спиралью и градиентным шлейфом в стиле Expensive. */
public final class Comet {

	private Comet() {}

	public static void tick(Minecraft mc) {
		LocalPlayer player = mc.player;
		if (player == null || mc.level == null || mc.isPaused()
				|| mc.options.getCameraType().isFirstPerson() || player.isInvisible()) return;

		double time = player.tickCount * 0.16;
		double yawRad = Math.toRadians(player.yBodyRot);

		// Направление строго за спину игрока (без багов при взгляде вверх/вниз)
		Vec3 back = new Vec3(Math.sin(yawRad), 0.0, -Math.cos(yawRad)).normalize();
		Vec3 right = new Vec3(-back.z, 0.0, back.x);
		Vec3 up = new Vec3(0.0, 1.0, 0.0);

		// Точка старта чуть выше и позади головы
		Vec3 head = player.position().add(0.0, player.getBbHeight() + 0.18, 0.0).add(back.scale(0.15));

		// Плавное покачивание основной дуги хвоста
		Vec3 sway = right.scale(Math.sin(time * 0.85) * 0.45).add(0.0, Math.cos(time * 0.65) * 0.12, 0.0);
		Vec3 mainDir = back.scale(0.85).add(up.scale(0.75)).add(sway).normalize();

		int accent = Sky.accent() & 0xFFFFFF;
		int brightAccent = Draw.brighten(0xFF000000 | accent, 0.45f) & 0xFFFFFF;

		int segments = 18;
		for (int i = 0; i < segments; i++) {
			float progress = (float) i / (segments - 1); // 0.0 у головы -> 1.0 на кончике
			double dist = i * 0.115;

			// Центральная точка траектории с лёгким изгибом вверх
			Vec3 spine = head.add(mainDir.scale(dist)).add(0.0, progress * progress * 0.22, 0.0);

			// Две переплетающиеся спирали вокруг центральной линии
			double spiralRadius = 0.03 + 0.11 * Math.sin(progress * Math.PI);
			double angle1 = time * 1.8 - i * 0.48;
			double angle2 = angle1 + Math.PI;

			Vec3 offset1 = right.scale(Math.cos(angle1) * spiralRadius).add(up.scale(Math.sin(angle1) * spiralRadius));
			Vec3 offset2 = right.scale(Math.cos(angle2) * spiralRadius).add(up.scale(Math.sin(angle2) * spiralRadius));

			// Плавный переход цвета: белый -> яркий акцент -> основной акцент
			int color;
			if (progress < 0.25f) {
				color = Draw.lerpColor(0xFFFFFFFF, 0xFF000000 | brightAccent, progress / 0.25f) & 0xFFFFFF;
			} else {
				color = Draw.lerpColor(0xFF000000 | brightAccent, 0xFF000000 | accent, (progress - 0.25f) / 0.75f) & 0xFFFFFF;
			}

			float size = Mth.lerp(progress, 1.15f, 0.35f);

			Vec3 p1 = spine.add(offset1);
			mc.level.addParticle(new DustParticleOptions(color, size), p1.x, p1.y, p1.z, 0.0, 0.005, 0.0);

			// Вторая нить спирали чуть тоньше и в ярком акценте
			if (i % 2 == 0) {
				Vec3 p2 = spine.add(offset2);
				mc.level.addParticle(new DustParticleOptions(brightAccent, size * 0.85f), p2.x, p2.y, p2.z, 0.0, 0.005, 0.0);
			}
		}

		// Редкие светящиеся искры с кончика кометы
		if (player.tickCount % 3 == 0) {
			Vec3 tailTip = head.add(mainDir.scale(segments * 0.11));
			mc.level.addParticle(ParticleTypes.END_ROD,
					tailTip.x + (Math.random() - 0.5) * 0.15,
					tailTip.y + (Math.random() - 0.5) * 0.15,
					tailTip.z + (Math.random() - 0.5) * 0.15,
					0.0, 0.02, 0.0);
		}
	}
}

