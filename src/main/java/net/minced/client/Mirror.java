package net.minced.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** «Зеркальный мир» в стиле Expensive Client: живая отражающая гладь с эффектом Френеля и неоновым ореолом. */
public final class Mirror {
	private static final int RINGS = 34;
	private static final int SIDES = 80;
	private static final double RADIUS = 38.0;

	private static double targetY = Double.NaN;
	private static double smoothY = Double.NaN;
	private static long lastFrame = System.nanoTime();

	private Mirror() {}

	public static void tick(Minecraft mc) {
		if (mc.player == null) {
			targetY = Double.NaN;
			smoothY = Double.NaN;
			return;
		}
		if (mc.player.onGround()) {
			targetY = mc.player.getY();
			if (Double.isNaN(smoothY)) {
				smoothY = targetY;
			}
		}
	}

	public static void render(WorldRenderContext context) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (!Feature.MIRROR.active() || player == null || mc.level == null
				|| Double.isNaN(targetY) || player.isUnderWater()) {
			return;
		}

		// Плавная интерполяция высоты пола без резких скачков на ступеньках
		long now = System.nanoTime();
		float dt = Mth.clamp((now - lastFrame) / 1_000_000_000f, 0.001f, 0.05f);
		lastFrame = now;
		smoothY = Mth.lerp(Mth.clamp(dt * 12.0, 0.0, 1.0), smoothY, targetY);

		Vec3 camera = context.worldState().cameraRenderState.pos;
		if (camera.y <= smoothY + 0.08 || camera.y - smoothY > 26.0) return;

		float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
		Vec3 center = player.getPosition(partial);
		float skyTime = Sky.time();
		double animTime = (System.currentTimeMillis() % 1_000_000L) / 1000.0;

		int accentRgb = Sky.accent() & 0xFFFFFF;
		int brightAccent = Draw.brighten(0xFF000000 | accentRgb, 0.45f) & 0xFFFFFF;

		// Пульсирующая волна, расходящаяся от игрока по зеркалу
		double pulseRadius = ((animTime * 4.5) % (RADIUS * 0.65));

		Vec3[][] points = new Vec3[RINGS + 1][SIDES + 1];
		int[][] colors = new int[RINGS + 1][SIDES + 1];

		for (int i = 0; i <= RINGS; i++) {
			double part = i / (double) RINGS;
			// Нелинейное распределение колец: плотнее возле игрока, шире к горизонту
			double r = RADIUS * (part * part * 0.85 + part * 0.15);

			// Плавное затухание у самого края и лёгкая прозрачность прямо под ногами
			double outerFade = Math.pow(Mth.clamp((1.0 - part) * 2.2, 0.0, 1.0), 1.5);
			double centerClear = Mth.clamp(r / 1.8, 0.35, 1.0);
			double alphaFactor = outerFade * centerClear;

			// Коэффициент локального свечения под игроком (радиус ~3.2 блока)
			float playerGlow = (float) Math.exp(-(r * r) / 7.5);

			// Коэффициент расходящейся неоновой волны
			double distToPulse = Math.abs(r - pulseRadius);
			float pulseWave = (float) Math.max(0.0, 1.0 - distToPulse / 1.4) * (float) (1.0 - pulseRadius / (RADIUS * 0.65));

			for (int j = 0; j <= SIDES; j++) {
				double a = (Math.PI * 2.0 * j) / SIDES;
				double wx = center.x + Math.cos(a) * r;
				double wz = center.z + Math.sin(a) * r;

				// Многоволновая рябь (3 октавы) для живого «ртутного» отражения
				double w1 = Math.sin(wx * 1.4 + animTime * 1.6) * Math.cos(wz * 1.3 - animTime * 1.2);
				double w2 = Math.sin((wx + wz) * 2.6 - animTime * 2.1) * 0.5;
				double w3 = Math.cos((wx - wz) * 3.8 + animTime * 2.7) * 0.25;

				double rippleX = (w1 + w2) * 0.022;
				double rippleZ = (w1 - w3) * 0.022;
				double heightRipple = (w1 * 0.008 + w2 * 0.004) * (1.0 - part * 0.7);

				Vec3 worldPos = new Vec3(wx, smoothY + 0.016 + heightRipple, wz);
				Vec3 view = worldPos.subtract(camera).normalize();
				Vec3 reflected = new Vec3(view.x + rippleX, Math.abs(view.y), view.z + rippleZ).normalize();

				// Физически корректный эффект Френеля (Schlick approximation)
				double cosTheta = Mth.clamp(Math.abs(view.y), 0.0, 1.0);
				double fresnel = 0.22 + 0.78 * Math.pow(1.0 - cosTheta, 3.0);

				int skyRgb = Sky.color(reflected, skyTime) & 0xFFFFFF;

				// Смешиваем отражение неба с мягким акцентным ореолом под игроком и волной
				int finalRgb = Draw.lerpColor(0xFF000000 | skyRgb, 0xFF000000 | accentRgb, playerGlow * 0.42f) & 0xFFFFFF;
				if (pulseWave > 0.01f) {
					finalRgb = Draw.lerpColor(0xFF000000 | finalRgb, 0xFF000000 | brightAccent, pulseWave * 0.55f) & 0xFFFFFF;
				}

				double baseAlpha = (55.0 + 165.0 * fresnel + playerGlow * 35.0 + pulseWave * 45.0) * alphaFactor;

				points[i][j] = worldPos.subtract(camera);
				colors[i][j] = Draw.argb(baseAlpha, finalRgb);
			}
		}

		PoseStack matrices = context.matrices();
		matrices.pushPose();
		Draw draw = new Draw(context.consumers().getBuffer(RenderTypes.debugFilledBox()), matrices.last().pose());

		for (int i = 0; i < RINGS; i++) {
			for (int j = 0; j < SIDES; j++) {
				draw.quad(
						points[i][j], colors[i][j],
						points[i][j + 1], colors[i][j + 1],
						points[i + 1][j + 1], colors[i + 1][j + 1],
						points[i + 1][j], colors[i + 1][j]
				);
			}
		}

		// Тонкое внутреннее неоновое кольцо-аура прямо вокруг ног игрока
		Vec3 feetAura = center.subtract(camera).add(0, (smoothY - center.y) + 0.022, 0);
		draw.ring(feetAura, 0.45, 1.35, 56,
				Draw.argb(65, accentRgb),
				Draw.argb(0, accentRgb),
				animTime * 2.5);

		matrices.popPose();
	}
}
