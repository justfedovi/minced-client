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

/** Эффекты в мире. Всё рисуется с проверкой глубины: сквозь стены ничего не видно. */
public final class Effects {
	private record Timed(Vec3 pos, long start) {}

	private static final List<Timed> CIRCLES = new ArrayList<>();
	private static final List<Timed> BEAMS = new ArrayList<>();
	private static final ArrayDeque<Vec3> TRAIL = new ArrayDeque<>();
	private static final long CIRCLE_MS = 900;
	private static final long BEAM_MS = 1200;
	private static final long TARGET_MS = 4000;
	private static final int SIDES = 48;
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
					for (int i = 0; i < 16; i++) {
						level.addParticle(ParticleTypes.END_ROD,
								entity.getX(), entity.getY() + entity.getBbHeight() * 0.6, entity.getZ(),
								(Math.random() - 0.5) * 0.4, (Math.random() - 0.3) * 0.4, (Math.random() - 0.5) * 0.4);
					}
				}
			}
			return InteractionResult.PASS;
		});
	}

	public static LivingEntity target() {
		return target;
	}

	public static void tick(Minecraft mc) {
		LocalPlayer player = mc.player;
		if (mc.level != lastLevel) {
			lastLevel = mc.level;
			CIRCLES.clear();
			BEAMS.clear();
			TRAIL.clear();
			target = null;
		}
		if (player == null || mc.level == null || mc.isPaused()) return;

		long now = System.currentTimeMillis();
		if (target != null && !target.isAlive()) {
			if (Feature.KILL_BEAM.active()) BEAMS.add(new Timed(target.position(), now));
			target = null;
		}
		if (target != null && (now - targetSince > TARGET_MS || target.isInvisible())) target = null;

		if (wasOnGround && !player.onGround() && player.getDeltaMovement().y > 0) {
			CIRCLES.add(new Timed(new Vec3(player.getX(), player.getY() + 0.03, player.getZ()), now));
		}
		wasOnGround = player.onGround();

		// после телепорта не тянем след через весь мир
		if (!TRAIL.isEmpty() && TRAIL.peekLast().distanceTo(player.position()) > 8) TRAIL.clear();
		TRAIL.addLast(player.position());
		while (TRAIL.size() > 14) TRAIL.removeFirst();

		if (Feature.PARTICLES.active()) {
			for (int i = 0; i < 3; i++) {
				mc.level.addParticle(new DustParticleOptions(i == 0 ? 0xFFFFFF : Sky.accent() & 0xFFFFFF, 0.5f),
						player.getX() + (Math.random() - 0.5) * 24, player.getY() + Math.random() * 8,
						player.getZ() + (Math.random() - 0.5) * 24, 0, 0, 0);
			}
		}
	}

	public static void render(WorldRenderContext context) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (!MincedClient.effects || player == null || mc.level == null) return;

		int rgb = Sky.accent() & 0xFFFFFF;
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
				double radius = 0.3 + 1.4 * Math.sqrt(age);
				ring(draw, c.pos, radius * 0.6, radius, Draw.argb(0, rgb), Draw.argb(220 * (1 - age), rgb));
				ring(draw, c.pos, radius, radius + 0.05, Draw.argb(255 * (1 - age), 0xFFFFFF),
						Draw.argb(0, rgb));
			}
		}

		BEAMS.removeIf(b -> now - b.start >= BEAM_MS);
		for (Timed b : BEAMS) {
			double age = (now - b.start) / (double) BEAM_MS;
			for (int layer = 0; layer < 3; layer++) {
				double r = (0.12 + layer * 0.16) * (1 - age);
				for (int i = 0; i < 16; i++) {
					Vec3 a = around(b.pos, r, i * Math.PI / 8), c = around(b.pos, r, (i + 1) * Math.PI / 8);
					int low = Draw.argb((180 - layer * 55) * (1 - age), layer == 0 ? 0xFFFFFF : rgb);
					draw.quad(a, low, c, low, c.add(0, 14, 0), Draw.argb(0, rgb), a.add(0, 14, 0), Draw.argb(0, rgb));
				}
			}
			ring(draw, b.pos.add(0, 0.05, 0), age * 2, age * 3, Draw.argb(0, rgb), Draw.argb(200 * (1 - age), rgb));
		}

		if (Feature.BLOCK_OUTLINE.on && mc.hitResult instanceof BlockHitResult hit
				&& hit.getType() == HitResult.Type.BLOCK) {
			outline(draw, mc, hit.getBlockPos(), Draw.argb(170 + 70 * Math.sin(time * 4), rgb));
		}

		if (!mc.options.getCameraType().isFirstPerson() && !player.isInvisible()) {
			Vec3 pos = player.getPosition(partial);
			if (Feature.HAT.on) hat(draw, pos, player.getBbHeight(), rgb);
			if (Feature.WINGS.on) wings(draw, pos, Math.toRadians(player.yBodyRot), time, rgb);
			if (Feature.TRAIL.on) trail(draw, pos, rgb);
		}

		if (target != null) {
			Vec3 base = target.getPosition(partial);
			double fade = Math.max(0, Math.min(1, (TARGET_MS - (now - targetSince)) / 500.0));
			double orbit = target.getBbWidth() * 0.6 + 0.45;
			double height = target.getBbHeight();
			if (Feature.ESP_CRYSTALS.on) crystals(draw, base, orbit, height, time, fade, rgb);
			if (Feature.ESP_SQUARES.on) squares(draw, base, orbit, height, time, fade);
			if (Feature.ESP_RING.on) scanRing(draw, base, orbit, height, time, fade, rgb);
			if (Feature.ESP_STARS.on) stars(draw, base, orbit, height, time, fade, rgb);
		}
		matrices.popPose();
	}

	private static Vec3 around(Vec3 center, double radius, double angle) {
		return center.add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
	}

	private static void ring(Draw draw, Vec3 center, double inner, double outer, int innerColor, int outerColor) {
		for (int i = 0; i < SIDES; i++) {
			double a = Math.PI * 2 * i / SIDES, b = Math.PI * 2 * (i + 1) / SIDES;
			draw.quad(around(center, inner, a), innerColor, around(center, inner, b), innerColor,
					around(center, outer, b), outerColor, around(center, outer, a), outerColor);
		}
	}

	private static void hat(Draw draw, Vec3 pos, float height, int rgb) {
		double top = pos.y + height;
		Vec3 rim = new Vec3(pos.x, top - 0.05, pos.z);
		Vec3 apex = new Vec3(pos.x, top + 0.3, pos.z);
		int rimColor = Draw.argb(190, rgb), apexColor = Draw.argb(110, 0xFFFFFF);
		for (int i = 0; i < SIDES; i++) {
			draw.quad(around(rim, 0.6, Math.PI * 2 * i / SIDES), rimColor,
					around(rim, 0.6, Math.PI * 2 * (i + 1) / SIDES), rimColor, apex, apexColor, apex, apexColor);
		}
		ring(draw, rim, 0.6, 0.63, -1, Draw.argb(0, rgb));
	}

	/** Крылья из светящихся перьев, плавно машут. */
	private static void wings(Draw draw, Vec3 pos, double yaw, double time, int rgb) {
		Vec3 forward = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
		Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
		Vec3 back = forward.scale(-1);
		double flap = 0.35 + Math.sin(time * 3) * 0.25;
		Vec3 root = pos.add(back.scale(0.22)).add(0, 1.25, 0);
		for (int side = -1; side <= 1; side += 2) {
			Vec3 out = right.scale(side * Math.cos(flap)).add(back.scale(Math.sin(flap)));
			Vec3 shoulder = root.add(right.scale(side * 0.1));
			for (int i = 0; i < 8; i++) {
				double part = i / 7.0;
				double length = 0.55 + 0.75 * Math.sin(part * 2.4 + 0.4);
				double lift = 0.75 - part * 1.45;
				Vec3 tip = shoulder.add(out.scale(length)).add(0, lift, 0);
				Vec3 mid = shoulder.add(out.scale(length * 0.55)).add(0, lift * 0.55 - 0.09, 0);
				Vec3 mid2 = shoulder.add(out.scale(length * 0.55)).add(0, lift * 0.55 + 0.09, 0);
				draw.quad(shoulder, Draw.argb(220, 0xFFFFFF), mid, Draw.argb(150, rgb),
						tip, Draw.argb(20, rgb), mid2, Draw.argb(150, rgb));
			}
		}
	}

	private static void trail(Draw draw, Vec3 pos, int rgb) {
		List<Vec3> points = new ArrayList<>(TRAIL);
		if (points.isEmpty()) return;
		points.set(points.size() - 1, pos);
		for (int i = 0; i + 1 < points.size(); i++) {
			Vec3 a = points.get(i), b = points.get(i + 1);
			if (a.distanceToSqr(b) < 0.0004) continue;
			int ca = Draw.argb(140.0 * i / points.size(), rgb);
			int cb = Draw.argb(140.0 * (i + 1) / points.size(), rgb);
			draw.quad(a.add(0, 0.15, 0), ca, b.add(0, 0.15, 0), cb, b.add(0, 0.9, 0), cb, a.add(0, 0.9, 0), ca);
		}
	}

	private static void crystals(Draw draw, Vec3 base, double orbit, double height, double time, double fade, int rgb) {
		for (int i = 0; i < 10; i++) {
			double angle = time * 1.6 + i * Math.PI * 2 / 10;
			double y = height * (0.15 + 0.8 * ((i * 3) % 10) / 9.0) + Math.sin(time * 3 + i) * 0.08;
			Vec3 c = around(base, orbit, angle).add(0, y, 0);
			Vec3 top = c.add(0, 0.19, 0), bottom = c.add(0, -0.19, 0);
			for (int k = 0; k < 4; k++) {
				double a = time * 2 + i + k * Math.PI / 2;
				Vec3 p = around(c, 0.07, a), q = around(c, 0.07, a + Math.PI / 2);
				int light = Draw.argb((110 + k * 30) * fade, rgb);
				int tip = Draw.argb(220 * fade, 0xFFFFFF);
				int dark = Draw.argb((70 + k * 20) * fade, rgb);
				draw.quad(p, light, q, light, top, tip, top, tip);
				draw.quad(q, dark, p, dark, bottom, light, bottom, light);
			}
		}
	}

	/** Красные светящиеся квадраты, кружащие вокруг цели. */
	private static void squares(Draw draw, Vec3 base, double orbit, double height, double time, double fade) {
		for (int i = 0; i < 12; i++) {
			double angle = -time * 1.3 + i * Math.PI / 6;
			Vec3 c = around(base, orbit, angle).add(0, height * (0.2 + 0.7 * (i % 3) / 2.0), 0);
			Vec3 tangent = new Vec3(-Math.sin(angle), 0, Math.cos(angle));
			square(draw, c, tangent, 0.17, time * 2 + i, Draw.argb(70 * fade, 0xFF2030));
			square(draw, c, tangent, 0.09, time * 2 + i, Draw.argb(230 * fade, 0xFF9090));
		}
	}

	private static void square(Draw draw, Vec3 c, Vec3 tangent, double size, double spin, int color) {
		Vec3 a = tangent.scale(Math.cos(spin) * size).add(0, Math.sin(spin) * size, 0);
		Vec3 b = tangent.scale(-Math.sin(spin) * size).add(0, Math.cos(spin) * size, 0);
		draw.quad(c.add(a), color, c.add(b), color, c.subtract(a), color, c.subtract(b), color);
	}

	/** Кольцо, скользящее вверх-вниз с размытым хвостом. */
	private static void scanRing(Draw draw, Vec3 base, double orbit, double height, double time, double fade, int rgb) {
		double y = height * (0.5 + 0.5 * Math.sin(time * 3));
		double tail = -Math.cos(time * 3) * 0.35;
		for (int i = 0; i < SIDES; i++) {
			double a = Math.PI * 2 * i / SIDES, b = Math.PI * 2 * (i + 1) / SIDES;
			Vec3 p = around(base, orbit, a).add(0, y, 0), q = around(base, orbit, b).add(0, y, 0);
			int bright = Draw.argb(230 * fade, rgb), clear = Draw.argb(0, rgb);
			draw.quad(p, bright, q, bright, q.add(0, tail, 0), clear, p.add(0, tail, 0), clear);
			draw.line(p, q, 0.012, Draw.argb(255 * fade, 0xFFFFFF));
		}
	}

	private static void stars(Draw draw, Vec3 base, double orbit, double height, double time, double fade, int rgb) {
		for (int i = 0; i < 16; i++) {
			double angle = time * 1.1 + i * 2.4;
			Vec3 c = around(base, orbit * (0.8 + 0.3 * Math.sin(time + i)), angle)
					.add(0, height * ((i * 0.137 + time * 0.25) % 1.0), 0);
			double s = 0.07 + 0.04 * Math.sin(time * 6 + i);
			int color = Draw.argb(240 * fade, i % 3 == 0 ? 0xFFFFFF : rgb);
			draw.line(c.add(-s, 0, 0), c.add(s, 0, 0), 0.012, color);
			draw.line(c.add(0, -s, 0), c.add(0, s, 0), 0.012, color);
			draw.line(c.add(0, 0, -s), c.add(0, 0, s), 0.012, color);
		}
	}

	private static void outline(Draw draw, Minecraft mc, BlockPos pos, int color) {
		VoxelShape shape = mc.level.getBlockState(pos).getShape(mc.level, pos);
		if (shape.isEmpty()) return;
		AABB box = shape.bounds().move(pos.getX(), pos.getY(), pos.getZ()).inflate(0.004);
		double[] xs = {box.minX, box.maxX}, ys = {box.minY, box.maxY}, zs = {box.minZ, box.maxZ};
		for (int i = 0; i < 2; i++) {
			for (int j = 0; j < 2; j++) {
				draw.line(new Vec3(xs[0], ys[i], zs[j]), new Vec3(xs[1], ys[i], zs[j]), 0.008, color);
				draw.line(new Vec3(xs[i], ys[0], zs[j]), new Vec3(xs[i], ys[1], zs[j]), 0.008, color);
				draw.line(new Vec3(xs[i], ys[j], zs[0]), new Vec3(xs[i], ys[j], zs[1]), 0.008, color);
			}
		}
	}
}
