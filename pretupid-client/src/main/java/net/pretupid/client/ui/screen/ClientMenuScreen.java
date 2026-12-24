package net.pretupid.client.ui.screen;

import net.pretupid.client.platform.Platform;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.pretupid.client.PretupidClient;
import net.pretupid.client.PretupidInfo;
import net.pretupid.client.module.Module;
import net.pretupid.client.ui.Draw;
import net.pretupid.client.ui.Easing;
import net.pretupid.client.ui.Icon;
import net.pretupid.client.ui.PretupidScreen;
import net.pretupid.client.ui.Theme;
import net.pretupid.client.ui.UiContext;
import net.pretupid.client.ui.UiIcon;
import net.pretupid.client.ui.screen.page.ClientSettingsPage;
import net.pretupid.client.ui.screen.page.CosmeticsPage;
import net.pretupid.client.ui.screen.page.FriendsPage;
import net.pretupid.client.ui.screen.page.NewsPage;
import net.pretupid.client.ui.StatusText;
import net.pretupid.client.ui.screen.page.ModsPage;
import net.pretupid.client.ui.screen.page.ModulesPage;
import net.pretupid.client.ui.screen.page.ProfilesPage;
import net.pretupid.client.ui.screen.page.SkinsPage;
import net.pretupid.client.util.Colors;

public final class ClientMenuScreen extends PretupidScreen {
	public enum Tab {
		MODULES("knowledge_book"),
		COSMETICS("name_tag"),
		FRIENDS("cake"),
		SKINS("leather_chestplate"),
		MODS("bundle"),
		PROFILES("writable_book"),
		NEWS("paper"),
		SETTINGS("comparator");

		private final Icon icon;

		Tab(String icon) {
			this.icon = Icon.item(icon);
		}

		public Icon icon() {
			return icon;
		}

		public Component label() {
			return Component.translatable("pretupid.tab." + name().toLowerCase(java.util.Locale.ROOT));
		}
	}

	private static final int TAB_HEIGHT = 24;
	private static final int TAB_ICON = 26;
	private static final int FOOTER = 17;
	private static final int PADDING = 10;
	private static Tab lastTab = Tab.MODULES;

	private record Tool(String id, Component label, Icon icon, Runnable action) {
	}

	private final Tool hudTool = new Tool("hud", Component.translatable("pretupid.menu.edit_hud"), Icon.item("glow_item_frame"), this::openHudEditor);
	private final Tool menuTool = new Tool("main_menu", Component.translatable("pretupid.menu_editor.open"), Icon.item("brush"), this::openMenuEditor);
	private final Map<Tab, MenuPage> pages = new EnumMap<>(Tab.class);
	private final ModulesPage modulesPage;
	private final SkinsPage skinsPage;
	private final FriendsPage friendsPage;
	private Tab tab;
	private int switches;

	public ClientMenuScreen(Screen parent) {
		super(Component.translatable("pretupid.menu.title"), parent);
		this.modulesPage = new ModulesPage(this);
		pages.put(Tab.MODULES, modulesPage);
		pages.put(Tab.COSMETICS, new CosmeticsPage(this));
		this.friendsPage = new FriendsPage(this);
		pages.put(Tab.FRIENDS, friendsPage);
		pages.put(Tab.NEWS, new NewsPage(this));
		this.skinsPage = new SkinsPage(PretupidClient.get().skins());
		pages.put(Tab.SKINS, skinsPage);
		pages.put(Tab.MODS, new ModsPage());
		pages.put(Tab.PROFILES, new ProfilesPage(this));
		pages.put(Tab.SETTINGS, new ClientSettingsPage(this));
		this.tab = lastTab;
		pages.get(tab).onOpen();
	}

	public static ClientMenuScreen forModule(Screen parent, Module module) {
		ClientMenuScreen screen = new ClientMenuScreen(parent);
		screen.select(Tab.MODULES);
		screen.modulesPage.openSettings(module);
		return screen;
	}

	public void select(Tab next) {
		if (next == tab) {
			return;
		}
		if (tab == Tab.FRIENDS) {
			friendsPage.onClosed();
		}
		tab = next;
		lastTab = next;
		switches++;
		pages.get(next).onOpen();
	}

