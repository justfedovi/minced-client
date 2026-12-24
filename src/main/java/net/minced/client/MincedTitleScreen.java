package net.minced.client;

import com.mojang.realmsclient.RealmsMainScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerSkinWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

public class MincedTitleScreen extends Screen {
	private record Item(String label, int x, int y, Runnable action) {}

	private final List<Item> items = new ArrayList<>();

	public MincedTitleScreen() {
		super(Component.literal(MincedClient.NAME));
	}

	@Override
	protected void init() {
		items.clear();
		int cx = width / 2;
		int y = height / 2 - 20;
		item("Singleplayer", cx, y, () -> minecraft.setScreen(new SelectWorldScreen(this)));
		item("Multiplayer", cx, y + 20, () -> minecraft.setScreen(new JoinMultiplayerScreen(this)));
		item("Minecraft Realms", cx, y + 40, () -> minecraft.setScreen(new RealmsMainScreen(this)));
		item("Settings", cx - 50, y + 68, () -> minecraft.setScreen(new OptionsScreen(this, minecraft.options)));
		item("Client", cx, y + 68, Sky::next);
		item("Quit", cx + 45, y + 68, minecraft::stop);

		// Крутящаяся модель вашего скина справа (можно вращать мышью)
		int modelHeight = Math.min(150, height - 40);
		PlayerSkinWidget model = new PlayerSkinWidget(80, modelHeight, minecraft.getEntityModels(),
				minecraft.getSkinManager().createLookup(minecraft.getGameProfile(), false));
		model.setPosition(Math.min(width - 90, cx + 110), (height - modelHeight) / 2);
		addRenderableWidget(model);
	}

	private void item(String label, int centerX, int y, Runnable action) {
		items.add(new Item(label, centerX - font.width(label) / 2, y, action));
	}

	private boolean hovered(Item i, double mx, double my) {
		return mx >= i.x - 3 && mx <= i.x + font.width(i.label) + 3 && my >= i.y - 4 && my <= i.y + 12;
	}

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
		g.fillGradient(0, 0, width, height, 0xFF14141C, 0xFF262A30);
		// падающие звёздочки
		long t = System.currentTimeMillis() / 40;
		for (int n = 0; n < 24; n++) {
			int x = (n * 97 + 31) % Math.max(1, width);
			int y = (int) ((t * (1 + n % 3) / 2 + n * 53) % (height + 20)) - 10;
			Hud.star(g, x, y, 4 + n % 5, 0x50FFFFFF);
		}
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
		super.render(g, mouseX, mouseY, delta);
		int total = 28 + font.width(MincedClient.NAME);
		int x = width / 2 - total / 2;
		int y = height / 2 - 52;
		Hud.star(g, x, y - 6, 22, -1);
		g.drawString(font, MincedClient.NAME, x + 28, y + 1, -1, true);
		for (Item i : items) {
			g.drawString(font, i.label, i.x, i.y, hovered(i, mouseX, mouseY) ? Sky.accent() : 0xFFD0D0D8, true);
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == 0) {
			for (Item i : items) {
				if (hovered(i, event.x(), event.y())) {
					i.action.run();
					return true;
				}
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return false;
	}
}
