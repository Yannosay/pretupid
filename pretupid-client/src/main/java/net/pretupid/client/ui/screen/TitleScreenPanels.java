package net.pretupid.client.ui.screen;

import net.pretupid.client.network.ServerConnector;
import net.pretupid.client.platform.Gfx;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.pretupid.client.PretupidClient;
import net.pretupid.client.menu.MenuPanels;
import net.pretupid.client.ui.screen.page.NewsPage;

final class TitleScreenPanels {
	private static final int MIN_SCREEN_WIDTH = 420;
	private static final int MIN_PANEL_WIDTH = 90;
	private static final int LOGO_HALF_WIDTH = 140;
	private static final int LOGO_BOTTOM = 92;
	private static final int MAX_PANEL_WIDTH = 150;
	private static final int PADDING = MenuPanels.PADDING;

	private boolean visible;
	private int panelWidth;
	private int top;
	private int leftX;
	private int rightX;

	boolean visible() {
		return visible;
	}

	void hide() {
		visible = false;
	}

	void init(Screen screen, List<AbstractWidget> widgets) {
		PretupidClient client = PretupidClient.get();
		visible = client.settings().titleScreenPanels.enabled() && screen.width >= MIN_SCREEN_WIDTH;
		if (!visible) {
			return;
		}
		panelWidth = Math.min(MAX_PANEL_WIDTH, screen.width / 2 - 100 - 2 * PADDING - 8);
		if (panelWidth < MIN_PANEL_WIDTH) {
			visible = false;
			return;
		}
		boolean overlapsLogo = PADDING + 4 + panelWidth > screen.width / 2 - LOGO_HALF_WIDTH;
		top = overlapsLogo ? LOGO_BOTTOM : 32;
		leftX = PADDING + 4;
		rightX = screen.width - PADDING - 4 - panelWidth;
		boolean canRejoin = MenuPanels.canRejoin();
		int tallest = Math.max(MenuPanels.accountHeight(), MenuPanels.newsHeight());
		if (top + tallest > screen.height - 34) {
			visible = false;
			return;
		}
		if (canRejoin) {
			widgets.add(rejoinButton(screen, leftX, top, panelWidth));
		}
		widgets.add(newsButton(rightX, top, panelWidth));
	}

	static Button rejoinButton(Screen screen, int x, int y, int width) {
		String address = PretupidClient.get().settings().lastServerAddress.get();
		String name = PretupidClient.get().settings().lastServerName.get();
		return Button.builder(MenuPanels.rejoinLabel(Minecraft.getInstance().font, width), button -> ServerConnector.connect(screen, address, name))
			.bounds(x + PADDING, y + MenuPanels.ACCOUNT_BODY, width - 2 * PADDING, MenuPanels.BUTTON_HEIGHT)
			.tooltip(Tooltip.create(Component.literal(address)))
			.build();
	}

	static Button newsButton(int x, int y, int width) {
		return Button.builder(Component.translatable("pretupid.title.read_news"), button -> NewsPage.openMenu())
			.bounds(x + PADDING, y + MenuPanels.NEWS_BODY, width - 2 * PADDING, MenuPanels.BUTTON_HEIGHT)
			.build();
	}

	void render(Gfx graphics, int alpha) {
		if (!visible || alpha < 8) {
			return;
		}
		Font font = Minecraft.getInstance().font;
		MenuPanels.account(graphics, font, leftX, top, panelWidth, alpha);
		MenuPanels.news(graphics, font, rightX, top, panelWidth, alpha);
	}
}
