package net.minced.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.phys.Vec3;

/** Светящийся хвост над головой, виден только от третьего лица. */
public final class Comet {
	public static void tick(Minecraft mc) {
		LocalPlayer player = mc.player;
		if (player == null || mc.level == null || mc.isPaused()
				|| mc.options.getCameraType().isFirstPerson() || player.isInvisible()) return;

		double time = player.tickCount * 0.12;
		Vec3 head = player.position().add(0, player.getBbHeight() + 0.25, 0);
		Vec3 back = player.getViewVector(1).multiply(-1, 0, -1).normalize();
		Vec3 side = new Vec3(-back.z, 0, back.x).scale(Math.sin(time) * 0.7);
		Vec3 dir = back.add(side).add(0, 0.8, 0).normalize();

		int color = Sky.accent() & 0xFFFFFF;
		for (int i = 0; i < 14; i += 1) {
			float size = 1.2f - i * 0.065f;
			Vec3 p = head.add(dir.scale(i * 0.13));
			mc.level.addParticle(new DustParticleOptions(i < 3 ? 0xFFFFFF : color, size),
					p.x, p.y, p.z, 0, 0, 0);
		}
	}
}
