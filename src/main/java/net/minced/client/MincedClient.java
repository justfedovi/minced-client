package net.minced.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public class MincedClient implements ClientModInitializer {
	public static final String NAME = "Minced Client";
	public static boolean effects = true;

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath("minced", path);
	}

	@Override
	public void onInitializeClient() {
		KeyMapping sky = key("key.minced.sky", GLFW.GLFW_KEY_K);
		KeyMapping comet = key("key.minced.effects", GLFW.GLFW_KEY_J);

		KeyMapping catlean = key("key.minced.catlean", GLFW.GLFW_KEY_H);

		KeyMapping gui = key("key.minced.gui", GLFW.GLFW_KEY_RIGHT_SHIFT);

		HudElementRegistry.addLast(id("hud"), Hud::render);
		WorldRenderEvents.BEFORE_TRANSLUCENT.register(Sky::render);
		WorldRenderEvents.BEFORE_TRANSLUCENT.register(Mirror::render);
		WorldRenderEvents.BEFORE_TRANSLUCENT.register(Effects::render);
		Feature.load();
		Effects.init();

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			// Заменяем стандартное главное меню на своё
			if (client.screen instanceof TitleScreen) client.setScreen(new MincedTitleScreen());
			while (gui.consumeClick()) client.setScreen(new ClickGui(client.screen));
			while (sky.consumeClick()) Sky.next();
			while (comet.consumeClick()) {
				effects = !effects;
				Island.show(effects ? "Эффекты включены" : "Эффекты выключены");
			}
			Effects.tick(client);
			HandFire.tick(client);
			if (Feature.COMET.active()) Comet.tick(client);
			Mirror.tick(client);
			while (catlean.consumeClick()) CatLean.toggle();
		});
	}

	private static KeyMapping key(String name, int code) {
		return KeyBindingHelper.registerKeyBinding(
				new KeyMapping(name, InputConstants.Type.KEYSYM, code, KeyMapping.Category.MISC));
	}
}
