package net.minced.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Random;

/** Небо рисуется кодом: купол вокруг камеры, цвет считается в каждой вершине. */
public final class Sky {
	private static final int SEGMENTS = 128;
	private static final int RINGS = 56;

	/** горизонт, верх, свечение, дымка у горизонта; smoke: облака вместо прожилок. */
	private record Theme(String name, int horizon, int top, int glow, int mist, boolean smoke, boolean stars) {}

	private static final Theme[] THEMES = {
			new Theme("аметист", 0x55406E, 0x140E2A, 0xB49BE0, 0xC9BCE0, false, true),
			new Theme("туманность", 0x2450B0, 0x041060, 0x5AB4FF, 0x6FA8FF, true, true),
			new Theme("плазма", 0x55208C, 0x22063C, 0xD070FF, 0xA060D0, false, false),
			new Theme("вода", 0x087868, 0x00B8B0, 0xC0FFF4, 0x70E0D0, false, false),
			new Theme("закат", 0xE0704A, 0x2A1850, 0xFF9AB0, 0xFFC080, true, false),
			new Theme("обычное", 0, 0, 0, 0, false, false),
	};
	private static final Theme CATLEAN = new Theme("CatLean", 0x5A5A64, 0x101018, 0x9098A8, 0xA0A8B8, true, true);
	private static int index = 0;

	private static final float[][] STARS = new float[420][3];
	static {
		Random r = new Random(7);
		for (float[] s : STARS) {
			s[0] = r.nextFloat() * 6.2832f;
			s[1] = 0.08f + r.nextFloat() * 1.4f;
			s[2] = 0.001f + r.nextFloat() * 0.0022f;
		}
	}

	public static void next() {
		index = (index + 1) % THEMES.length;
		Island.show("Небо: " + themeName());
		Feature.save();
	}

	public static void select(String name) {
		for (int i = 0; i < THEMES.length; i++) {
			if (THEMES[i].name.equals(name)) index = i;
		}
	}

	public static String themeName() {
		return THEMES[index].name;
	}

	public static boolean custom() {
		return index != THEMES.length - 1;
	}

	private static Theme current() {
		return CatLean.on ? CATLEAN : THEMES[index];
	}

	public static int accent() {
		if (CatLean.on) return 0xFF000000 | CatLean.COLOR;
		return 0xFF000000 | (custom() ? current().glow : THEMES[0].glow);
	}

	public static float time() {
		return (System.currentTimeMillis() % 3_600_000L) / 1000f;
	}

	public static void render(WorldRenderContext context) {
		Minecraft mc = Minecraft.getInstance();
		if ((!custom() && !CatLean.on) || mc.level == null || mc.level.dimension() != Level.OVERWORLD) return;

		double radius = mc.options.getEffectiveRenderDistance() * 16 * 1.6 + 32;
		float time = time();
		PoseStack matrices = context.matrices();
		matrices.pushPose();
		Draw draw = new Draw(context.consumers().getBuffer(RenderTypes.debugFilledBox()), matrices.last().pose());

		int[][] colors = new int[RINGS + 1][SEGMENTS + 1];
		Vec3[][] points = new Vec3[RINGS + 1][SEGMENTS + 1];
		for (int i = 0; i <= RINGS; i++) {
			double pitch = -0.35 + (Math.PI / 2 + 0.35) * i / RINGS;
			for (int j = 0; j <= SEGMENTS; j++) {
				Vec3 dir = direction(Math.PI * 2 * j / SEGMENTS, pitch);
				points[i][j] = dir.scale(radius);
				colors[i][j] = 0xFF000000 | color(dir, time);
			}
		}
		for (int i = 0; i < RINGS; i++) {
			for (int j = 0; j < SEGMENTS; j++) {
				draw.quad(points[i][j], colors[i][j], points[i][j + 1], colors[i][j + 1],
						points[i + 1][j + 1], colors[i + 1][j + 1], points[i + 1][j], colors[i + 1][j]);
			}
		}

		if (current().stars) {
			int n = 0;
			for (float[] s : STARS) {
				// звёзды мерцают
				double d = s[2] * (0.75 + 0.25 * Math.sin(time * 2 + n++));
				double r = radius * 0.98;
				draw.quad(direction(s[0] - d, s[1]).scale(r), -1, direction(s[0], s[1] - d).scale(r), -1,
						direction(s[0] + d, s[1]).scale(r), -1, direction(s[0], s[1] + d).scale(r), -1);
			}
		}
		matrices.popPose();
	}

	private static Vec3 direction(double yaw, double pitch) {
		double h = Math.cos(pitch);
		return new Vec3(Math.cos(yaw) * h, Math.sin(pitch), Math.sin(yaw) * h);
	}

	/** Цвет неба (RGB) в заданном направлении. Используется и для отражения. */
	public static int color(Vec3 dir, float t) {
		Theme theme = current();
		float x = (float) dir.x, y = (float) dir.y, z = (float) dir.z;
		// искажаем координаты, чтобы получались «дымные» разводы
		float wx = x * 3 + noise(x * 2 + t * 0.05f, y * 2, z * 2) * 2;
		float wy = y * 4 + noise(x * 2, y * 2 + t * 0.04f, z * 2 + 9) * 2;
		float wz = z * 3 + noise(x * 2 + 5, y * 2, z * 2 - t * 0.05f) * 2;
		float n = noise(wx, wy, wz) * 0.7f + noise(wx * 2.3f, wy * 2.3f, wz * 2.3f) * 0.3f;

		float glow = theme.smoke
				? smooth(clamp((n - 0.45f) * 3f))
				: (float) Math.pow(1 - Math.min(1, Math.abs(n - 0.5f) * 5), 2);
		int base = mix(theme.horizon, theme.top, clamp(y * 2.5f));
		int color = mix(base, theme.glow, glow * clamp(y * 4));
		float mist = clamp(1 - Math.abs(y - 0.03f) * 9) * (0.45f + 0.4f * n);
		return mix(color, theme.mist, mist);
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
