package net.minced.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Рисование полигонов в мире (обе стороны). */
public record Draw(VertexConsumer out, Matrix4f m) {
	public void quad(Vec3 a, int ca, Vec3 b, int cb, Vec3 c, int cc, Vec3 d, int cd) {
		vertex(a, ca); vertex(b, cb); vertex(c, cc); vertex(d, cd);
		vertex(d, cd); vertex(c, cc); vertex(b, cb); vertex(a, ca);
	}

	/** Тонкая светящаяся линия из двух перекрещенных полос. */
	public void line(Vec3 a, Vec3 b, double width, int color) {
		Vec3 dir = b.subtract(a).normalize();
		Vec3 side = Math.abs(dir.y) > 0.9 ? new Vec3(1, 0, 0) : dir.cross(new Vec3(0, 1, 0)).normalize();
		Vec3 up = dir.cross(side).normalize().scale(width);
		side = side.scale(width);
		quad(a.add(side), color, b.add(side), color, b.subtract(side), color, a.subtract(side), color);
		quad(a.add(up), color, b.add(up), color, b.subtract(up), color, a.subtract(up), color);
	}

	private void vertex(Vec3 p, int color) {
		out.addVertex(m, (float) p.x, (float) p.y, (float) p.z).setColor(color);
	}

	public static int argb(double alpha, int rgb) {
		int a = (int) Math.max(0, Math.min(255, alpha));
		return a << 24 | (rgb & 0xFFFFFF);
	}
}