	public void openHudEditor() {
		Platform.setScreen(parent instanceof HudEditorScreen editor ? editor : new HudEditorScreen(this));
	}

	public void openMenuEditor() {
		Platform.setScreen(new MenuEditorScreen(this));
	}

	public boolean inWorld() {
		return minecraft.level != null;
	}

	@Override
	protected void drawContent(UiContext ui) {
		int w = Math.min(Math.clamp(Math.round(width * 0.86f), 320, 700), width - 8);
		int h = Math.min(Math.clamp(Math.round(height * 0.86f), 200, 390), height - 8);
		int x = (width - w) / 2;
		int y = (height - h) / 2;
		int bodyY = y + TAB_HEIGHT;
		int bodyH = h - TAB_HEIGHT;
		float open = Easing.outCubic(openProgress());
		var g = ui.g();
		g.pose().pushMatrix();
		g.pose().translate(0f, (1f - open) * 8f);
		Draw.shadow(g, x, bodyY, w, bodyH, 4, 1f);
		Draw.box(g, x, bodyY, w, bodyH, Theme.window());
		int toolsX = drawTools(ui, x, x + w, y);
		drawTabs(ui, x, y, toolsX - x - 6);
		float slide = ui.animateFrom("page.slide." + switches, 1f, 0f, 16f);
		g.pose().pushMatrix();
		g.pose().translate(0f, Math.round(slide * 5f));
		pages.get(tab).draw(ui, x + PADDING, bodyY + PADDING, w - PADDING * 2, bodyH - PADDING * 2 - FOOTER + 4);
		g.pose().popMatrix();
		drawFooter(ui, x, y + h - FOOTER, w);
		g.pose().popMatrix();
	}

	private int drawTools(UiContext ui, int left, int right, int y) {
		int size = TAB_HEIGHT - 5;
		int x = right - size;
		var g = ui.g();
		boolean hover = ui.interactive(x, y, size, size, UiContext.Handler.onClick(this::onClose));
		float t = ui.animate("menu.close", hover ? 1f : 0f, 18f);
		Draw.slab(g, x, y, size, size, Colors.lerp(Theme.surface(), Theme.dangerSurface(), t), ui.pressed(x, y, size, size));
		UiIcon.CLOSE.draw(g, x + (size - UiIcon.SIZE) / 2, y + (size - UiIcon.SIZE) / 2, Colors.lerp(Theme.textMuted(), 0xFFFFFFFF, t));
		List<Tool> tools = inWorld() ? List.of(hudTool, menuTool) : List.of(menuTool);
		int room = x - left - 12;
		int spare = room - (tools.size() - 1) * (size + 5);
		int labelWidth = font.width(tools.getFirst().label()) + 28;
		int collapsedTabs = Tab.values().length * (TAB_ICON + 1) + font.width(tab.label()) + 7;
		boolean labelsNeedTheRoom = inWorld() && labelledTabsWidth() <= spare - size - 2 && labelledTabsWidth() > spare - labelWidth;
		boolean wide = !labelsNeedTheRoom && spare - collapsedTabs >= labelWidth;
		for (Tool tool : tools) {
			boolean labelled = wide && (tool == tools.getFirst() || room - labelWidth - 3 - labelledTabsWidth() >= font.width(tool.label()) + 28);
			x = drawTool(ui, tool, x, y, size, labelled);
		}
		return x;
	}

	private int drawTool(UiContext ui, Tool tool, int right, int y, int size, boolean labelled) {
		var g = ui.g();
		int w = labelled ? font.width(tool.label()) + 28 : size + 2;
		int x = right - w - 3;
		boolean hover = ui.interactive(x, y, w, size, UiContext.Handler.onClick(tool.action()));
		float t = ui.animate("nav." + tool.id(), hover ? 1f : 0f, 16f);
		Draw.slab(g, x, y, w, size, Colors.lerp(Theme.surface(), Theme.surfaceHover(), t), ui.pressed(x, y, w, size));
		tool.icon().draw(g, x + (labelled ? 4 : 2), y + 1);
		if (labelled) {
			Draw.text(g, font, tool.label(), x + 23, y + 5, Theme.text());
		} else if (hover) {
			ui.tooltip(tool.label());
		}
		return x;
	}

