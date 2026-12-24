package net.minced.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.level.Level;
import org.joml.Matrix4f;

import java.util.Random;

/** Небо рисуется кодом: большой купол вокруг камеры, цвет считается в каждой вершине. */
public final class Sky {
	private static final int SEGMENTS = 128;
	private static final int RINGS = 56;
	// для каждой темы: горизонт, небо, свечение (RGB)
	private static final int[][] THEMES = {
			{0x2450B0, 0x041060, 0x5AB4FF}, // синяя туманность
			{0x55208C, 0x22063C, 0xD070FF}, // фиолетовая плазма
			{0x087868, 0x00B8B0, 0xC0FFF4}, // бирюзовая вода
			{0x5A5A64, 0x101018, 0x9098A8}, // ночь CatLean
	};
	/** 0..2 — темы, 3 — обычное небо. */
	private static int theme = 0;

	private static final float[][] STARS = new float[350][3];
	static {
		Random r = new Random(7);
		for (float[] s : STARS) {
			s[0] = r.nextFloat() * 6.2832f;
			s[1] = 0.08f + r.nextFloat() * 1.4f;
			s[2] = 0.0012f + r.nextFloat() * 0.0022f;
		}
	}

	public static String themeName() {
		return new String[]{"туманность", "плазма", "вода", "обычное"}[theme];
	}

	public static boolean custom() {
		return theme != 3;
	}

	public static void next() {
		theme = (theme + 1) % 4;
		Island.show("Небо: " + new String[]{"туманность", "плазма", "вода", "обычное"}[theme]);
	}

	public static int accent() {
		return 0xFF000000 | (CatLean.on ? CatLean.COLOR : THEMES[theme % 3][2]);
	}

	public static void render(WorldRenderContext context) {
		Minecraft mc = Minecraft.getInstance();
		if ((theme == 3 && !CatLean.on) || mc.level == null || mc.level.dimension() != Level.OVERWORLD) return;

		float radius = mc.options.getEffectiveRenderDistance() * 16 * 1.6f + 32;
		float time = (System.currentTimeMillis() % 3_600_000L) / 1000f;
		PoseStack matrices = context.matrices();
		matrices.pushPose();
		Matrix4f m = matrices.last().pose();
		VertexConsumer out = context.consumers().getBuffer(RenderTypes.debugFilledBox());

		int[][] colors = new int[RINGS + 1][SEGMENTS + 1];
		float[][][] points = new float[RINGS + 1][SEGMENTS + 1][];
		for (int i = 0; i <= RINGS; i++) {
			float pitch = -0.35f + (1.5708f + 0.35f) * i / RINGS;
			for (int j = 0; j <= SEGMENTS; j++) {
				float yaw = 6.2831853f * j / SEGMENTS;
				points[i][j] = point(yaw, pitch, radius);
				colors[i][j] = color(points[i][j], radius, time);
			}
		}
		for (int i = 0; i < RINGS; i++) {
			for (int j = 0; j < SEGMENTS; j++) {
				quad(out, m,
						points[i][j], colors[i][j], points[i][j + 1], colors[i][j + 1],
						points[i + 1][j + 1], colors[i + 1][j + 1], points[i + 1][j], colors[i + 1][j]);
			}
		}

		if (theme == 0 || CatLean.on) {
			for (float[] s : STARS) {
				float r = radius * 0.98f;
				float d = s[2];
				float[] a = point(s[0] - d, s[1], r);
				float[] b = point(s[0], s[1] - d, r);
				float[] c = point(s[0] + d, s[1], r);
				float[] e = point(s[0], s[1] + d, r);
				quad(out, m, a, -1, b, -1, c, -1, e, -1);
			}
		}
		matrices.popPose();
	}

	private static float[] point(float yaw, float pitch, float r) {
		float h = (float) Math.cos(pitch) * r;
		return new float[]{(float) Math.cos(yaw) * h, (float) Math.sin(pitch) * r, (float) Math.sin(yaw) * h};
	}

	/** Обе стороны полигона, чтобы купол было видно изнутри. */
	private static void quad(VertexConsumer out, Matrix4f m, float[] a, int ca, float[] b, int cb,
							 float[] c, int cc, float[] d, int cd) {
		vertex(out, m, a, ca); vertex(out, m, b, cb); vertex(out, m, c, cc); vertex(out, m, d, cd);
		vertex(out, m, d, cd); vertex(out, m, c, cc); vertex(out, m, b, cb); vertex(out, m, a, ca);
	}

	private static void vertex(VertexConsumer out, Matrix4f m, float[] p, int color) {
		out.addVertex(m, p[0], p[1], p[2]).setColor(color);
	}

	private static int color(float[] p, float radius, float t) {
		float x = p[0] / radius, y = p[1] / radius, z = p[2] / radius;
		// искажаем координаты, чтобы получались «дымные» разводы
		float wx = x * 3 + noise(x * 2 + t * 0.05f, y * 2, z * 2) * 2;
		float wy = y * 4 + noise(x * 2, y * 2 + t * 0.04f, z * 2 + 9) * 2;
		float wz = z * 3 + noise(x * 2 + 5, y * 2, z * 2 - t * 0.05f) * 2;
		float n = noise(wx, wy, wz) * 0.7f + noise(wx * 2.3f, wy * 2.3f, wz * 2.3f) * 0.3f;

		int current = CatLean.on ? 3 : theme;
		float glow = current == 0 || current == 3
				? smooth(clamp((n - 0.45f) * 3f))                         // облака
				: (float) Math.pow(1 - Math.min(1, Math.abs(n - 0.5f) * 5), 2); // прожилки
		int[] c = THEMES[current];
		float height = clamp(y * 2.5f);
		int base = mix(c[0], c[1], height);
		return 0xFF000000 | mix(base, c[2], glow * clamp(y * 4));
	}

	private static int mix(int a, int b, float f) {
		int r = (int) (((a >> 16) & 255) * (1 - f) + ((b >> 16) & 255) * f);
		int g = (int) (((a >> 8) & 255) * (1 - f) + ((b >> 8) & 255) * f);
		int bl = (int) ((a & 255) * (1 - f) + (b & 255) * f);
		return r << 16 | g << 8 | bl;
	}

	private static float clamp(float v) {
		return Math.max(0, Math.min(1, v));
	}

	private static float smooth(float v) {
		return v * v * (3 - 2 * v);
	}

	private static float noise(float x, float y, float z) {
		int xi = (int) Math.floor(x), yi = (int) Math.floor(y), zi = (int) Math.floor(z);
		float u = smooth(x - xi), v = smooth(y - yi), w = smooth(z - zi);
		float a = lerp(hash(xi, yi, zi), hash(xi + 1, yi, zi), u);
		float b = lerp(hash(xi, yi + 1, zi), hash(xi + 1, yi + 1, zi), u);
		float c = lerp(hash(xi, yi, zi + 1), hash(xi + 1, yi, zi + 1), u);
		float d = lerp(hash(xi, yi + 1, zi + 1), hash(xi + 1, yi + 1, zi + 1), u);
		return lerp(lerp(a, b, v), lerp(c, d, v), w);
	}

	private static float lerp(float a, float b, float f) {
		return a + (b - a) * f;
	}

	private static float hash(int x, int y, int z) {
		int h = x * 374761393 + y * 668265263 + z * 1442695041;
		h = (h ^ (h >>> 13)) * 1274126177;
		return ((h ^ (h >>> 16)) & 0xFFFF) / 65535f;
	}
}
