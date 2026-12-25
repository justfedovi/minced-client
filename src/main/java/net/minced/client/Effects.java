package net.minced.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** 3D-визуалы в стиле Expensive Client (с проверкой глубины). */
public final class Effects {
	private record Timed(Vec3 pos, long start) {}

	private static final List<Timed> CIRCLES = new ArrayList<>();
	private static final List<Timed> BEAMS = new ArrayList<>();
	private static final ArrayDeque<Vec3> TRAIL = new ArrayDeque<>();
	private static final long CIRCLE_MS = 1050;
	private static final long BEAM_MS = 1300;
	private static final long TARGET_MS = 4000;
	private static final int SIDES = 64;
	private static boolean wasOnGround = true;
	private static Object lastLevel;
	private static LivingEntity target;
	private static long targetSince;

	public static void init() {
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (level.isClientSide() && MincedClient.effects) {
				if (entity instanceof LivingEntity living && !living.isInvisible()) {
					target = living;
					targetSince = System.currentTimeMillis();
				}
				CatLean.hit(entity);
				if (Feature.HIT_SPARKS.on) {
					for (int i = 0; i  TARGET_MS || target.isInvisible())) target = null;

		if (wasOnGround && !player.onGround() && player.getDeltaMovement().y > 0) {
			CIRCLES.add(new Timed(new Vec3(player.getX(), player.getY() + 0.02, player.getZ()), now));
		}
		wasOnGround = player.onGround();

		if (!TRAIL.isEmpty() && TRAIL.peekLast().distanceTo(player.position()) > 8) TRAIL.clear();
		TRAIL.addLast(player.position());
		while (TRAIL.size() > 22) TRAIL.removeFirst();

		if (Feature.PARTICLES.active()) {
			for (int i = 0; i < 3; i++) {
				mc.level.addParticle(new DustParticleOptions(i == 0 ? 0xFFFFFF : Sky.accent() & 0xFFFFFF, 0.55f),
						player.getX() + (Math.random() - 0.5) * 22, player.getY() + Math.random() * 8,
						player.getZ() + (Math.random() - 0.5) * 22, 0, 0.01, 0);
			}
		}
	}

	public static void render(WorldRenderContext context) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (!MincedClient.effects || player == null || mc.level == null) return;

		int rgb = Sky.accent() & 0xFFFFFF;
		int secondRgb = Draw.brighten(0xFF000000 | rgb, 0.45f) & 0xFFFFFF;
		Vec3 camera = context.worldState().cameraRenderState.pos;
		float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
		long now = System.currentTimeMillis();
		double time = (now % 1_000_000L) / 1000.0;

		PoseStack matrices = context.matrices();
		matrices.pushPose();
		matrices.translate(-camera.x, -camera.y, -camera.z);
		Draw draw = new Draw(context.consumers().getBuffer(RenderTypes.debugFilledBox()), matrices.last().pose());

		CIRCLES.removeIf(c -> now - c.start >= CIRCLE_MS);
		if (Feature.JUMP_CIRCLE.on) {
			for (Timed c : CIRCLES) {
				double age = (now - c.start) / (double) CIRCLE_MS;
				double ease = 1.0 - Math.pow(1.0 - age, 3.0);
				double fade = Math.pow(1.0 - age, 1.4);

				double radius = 0.25 + 1.45 * ease;
				Vec3 pos = c.pos.add(0, ease * 0.08, 0);

				draw.ring(pos, radius * 0.45, radius, SIDES,
						Draw.argb(0, rgb),
						Draw.argb(175 * fade, rgb),
						time * 3.0);

				draw.ring(pos, radius, radius + 0.14 * (1.0 - age * 0.4), SIDES,
						Draw.argb(140 * fade, secondRgb),
						Draw.argb(0, rgb),
						time * 3.0);

				double step = (Math.PI * 2.0) / SIDES;
				for (int i = 0; i < SIDES; i++) {
					Vec3 p1 = around(pos, radius, i * step);
					Vec3 p2 = around(pos, radius, (i + 1) * step);
					draw.glowLine(p1, p2, 0.008,
							Draw.argb(235 * fade, 0xFFFFFF),
							Draw.argb(235 * fade, secondRgb));
				}
			}
		}

		BEAMS.removeIf(b -> now - b.start >= BEAM_MS);
		for (Timed b : BEAMS) {
			double age = (now - b.start) / (double) BEAM_MS;
			double fade = Math.pow(1.0 - age, 1.3);
			for (int layer = 0; layer < 3; layer++) {
				double r = (0.10 + layer * 0.18) * (1.0 - age * 0.7);
				for (int i = 0; i < 24; i++) {
					Vec3 a = around(b.pos, r, i * Math.PI / 12);
					Vec3 c = around(b.pos, r, (i + 1) * Math.PI / 12);
					int low = Draw.argb((210 - layer * 60) * fade, layer == 0 ? 0xFFFFFF : rgb);
					draw.quad(a, low, c, low, c.add(0, 16, 0), Draw.argb(0, rgb), a.add(0, 16, 0), Draw.argb(0, rgb));
				}
			}
			draw.ring(b.pos.add(0, 0.04, 0), age * 1.8, age * 3.2, SIDES,
					Draw.argb(0, rgb), Draw.argb(210 * fade, rgb), time * 4.0);
		}

		if (Feature.BLOCK_OUTLINE.on && mc.hitResult instanceof BlockHitResult hit
				&& hit.getType() == HitResult.Type.BLOCK) {
			outline(draw, mc, hit.getBlockPos(), Draw.argb(185 + 65 * Math.sin(time * 4.5), rgb));
		}

		if (!mc.options.getCameraType().isFirstPerson() && !player.isInvisible()) {
			Vec3 pos = player.getPosition(partial);
			if (Feature.HAT.on) hat(draw, pos, player.getBbHeight(), time, rgb);
			if (Feature.WINGS.on) wings(draw, pos, Math.toRadians(player.yBodyRot), time, rgb);
			if (Feature.TRAIL.on) trail(draw, pos, time, rgb);
		}

		if (target != null) {
			Vec3 base = target.getPosition(partial);
			double fade = Mth.clamp((TARGET_MS - (now - targetSince)) / 500.0, 0.0, 1.0);
			double orbit = target.getBbWidth() * 0.62 + 0.45;
			double height = target.getBbHeight();
			if (Feature.ESP_CRYSTALS.on) crystals(draw, base, orbit, height, time, fade, rgb);
			if (Feature.ESP_SQUARES.on) squares(draw, base, orbit, height, time, fade, rgb);
			if (Feature.ESP_RING.on) scanRing(draw, base, orbit, height, time, fade, rgb);
			if (Feature.ESP_STARS.on) stars(draw, base, orbit, height, time, fade, rgb);
		}
		matrices.popPose();
	}

