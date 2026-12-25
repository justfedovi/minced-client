package net.minced.client;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Все функции меню. Состояние сохраняется в config/minced.properties. */
public enum Feature {
	ESP_CRYSTALS(Group.TARGET, "Кристаллы", true),
	ESP_SQUARES(Group.TARGET, "Квадраты", false),
	ESP_RING(Group.TARGET, "Кольцо", true),
	ESP_STARS(Group.TARGET, "Звёзды", false),
	KILL_BEAM(Group.TARGET, "Луч при победе", true),
	HIT_SPARKS(Group.TARGET, "Искры удара", true),

	HAT(Group.PLAYER, "Шляпа", true),
	WINGS(Group.PLAYER, "Крылья", true),
	TRAIL(Group.PLAYER, "След", true),
	JUMP_CIRCLE(Group.PLAYER, "Круги прыжка", true),
	COMET(Group.PLAYER, "Комета", true),
	HAND_FIRE(Group.PLAYER, "Огонь на руках", true),

	MIRROR(Group.WORLD, "Зеркальный мир", true),
	PARTICLES(Group.WORLD, "Частицы мира", true),
	BLOCK_OUTLINE(Group.WORLD, "Обводка блока", true),

	TOP_BAR(Group.HUD, "Верхняя панель", true),
	TARGET_HP(Group.HUD, "Здоровье цели", true),
	POTIONS(Group.HUD, "Зелья", true),
	KEYBINDS(Group.HUD, "Клавиши", false),
	INVENTORY(Group.HUD, "Инвентарь", false),
	NOTIFICATIONS(Group.HUD, "Уведомления", true);

	public enum Group {
		TARGET("Цель"), PLAYER("Игрок"), WORLD("Мир"), HUD("Интерфейс");

		public final String title;

		Group(String title) {
			this.title = title;
		}
	}

	public final Group group;
	public final String title;
	public boolean on;

	Feature(Group group, String title, boolean on) {
		this.group = group;
		this.title = title;
		this.on = on;
	}

	/** Включена сама функция и общий выключатель (J). */
	public boolean active() {
		return on && MincedClient.effects;
	}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("minced.properties");
	}

	public static void load() {
		if (!Files.exists(file())) return;
		Properties p = new Properties();
		try (Reader in = Files.newBufferedReader(file())) {
			p.load(in);
		} catch (IOException e) {
			return;
		}
		for (Feature f : values()) f.on = Boolean.parseBoolean(p.getProperty(f.name(), String.valueOf(f.on)));
		Sky.select(p.getProperty("sky"));
	}

	public static void save() {
		Properties p = new Properties();
		for (Feature f : values()) p.setProperty(f.name(), String.valueOf(f.on));
		p.setProperty("sky", Sky.themeName());
		try (Writer out = Files.newBufferedWriter(file())) {
			p.store(out, "Minced Client");
		} catch (IOException ignored) {
			// настройки просто не сохранятся
		}
	}
}
