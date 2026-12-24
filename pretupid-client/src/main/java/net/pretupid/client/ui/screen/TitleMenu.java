package net.pretupid.client.ui.screen;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.pretupid.client.PretupidClient;
import net.pretupid.client.menu.MenuAction;
import net.pretupid.client.menu.MenuElement;
import net.pretupid.client.menu.MenuLayout;
import net.pretupid.client.menu.MenuPainter;
import net.pretupid.client.menu.MenuPanels;
import net.pretupid.client.platform.Gfx;
import net.pretupid.client.platform.Platform;
import net.pretupid.client.platform.PlatformPress;

public final class TitleMenu {
	private static final String COPYRIGHT_KEY = "title.credits";
	private static final int MARGIN = 6;
	private static final int ROW = 24;
	private static int iconCount = 3;

	private final List<MenuButton> buttons = new ArrayList<>();
	private final List<MenuButton> hotspots = new ArrayList<>();
	private final List<MenuElement> hiddenPanels = new ArrayList<>();

	static MenuLayout layout() {
		return PretupidClient.get().menuLayout();
	}

	public static boolean replacesDecor() {
		PretupidClient client = PretupidClient.getOrNull();
		return client != null && client.menuLayout().custom();
	}

	static int iconCount() {
		return iconCount;
	}

	static void countIcons(Screen screen) {
		iconCount = Math.max(1, icons(Platform.widgets(screen)).size());
	}

	private static List<AbstractWidget> icons(List<AbstractWidget> widgets) {
		List<AbstractWidget> icons = new ArrayList<>();
		for (AbstractWidget widget : widgets) {
			if (widget.visible && widget.getWidth() == MenuPainter.ICON_SIZE && widget.getHeight() == MenuPainter.ICON_SIZE) {
				icons.add(widget);
			}
		}
		return icons;
	}

	private static String key(AbstractWidget widget) {
		return widget.getMessage().getContents() instanceof TranslatableContents contents ? contents.getKey() : "";
	}

	void init(Screen screen) {
		MenuLayout layout = layout();
		List<AbstractWidget> widgets = Platform.widgets(screen);
		List<AbstractWidget> icons = icons(widgets);
		Map<MenuAction, AbstractWidget> vanilla = new EnumMap<>(MenuAction.class);
		List<AbstractWidget> others = new ArrayList<>();
		for (AbstractWidget widget : widgets) {
			if (!widget.visible || icons.contains(widget)) {
				continue;
			}
			MenuAction action = match(key(widget));
			if (action != null && (action != MenuAction.MODS || layout.hasAction(MenuAction.MODS))) {
				vanilla.putIfAbsent(action, widget);
				PlatformPress.hide(widget);
			} else if (!key(widget).equals(COPYRIGHT_KEY)) {
				others.add(widget);
			}
		}
		buttons.clear();
		hotspots.clear();
		hiddenPanels.clear();
		Font font = Minecraft.getInstance().font;
		iconCount = Math.max(1, icons.size());
		for (MenuElement element : layout.elements()) {
			if (element.clickable()) {
				AbstractWidget original = vanilla.get(element.action.get());
				if (original == null && element.action.get() == MenuAction.REALMS) {
					continue;
				}
				MenuPainter.Bounds bounds = MenuPainter.bounds(element, font, screen.width, screen.height, iconCount);
				MenuButton button = new MenuButton(element, original, bounds, pressed -> MenuActions.run(screen, element, original));
				(element.type() == MenuElement.Type.BUTTON ? buttons : hotspots).add(button);
			}
		}
		if (buttons.isEmpty() && hotspots.isEmpty() && !layout.has(MenuElement.Type.ICONS)) {
			buttons.add(editButton(screen, layout.createEditButton()));
		}
		widgets.addAll(buttons);
		placeIcons(screen, font, icons);
		addPanelButtons(screen, font, widgets);
		widgets.addAll(hotspots.reversed());
		int y = screen.height - 34 - ROW;
		for (AbstractWidget other : others) {
			other.setPosition(MARGIN, y);
			y -= ROW;
		}
	}