	private static Vec3 around(Vec3 center, double radius, double angle) {
		return center.add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
	}

	private static void hat(Draw draw, Vec3 pos, float height, double time, int rgb) {
		double top = pos.y + height;
		Vec3 rim = new Vec3(pos.x, top - 0.04, pos.z);
		Vec3 apex = new Vec3(pos.x, top + 0.32, pos.z);
		double radius = 0.62;
		double step = (Math.PI * 2.0) / SIDES;

		int apexColor = Draw.argb(175, 0xFFFFFF);
		int midColor = Draw.argb(185, Draw.brighten(0xFF000000 | rgb, 0.35f) & 0xFFFFFF);

		for (int i = 0; i < SIDES; i++) {
			double a1 = i * step;
			double a2 = (i + 1) * step;

			float wave1 = (float) (0.5 + 0.5 * Math.sin(a1 * 2.0 + time * 2.5));
			float wave2 = (float) (0.5 + 0.5 * Math.sin(a2 * 2.0 + time * 2.5));

			int c1 = Draw.lerpColor(Draw.argb(195, rgb), midColor, wave1);
			int c2 = Draw.lerpColor(Draw.argb(195, rgb), midColor, wave2);

			Vec3 p1 = around(rim, radius, a1);
			Vec3 p2 = around(rim, radius, a2);

			draw.quad(p1, c1, p2, c2, apex, apexColor, apex, apexColor);
			draw.glowLine(p1, p2, 0.007, Draw.argb(240, 0xFFFFFF), c2);
		}

		draw.ring(rim, radius, radius + 0.07, SIDES, Draw.argb(150, rgb), Draw.argb(0, rgb), time * 2.5);
	}

