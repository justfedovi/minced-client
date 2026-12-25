package net.minced.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.phys.Vec3;

/** «Зеркальный мир»: гладь под ногами, в которой отражается небо. */
public final class Mirror {
	private static final int RINGS = 30;
	private static final int SIDES = 72;
	private static final double RADIUS = 36;
	private static double groundY = Double.NaN;

	public static void tick(Minecraft mc) {
		if (mc.player != null && mc.player.onGround()) groundY = mc.player.getY();
	}

	public static void render(WorldRenderContext context) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (!Feature.MIRROR.active() || player == null || mc.level == null || Double.isNaN(groundY)
				|| player.isUnderWater()) return;

		Vec3 camera = context.worldState().cameraRenderState.pos;
		if (camera.y <= groundY + 0.1 || camera.y - groundY > 24) return;

		Vec3 center = player.getPosition(mc.getDeltaTracker().getGameTimeDeltaPartialTick(true));
		float time = Sky.time();
		Vec3[][] points = new Vec3[RINGS + 1][SIDES + 1];
		int[][] colors = new int[RINGS + 1][SIDES + 1];
		for (int i = 0; i <= RINGS; i++) {
			double part = i / (double) RINGS;
			double r = RADIUS * part * part + part;
			for (int j = 0; j <= SIDES; j++) {
				double a = Math.PI * 2 * j / SIDES;
				Vec3 p = new Vec3(center.x + Math.cos(a) * r, groundY + 0.015, center.z + Math.sin(a) * r);
				// лёгкая рябь на отражении
				double wave = Math.sin(p.x * 1.7 + time * 1.3) * Math.cos(p.z * 1.4 - time) * 0.025;
				Vec3 view = p.subtract(camera).normalize();
				Vec3 reflected = new Vec3(view.x + wave, -view.y, view.z + wave).normalize();
				double grazing = 1 - Math.min(1, reflected.y);
				double fade = Math.min(1, (1 - part) * 3);
				points[i][j] = p.subtract(camera);
				colors[i][j] = Draw.argb((70 + 130 * grazing * grazing) * fade, Sky.color(reflected, time));
			}
		}

		PoseStack matrices = context.matrices();
		matrices.pushPose();
		Draw draw = new Draw(context.consumers().getBuffer(RenderTypes.debugFilledBox()), matrices.last().pose());
		for (int i = 0; i < RINGS; i++) {
			for (int j = 0; j < SIDES; j++) {
				draw.quad(points[i][j], colors[i][j], points[i][j + 1], colors[i][j + 1],
						points[i + 1][j + 1], colors[i + 1][j + 1], points[i + 1][j], colors[i + 1][j]);
			}
		}
		matrices.popPose();
	}
}
