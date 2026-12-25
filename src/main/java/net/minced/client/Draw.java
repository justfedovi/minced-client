package net.minced.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Ядро 3D-рендера в стиле Expensive Client:
 * поддержка неонового ореола (Glow), градиентных колец и объёмных светящихся частиц.
 */
public record Draw(VertexConsumer out, Matrix4f m) {

	/** Двусторонний четырёхугольник с индивидуальным цветом каждой вершины. */
	public void quad(Vec3 a, int ca, Vec3 b, int cb, Vec3 c, int cc, Vec3 d, int cd) {
		vertex(a, ca); vertex(b, cb); vertex(c, cc); vertex(d, cd);
		vertex(d, cd); vertex(c, cc); vertex(b, cb); vertex(a, ca);
	}

	/**
	 * Улучшенная светящаяся линия в стиле Expensive:
	 * рисует яркое внутреннее ядро и мягкий полупрозрачный ореол вокруг.
	 */
	public void line(Vec3 a, Vec3 b, double width, int color) {
		glowLine(a, b, width, color, color);
	}

	/**
	 * Градиентная неоновая линия от точки A к точке B с мягким внешним свечением.
	 */
	public void glowLine(Vec3 a, Vec3 b, double width, int colorA, int colorB) {
		Vec3 diff = b.subtract(a);
		if (diff.lengthSqr() < 1e-8) return;

		Vec3 dir = diff.normalize();
		Vec3 side = Math.abs(dir.y) > 0.92 ? new Vec3(1, 0, 0) : dir.cross(new Vec3(0, 1, 0)).normalize();
		Vec3 up = dir.cross(side).normalize();

		// 1. Внешний мягкий ореол (Glow) — шире в 2.4 раза и с пониженной альфой
		int glowA = multiplyAlpha(colorA, 0.28);
		int glowB = multiplyAlpha(colorB, 0.28);
		double glowW = width * 2.4;

		Vec3 gSide = side.scale(glowW);
		Vec3 gUp = up.scale(glowW);
		quad(a.add(gSide), glowA, b.add(gSide), glowB, b.subtract(gSide), glowB, a.subtract(gSide), glowA);
		quad(a.add(gUp), glowA, b.add(gUp), glowB, b.subtract(gUp), glowB, a.subtract(gUp), glowA);

		// 2. Яркое внутреннее ядро (подсвеченное к белому для эффекта неона)
		int coreA = brighten(colorA, 0.45f);
		int coreB = brighten(colorB, 0.45f);
		double coreW = width * 0.65;

		Vec3 cSide = side.scale(coreW);
		Vec3 cUp = up.scale(coreW);
		quad(a.add(cSide), coreA, b.add(cSide), coreB, b.subtract(cSide), coreB, a.subtract(cSide), coreA);
		quad(a.add(cUp), coreA, b.add(cUp), coreB, b.subtract(cUp), coreB, a.subtract(cUp), coreA);
	}

	/**
	 * Гладкое 3D-кольцо с радиальным градиентом и угловым переливом (для JumpCircles и аур).
	 */
	public void ring(Vec3 center, double innerRadius, double outerRadius, int segments, int colorInner, int colorOuter, double phase) {
		if (segments < 6) segments = 6;
		double step = (Math.PI * 2.0) / segments;

		for (int i = 0; i < segments; i++) {
			double a1 = i * step;
			double a2 = (i + 1) * step;

			// Плавная пульсация цвета по окружности
			float wave1 = (float) (0.5 + 0.5 * Math.sin(a1 * 2.0 + phase));
			float wave2 = (float) (0.5 + 0.5 * Math.sin(a2 * 2.0 + phase));

			int cIn1 = lerpColor(colorInner, brighten(colorInner, 0.35f), wave1);
			int cIn2 = lerpColor(colorInner, brighten(colorInner, 0.35f), wave2);
			int cOut1 = lerpColor(colorOuter, brighten(colorOuter, 0.25f), wave1);
			int cOut2 = lerpColor(colorOuter, brighten(colorOuter, 0.25f), wave2);

			Vec3 p1In = center.add(Math.cos(a1) * innerRadius, 0, Math.sin(a1) * innerRadius);
			Vec3 p2In = center.add(Math.cos(a2) * innerRadius, 0, Math.sin(a2) * innerRadius);
			Vec3 p2Out = center.add(Math.cos(a2) * outerRadius, 0, Math.sin(a2) * outerRadius);
			Vec3 p1Out = center.add(Math.cos(a1) * outerRadius, 0, Math.sin(a1) * outerRadius);

			quad(p1In, cIn1, p2In, cIn2, p2Out, cOut2, p1Out, cOut1);
		}
	}