	private static void wings(Draw draw, Vec3 pos, double yaw, double time, int rgb) {
		Vec3 forward = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
		Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
		Vec3 back = forward.scale(-1);
		double flap = 0.35 + Math.sin(time * 3.2) * 0.25;
		Vec3 root = pos.add(back.scale(0.22)).add(0, 1.25, 0);

		for (int side = -1; side <= 1; side += 2) {
			Vec3 out = right.scale(side * Math.cos(flap)).add(back.scale(Math.sin(flap)));
			Vec3 shoulder = root.add(right.scale(side * 0.1));
			for (int i = 0; i < 9; i++) {
				double part = i / 8.0;
				double length = 0.58 + 0.78 * Math.sin(part * 2.4 + 0.4);
				double lift = 0.78 - part * 1.48;
				Vec3 tip = shoulder.add(out.scale(length)).add(0, lift, 0);
				Vec3 mid = shoulder.add(out.scale(length * 0.55)).add(0, lift * 0.55 - 0.09, 0);
				Vec3 mid2 = shoulder.add(out.scale(length * 0.55)).add(0, lift * 0.55 + 0.09, 0);

				draw.quad(shoulder, Draw.argb(230, 0xFFFFFF), mid, Draw.argb(165, rgb),
						tip, Draw.argb(15, rgb), mid2, Draw.argb(165, rgb));
				draw.glowLine(shoulder, tip, 0.006, Draw.argb(210, 0xFFFFFF), Draw.argb(40, rgb));
			}
		}
	}

