package net.minced.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** Визуальные эффекты: круги при прыжке, шляпа, след и искры при ударе. */
public final class Effects {
	private record Circle(Vec3 pos, long start) {}

	private static final List<Circle> CIRCLES = new ArrayList<>();
	private static final ArrayDeque<Vec3> TRAIL = new ArrayDeque<>();
	private static final long CIRCLE_MS = 900;
	private static final int SIDES = 48;
	private static boolean wasOnGround = true;
	private static Object lastLevel;

	public static void init() {
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (level.isClientSide() && MincedClient.effects) {
				for (int i = 0; i < 16; i++) {
					level.addParticle(ParticleTypes.END_ROD,
							entity.getX(), entity.getY() + entity.getBbHeight() * 0.6, entity.getZ(),
							(Math.random() - 0.5) * 0.4, (Math.random() - 0.3) * 0.4, (Math.random() - 0.5) * 0.4);
				}
			}
			return InteractionResult.PASS;
		});
	}

	public static void tick(Minecraft mc) {
		LocalPlayer player = mc.player;
		if (mc.level != lastLevel) {
			lastLevel = mc.level;
			CIRCLES.clear();
			TRAIL.clear();
		}
		if (player == null || mc.isPaused()) return;

		if (wasOnGround && !player.onGround() && player.getDeltaMovement().y > 0) {
			CIRCLES.add(new Circle(new Vec3(player.getX(), player.getY() + 0.02, player.getZ()), System.currentTimeMillis()));
		}
		wasOnGround = player.onGround();

		// после телепорта не тянем след через весь мир
		if (!TRAIL.isEmpty() && TRAIL.peekLast().distanceTo(player.position()) > 8) TRAIL.clear();
		TRAIL.addLast(player.position());
		while (TRAIL.size() > 14) TRAIL.removeFirst();
	}

	public static void render(WorldRenderContext context) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (!MincedClient.effects || player == null || mc.level == null) return;

		int rgb = Sky.accent() & 0xFFFFFF;
		Vec3 camera = context.worldState().cameraRenderState.pos;
		PoseStack matrices = context.matrices();
		matrices.pushPose();
		matrices.translate(-camera.x, -camera.y, -camera.z);
		Matrix4f m = matrices.last().pose();
		VertexConsumer out = context.consumers().getBuffer(RenderTypes.debugFilledBox());

		long now = System.currentTimeMillis();
		CIRCLES.removeIf(c -> now - c.start >= CIRCLE_MS);
		for (Circle c : CIRCLES) {
			float age = (now - c.start) / (float) CIRCLE_MS;
			double radius = 0.3 + 1.4 * Math.sqrt(age);
			int edge = argb((int) (220 * (1 - age)), rgb);
			int inner = argb(0, rgb);
			for (int i = 0; i < SIDES; i++) {
				quad(out, m,
						ring(c.pos, radius * 0.6, i), inner, ring(c.pos, radius * 0.6, i + 1), inner,
						ring(c.pos, radius, i + 1), edge, ring(c.pos, radius, i), edge);
			}
		}

		if (!mc.options.getCameraType().isFirstPerson() && !player.isInvisible()) {
			Vec3 pos = player.getPosition(mc.getDeltaTracker().getGameTimeDeltaPartialTick(true));

			// шляпа-конус
			double top = pos.y + player.getBbHeight();
			Vec3 rim = new Vec3(pos.x, top - 0.05, pos.z);
			Vec3 apex = new Vec3(pos.x, top + 0.3, pos.z);
			int rimColor = argb(190, rgb);
			int apexColor = argb(110, 0xFFFFFF);
			for (int i = 0; i < SIDES; i++) {
				quad(out, m, ring(rim, 0.6, i), rimColor, ring(rim, 0.6, i + 1), rimColor,
						apex, apexColor, apex, apexColor);
			}

			// след
			List<Vec3> points = new ArrayList<>(TRAIL);
			if (!points.isEmpty()) points.set(points.size() - 1, pos);
			for (int i = 0; i + 1 < points.size(); i++) {
				Vec3 a = points.get(i), b = points.get(i + 1);
				if (a.distanceToSqr(b) < 0.0004) continue;
				int ca = argb(140 * i / points.size(), rgb);
				int cb = argb(140 * (i + 1) / points.size(), rgb);
				quad(out, m, a.add(0, 0.15, 0), ca, b.add(0, 0.15, 0), cb,
						b.add(0, 0.9, 0), cb, a.add(0, 0.9, 0), ca);
			}
		}
		matrices.popPose();
	}

	private static Vec3 ring(Vec3 center, double radius, int i) {
		double a = Math.PI * 2 * i / SIDES;
		return center.add(Math.cos(a) * radius, 0, Math.sin(a) * radius);
	}

	private static int argb(int alpha, int rgb) {
		return alpha << 24 | rgb;
	}

	private static void quad(VertexConsumer out, Matrix4f m, Vec3 a, int ca, Vec3 b, int cb,
							 Vec3 c, int cc, Vec3 d, int cd) {
		vertex(out, m, a, ca); vertex(out, m, b, cb); vertex(out, m, c, cc); vertex(out, m, d, cd);
		vertex(out, m, d, cd); vertex(out, m, c, cc); vertex(out, m, b, cb); vertex(out, m, a, ca);
	}

	private static void vertex(VertexConsumer out, Matrix4f m, Vec3 p, int color) {
		out.addVertex(m, (float) p.x, (float) p.y, (float) p.z).setColor(color);
	}
}