	/**
	 * Объёмная светящаяся точка/искра (октаэдр с ярким центром и мягким внешним ореолом).
	 */
	public void glowPoint(Vec3 center, double radius, int color) {
		int halo = multiplyAlpha(color, 0.25);
		int core = brighten(color, 0.6f);

		drawOctahedron(center, radius * 1.8, halo);
		drawOctahedron(center, radius * 0.7, core);
	}

	private void drawOctahedron(Vec3 c, double r, int color) {
		Vec3 top = c.add(0, r, 0);
		Vec3 bot = c.add(0, -r, 0);
		Vec3 n = c.add(0, 0, -r);
		Vec3 s = c.add(0, 0, r);
		Vec3 w = c.add(-r, 0, 0);
		Vec3 e = c.add(r, 0, 0);

		quad(top, color, n, color, e, color, top, color);
		quad(top, color, e, color, s, color, top, color);
		quad(top, color, s, color, w, color, top, color);
		quad(top, color, w, color, n, color, top, color);

		quad(bot, color, e, color, n, color, bot, color);
		quad(bot, color, s, color, e, color, bot, color);
		quad(bot, color, w, color, s, color, bot, color);
		quad(bot, color, n, color, w, color, bot, color);
	}

	private void vertex(Vec3 p, int color) {
		out.addVertex(m, (float) p.x, (float) p.y, (float) p.z).setColor(color);
	}

	// --- Утилиты цвета в стиле Expensive ---

	public static int argb(double alpha, int rgb) {
		int a = (int) Math.max(0, Math.min(255, alpha));
		return (a << 24) | (rgb & 0xFFFFFF);
	}

	public static int multiplyAlpha(int argb, double factor) {
		int a = (argb >>> 24) & 0xFF;
		int newA = (int) Mth.clamp(a * factor, 0, 255);
		return (newA << 24) | (argb & 0x00FFFFFF);
	}

	public static int brighten(int argb, float amount) {
		int a = (argb >>> 24) & 0xFF;
		int r = (argb >> 16) & 0xFF;
		int g = (argb >> 8) & 0xFF;
		int b = argb & 0xFF;

		r = (int) Mth.clamp(r + (255 - r) * amount, 0, 255);
		g = (int) Mth.clamp(g + (255 - g) * amount, 0, 255);
		b = (int) Mth.clamp(b + (255 - b) * amount, 0, 255);
		return (a << 24) | (r << 16) | (g << 8) | b;
	}

	public static int lerpColor(int c1, int c2, float t) {
		t = Mth.clamp(t, 0f, 1f);
		int a1 = (c1 >>> 24) & 0xFF, r1 = (c1 >> 16) & 0xFF, g1 = (c1 >> 8) & 0xFF, b1 = c1 & 0xFF;
		int a2 = (c2 >>> 24) & 0xFF, r2 = (c2 >> 16) & 0xFF, g2 = (c2 >> 8) & 0xFF, b2 = c2 & 0xFF;

		int a = (int) (a1 + (a2 - a1) * t);
		int r = (int) (r1 + (r2 - r1) * t);
		int g = (int) (g1 + (g2 - g1) * t);
		int b = (int) (b1 + (b2 - b1) * t);
		return (a << 24) | (r << 16) | (g << 8) | b;
	}
}