	private static void trail(Draw draw, Vec3 pos, double time, int rgb) {
		List<Vec3> points = new ArrayList<>(TRAIL);
		if (points.size() < 2) return;
		points.set(points.size() - 1, pos);

		int brightRgb = Draw.brighten(0xFF000000 | rgb, 0.4f) & 0xFFFFFF;

		for (int i = 0; i + 1 < points.size(); i++) {
			Vec3 a = points.get(i);
Vec3 b = points.get(i + 1);
if (a.distanceToSqr(b) < 0.0002) continue;
double f1 = (double) i / (points.size() - 1);
double f2 = (double) (i + 1) / (points.size() - 1);
int midA = Draw.argb(165 * f1, rgb);
int midB = Draw.argb(165 * f2, rgb);
int edgeA = Draw.argb(0, rgb);
int edgeB = Draw.argb(0, rgb);
draw.quad(a.add(0, 0.12, 0), edgeA, b.add(0, 0.12, 0), edgeB,
b.add(0, 0.52, 0), midB, a.add(0, 0.52, 0), midA);
draw.quad(a.add(0, 0.52, 0), midA, b.add(0, 0.52, 0), midB,
b.add(0, 0.95, 0), edgeB, a.add(0, 0.95, 0), edgeA);
draw.glowLine(a.add(0, 0.52, 0), b.add(0, 0.52, 0), 0.009,
Draw.argb(230 * f1, brightRgb), Draw.argb(230 * f2, brightRgb));
}
}
private static void crystals(Draw draw, Vec3 base, double orbit, double height, double time, double fade, int rgb) {
for (int i = 0; i < 8; i++) {
double angle = time * 1.5 + i * Math.PI * 2 / 8;
double y = height * (0.18 + 0.72 * ((i * 3) % 8) / 7.0) + Math.sin(time * 3.2 + i) * 0.09;
Vec3 c = around(base, orbit, angle).add(0, y, 0);
Vec3 top = c.add(0, 0.21, 0);
Vec3 bottom = c.add(0, -0.21, 0);
for (int k = 0; k < 4; k++) {
double a = time * 2.2 + i + k * Math.PI / 2;
Vec3 p = around(c, 0.075, a);
Vec3 q = around(c, 0.075, a + Math.PI / 2);
int light = Draw.argb((125 + k * 25) * fade, rgb);
int tip = Draw.argb(235 * fade, 0xFFFFFF);
int dark = Draw.argb((75 + k * 20) * fade, rgb);
draw.quad(p, light, q, light, top, tip, top, tip);
draw.quad(q, dark, p, dark, bottom, light, bottom, light);
int edgeCol = Draw.argb(200 * fade, 0xFFFFFF);
draw.glowLine(p, top, 0.004, light, edgeCol);
draw.glowLine(p, bottom, 0.004, light, edgeCol);
draw.glowLine(p, q, 0.004, light, light);
}
}
}
private static void squares(Draw draw, Vec3 base, double orbit, double height, double time, double fade, int rgb) {
for (int i = 0; i < 12; i++) {
double angle = -time * 1.4 + i * Math.PI / 6;
Vec3 c = around(base, orbit, angle).add(0, height * (0.2 + 0.7 * (i % 3) / 2.0), 0);
Vec3 tangent = new Vec3(-Math.sin(angle), 0, Math.cos(angle));
double spin = time * 2.2 + i;
square(draw, c, tangent, 0.18, spin, Draw.argb(55 * fade, rgb));
square(draw, c, tangent, 0.11, spin, Draw.argb(140 * fade, rgb));
square(draw, c, tangent, 0.055, spin, Draw.argb(245 * fade, 0xFFFFFF));
}
}
private static void square(Draw draw, Vec3 c, Vec3 tangent, double size, double spin, int color) {
Vec3 a = tangent.scale(Math.cos(spin) * size).add(0, Math.sin(spin) * size, 0);
Vec3 b = tangent.scale(-Math.sin(spin) * size).add(0, Math.cos(spin) * size, 0);
draw.quad(c.add(a), color, c.add(b), color, c.subtract(a), color, c.subtract(b), color);
}
private static void scanRing(Draw draw, Vec3 base, double orbit, double height, double time, double fade, int rgb) {
double y = height * (0.5 + 0.48 * Math.sin(time * 2.8));
double tail = -Math.cos(time * 2.8) * 0.48;
double step = (Math.PI * 2.0) / SIDES;
for (int i = 0; i < SIDES; i++) {
double a = i * step;
double b = (i + 1) * step;
Vec3 p = around(base, orbit, a).add(0, y, 0);
Vec3 q = around(base, orbit, b).add(0, y, 0);
int bright = Draw.argb(215 * fade, rgb);
int clear = Draw.argb(0, rgb);
draw.quad(p, bright, q, bright, q.add(0, tail, 0), clear, p.add(0, tail, 0), clear);
draw.glowLine(p, q, 0.011, Draw.argb(250 * fade, 0xFFFFFF), Draw.argb(250 * fade, rgb));
}
}
private static void stars(Draw draw, Vec3 base, double orbit, double height, double time, double fade, int rgb) {
for (int i = 0; i < 16; i++) {
double angle = time * 1.15 + i * 2.4;
Vec3 c = around(base, orbit * (0.82 + 0.25 * Math.sin(time * 1.5 + i)), angle)
.add(0, height * ((i * 0.137 + time * 0.22) % 1.0), 0);
double s = 0.045 + 0.025 * Math.sin(time * 6 + i);
int col = Draw.argb(235 * fade, i % 3 == 0 ? 0xFFFFFF : rgb);
draw.glowPoint(c, s, col);
}
}
private static void outline(Draw draw, Minecraft mc, BlockPos pos, int color) {
VoxelShape shape = mc.level.getBlockState(pos).getShape(mc.level, pos);
if (shape.isEmpty()) return;
AABB box = shape.bounds().move(pos.getX(), pos.getY(), pos.getZ()).inflate(0.004);
double[] xs = {box.minX, box.maxX}, ys = {box.minY, box.maxY}, zs = {box.minZ, box.maxZ};
for (int i = 0; i < 2; i++) {
for (int j = 0; j < 2; j++) {
draw.glowLine(new Vec3(xs[0], ys[i], zs[j]), new Vec3(xs[1], ys[i], zs[j]), 0.006, color, color);
draw.glowLine(new Vec3(xs[i], ys[0], zs[j]), new Vec3(xs[i], ys[1], zs[j]), 0.006, color, color);
draw.glowLine(new Vec3(xs[i], ys[j], zs[0]), new Vec3(xs[i], ys[j], zs[1]), 0.006, color, color);
}
}
}
}
