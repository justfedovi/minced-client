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

		// после телепорта не тянем след через весь мир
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

		// 1. Jump Circles (многослойные неоновые круги при прыжке в стиле Expensive)
		CIRCLES.removeIf(c -> now - c.start >= CIRCLE_MS);
		if (Feature.JUMP_CIRCLE.on) {
			for (Timed c : CIRCLES) {
				double age = (now - c.start) / (double) CIRCLE_MS;
				double ease = 1.0 - Math.pow(1.0 - age, 3.0);
				double fade = Math.pow(1.0 - age, 1.4);

				double radius = 0.25 + 1.45 * ease;
				Vec3 pos = c.pos.add(0, ease * 0.08, 0);

				// Внутренний мягкий градиентный шлейф
				draw.ring(pos, radius * 0.45, radius, SIDES,
						Draw.argb(0, rgb),
						Draw.argb(175 * fade, rgb),
						time * 3.0);

				// Внешнее мягкое рассеивание
				draw.ring(pos, radius, radius + 0.14 * (1.0 - age * 0.4), SIDES,
						Draw.argb(140 * fade, secondRgb),
						Draw.argb(0, rgb),
						time * 3.0);

				// Тонкий яркий неоновый обод по контуру кольца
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

		// 2. Kill Beam (луч при убийстве)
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

		// 3. Неоновая обводка блока под прицелом
		if (Feature.BLOCK_OUTLINE.on && mc.hitResult instanceof BlockHitResult hit
				&& hit.getType() == HitResult.Type.BLOCK) {
			outline(draw, mc, hit.getBlockPos(), Draw.argb(185 + 65 * Math.sin(time * 4.5), rgb));
		}

		// 4. Визуалы на игроке от третьего лица (F5)
		if (!mc.options.getCameraType().isFirstPerson() && !player.isInvisible()) {
			Vec3 pos = player.getPosition(partial);
			if (Feature.HAT.on) hat(draw, pos, player.getBbHeight(), time, rgb);
			if (Feature.WINGS.on) wings(draw, pos, Math.toRadians(player.yBodyRot), time, rgb);
			if (Feature.TRAIL.on) trail(draw, pos, time, rgb);
		}

		// 5. Target ESP вокруг выбранной цели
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

	/** Китайская шляпа (China Hat) с градиентом и светящимся ободом в стиле Expensive. */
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

			// Плавный перелив яркости по окружности шляпы
			float wave1 = (float) (0.5 + 0.5 * Math.sin(a1 * 2.0 + time * 2.5));
			float wave2 = (float) (0.5 + 0.5 * Math.sin(a2 * 2.0 + time * 2.5));

			int c1 = Draw.lerpColor(Draw.argb(195, rgb), midColor, wave1);
			int c2 = Draw.lerpColor(Draw.argb(195, rgb), midColor, wave2);

			Vec3 p1 = around(rim, radius, a1);
			Vec3 p2 = around(rim, radius, a2);

			draw.quad(p1, c1, p2, c2, apex, apexColor, apex, apexColor);
			// Неоновый кант по краю шляпы
			draw.glowLine(p1, p2, 0.007, Draw.argb(240, 0xFFFFFF), c2);
		}

		// Мягкое внешнее свечение под полями шляпы
		draw.ring(rim, radius, radius + 0.07, SIDES, Draw.argb(150, rgb), Draw.argb(0, rgb), time * 2.5);
	}

	/** Крылья из светящихся перьев с двухслойным градиентом. */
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