	static void addEditButtons(Screen screen) {
		List<AbstractWidget> widgets = Platform.widgets(screen);
		for (MenuElement element : layout().editButtons()) {
			MenuButton button = editButton(screen, element);
			List<MenuPainter.Bounds> taken = widgets.stream().filter(widget -> widget.visible)
				.map(widget -> new MenuPainter.Bounds(widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight())).toList();
			if (taken.stream().anyMatch(area -> FreeCorner.clashes(area, button.getX(), button.getY(), button.getWidth(), button.getHeight()))) {
				int[] spot = FreeCorner.find(button.getWidth(), button.getHeight(), screen.width, screen.height, taken);
				button.setPosition(spot[0], spot[1]);
			}
			widgets.add(button);
		}
	}

	private static MenuButton editButton(Screen screen, MenuElement element) {
		MenuPainter.Bounds bounds = MenuPainter.bounds(element, Minecraft.getInstance().font, screen.width, screen.height, iconCount);
		return new MenuButton(element, null, bounds, pressed -> MenuActions.run(screen, element, null));
	}

	private static MenuAction match(String key) {
		for (MenuAction action : MenuAction.values()) {
			if (key.equals(action.vanillaKey())) {
				return action;
			}
		}
		return null;
	}

	private void placeIcons(Screen screen, Font font, List<AbstractWidget> icons) {
		MenuElement element = layout().find(MenuElement.Type.ICONS).orElse(null);
		if (element == null) {
			icons.forEach(PlatformPress::hide);
			return;
		}
		MenuPainter.Bounds bounds = MenuPainter.bounds(element, font, screen.width, screen.height, icons.size());
		for (int i = 0; i < icons.size(); i++) {
			int offset = i * (MenuPainter.ICON_SIZE + MenuPainter.ICON_GAP);
			boolean vertical = element.vertical.enabled();
			icons.get(i).setPosition(bounds.x() + (vertical ? 0 : offset), bounds.y() + (vertical ? offset : 0));
		}
	}

	private void addPanelButtons(Screen screen, Font font, List<AbstractWidget> widgets) {
		for (MenuElement element : layout().elements()) {
			if (element.type() != MenuElement.Type.ACCOUNT && element.type() != MenuElement.Type.NEWS) {
				continue;
			}
			MenuPainter.Bounds bounds = MenuPainter.bounds(element, font, screen.width, screen.height, iconCount);
			if (buttons.stream().anyMatch(button -> overlaps(bounds, button))) {
				hiddenPanels.add(element);
			} else if (element.type() == MenuElement.Type.NEWS) {
				widgets.add(TitleScreenPanels.newsButton(bounds.x(), bounds.y(), bounds.width()));
			} else if (MenuPanels.canRejoin()) {
				widgets.add(TitleScreenPanels.rejoinButton(screen, bounds.x(), bounds.y(), bounds.width()));
			}
		}
	}

	private static boolean overlaps(MenuPainter.Bounds bounds, AbstractWidget widget) {
		return widget.getX() < bounds.right() && widget.getX() + widget.getWidth() > bounds.x()
			&& widget.getY() < bounds.bottom() && widget.getY() + widget.getHeight() > bounds.y();
	}

	void refresh() {
		buttons.forEach(MenuButton::refresh);
		hotspots.forEach(MenuButton::refresh);
	}

	void draw(Gfx graphics, Screen screen, float fade, boolean animated) {
		long now = System.currentTimeMillis();
		Font font = Minecraft.getInstance().font;
		Minecraft minecraft = Minecraft.getInstance();
		double mouseX = minecraft.mouseHandler.xpos() * screen.width / Math.max(1, minecraft.getWindow().getScreenWidth());
		double mouseY = minecraft.mouseHandler.ypos() * screen.height / Math.max(1, minecraft.getWindow().getScreenHeight());
		boolean covered = Platform.widgets(screen).stream()
			.anyMatch(widget -> widget.visible && !(widget instanceof MenuButton button && hotspots.contains(button)) && widget.isMouseOver(mouseX, mouseY));
		MenuPainter.background(graphics, layout().background(), screen.width, screen.height, now, fade, animated);
		for (MenuElement element : layout().elements()) {
			if (element.type() != MenuElement.Type.BUTTON && element.type() != MenuElement.Type.ICONS && !hiddenPanels.contains(element)) {
				MenuPainter.Bounds bounds = MenuPainter.bounds(element, font, screen.width, screen.height, iconCount);
				element.updateHover(!covered && bounds.contains(mouseX, mouseY, element.turn()), animated);
				MenuPainter.element(graphics, font, element, bounds, now, fade, animated);
			}
		}
	}
}