	private int labelledTabsWidth() {
		int width = 0;
		for (Tab entry : Tab.values()) {
			width += TAB_ICON + 1 + font.width(entry.label()) + 7;
		}
		return width;
	}

	private void drawTabs(UiContext ui, int x, int y, int available) {
		boolean allLabels = labelledTabsWidth() <= available;
		int tabX = x;
		for (Tab entry : Tab.values()) {
			boolean labelled = allLabels || entry == tab;
			int tabWidth = TAB_ICON + (labelled ? font.width(entry.label()) + 7 : 0);
			drawTab(ui, entry, tabX, y, tabWidth, labelled);
			tabX += tabWidth + 1;
		}
	}

	private void drawTab(UiContext ui, Tab entry, int x, int y, int w, boolean labelled) {
		var g = ui.g();
		boolean selected = entry == tab;
		boolean hover = ui.interactive(x, y, w, TAB_HEIGHT, UiContext.Handler.onClick(() -> select(entry)));
		float t = ui.animate("nav.hover." + entry, hover ? 1f : 0f, 16f);
		if (selected) {
			Draw.box(g, x, y, w, TAB_HEIGHT, Theme.window());
			Draw.rect(g, x, y, w, 2, Theme.accent());
		} else {
			Draw.box(g, x, y + 3, w, TAB_HEIGHT - 3, Colors.lerp(Theme.input(), Theme.surface(), t));
			Draw.rect(g, x, y + TAB_HEIGHT - 2, w, 2, Colors.withAlpha(0, 70));
		}
		int contentY = y + (selected ? 5 : 6);
		entry.icon.draw(g, x + 5, contentY);
		if (labelled) {
			Draw.text(g, font, entry.label(), x + 25, contentY + 4, selected ? Theme.text() : Colors.lerp(Theme.textMuted(), Theme.text(), t));
		} else if (hover) {
			ui.tooltip(entry.label());
		}
		int badge = badgeCount(entry);
		if (badge > 0) {
			String count = badge > 9 ? "9+" : Integer.toString(badge);
			int badgeWidth = font.width(count) + 3;
			Draw.box(g, x + 22 - badgeWidth, contentY + 7, badgeWidth, 10, Theme.accent());
			Draw.text(g, font, count, x + 24 - badgeWidth, contentY + 8, Theme.onAccent());
		}
	}

	private static int badgeCount(Tab entry) {
		PretupidClient client = PretupidClient.get();
		return switch (entry) {
			case FRIENDS -> client.social().pendingCount();
			case NEWS -> client.news().unreadCount();
			default -> 0;
		};
	}

	private void drawFooter(UiContext ui, int x, int y, int w) {
		var g = ui.g();
		Draw.box(g, x, y, w, FOOTER, Theme.panel());
		UiIcon.drawLogo(g, x + 5, y + 2, 13);
		String version = "Pretupid Client " + PretupidInfo.displayVersion();
		int textY = y + 5;
		Draw.text(g, font, version, x + 23, textY, Theme.textMuted());
		int left = x + 23 + font.width(version) + 12;
		int statusWidth = Math.min(x + w - 6 - left, font.width(StatusText.session()) + 8);
		if (statusWidth > 24) {
			StatusText.drawSession(ui, x + w - 6 - statusWidth, textY, statusWidth);
		}
	}

	@Override
	public void onFilesDrop(List<Path> paths) {
		if (pages.get(tab).onFilesDropped(paths)) {
			return;
		}
		select(Tab.SKINS);
		skinsPage.onFilesDropped(paths);
	}

	@Override
	protected boolean handleKey(KeyEvent event) {
		if (pages.get(tab).keyPressed(event)) {
			return true;
		}
		if (event.hasControlDown() && event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_TAB) {
			Tab[] tabs = Tab.values();
			select(tabs[Math.floorMod(tab.ordinal() + (event.hasShiftDown() ? -1 : 1), tabs.length)]);
			return true;
		}
		if (PretupidClient.get().keybinds().openMenu().matches(event) && ui.focusedInput() == null) {
			onClose();
			return true;
		}
		return false;
	}

	@Override
	public void removed() {
		friendsPage.onClosed();
		PretupidClient.get().modIcons().release();
		for (MenuPage page : pages.values()) {
			page.release();
		}
		super.removed();
	}
}
