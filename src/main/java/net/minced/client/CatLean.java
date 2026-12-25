package net.minced.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;

import java.util.EnumSet;

/** Режим CatLean: все визуалы разом. При выключении настройки возвращаются. */
public final class CatLean {
	public static final int COLOR = 0x20E0FF;
	public static boolean on;
	private static EnumSet<Feature> before;

	public static void toggle() {
		on = !on;
		if (on) {
			MincedClient.effects = true;
			before = EnumSet.noneOf(Feature.class);
			for (Feature f : Feature.values()) {
				if (f.on) before.add(f);
				f.on = true;
			}
		} else {
			for (Feature f : Feature.values()) f.on = before.contains(f);
		}
		Island.show(on ? "CatLean включён" : "CatLean выключен");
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
}
