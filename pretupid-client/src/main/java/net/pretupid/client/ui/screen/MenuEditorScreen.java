package net.pretupid.client.ui.screen;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.pretupid.client.PretupidClient;
import net.pretupid.client.menu.MenuAction;
import net.pretupid.client.menu.MenuBackground;
import net.pretupid.client.menu.MenuElement;
import net.pretupid.client.menu.MenuImages;
import net.pretupid.client.menu.MenuLayout;
import net.pretupid.client.menu.MenuPainter;
import net.pretupid.client.menu.MenuPanels;
import net.pretupid.client.platform.Gfx;
import net.pretupid.client.platform.Platform;
import net.pretupid.client.setting.Setting;
import net.pretupid.client.setting.TextSetting;
import net.pretupid.client.ui.Draw;
import net.pretupid.client.ui.PretupidScreen;
import net.pretupid.client.ui.ScrollState;
import net.pretupid.client.ui.Theme;
import net.pretupid.client.ui.UiContext;
import net.pretupid.client.ui.UiIcon;
import net.pretupid.client.ui.Widgets;

public final class MenuEditorScreen extends PretupidScreen {
	private static final int SNAP_DISTANCE = 4;
	private static final int EDGE_MARGIN = 6;
	private static final int HANDLE = 4;
	private static final int TOOLBAR_HEIGHT = 26;
	private static final int DOCK_WIDTH = 16;
	private static final int PANEL_WIDTH = 212;
	private static final int HEADER_HEIGHT = 22;
	private static final int FOOTER_HEIGHT = 24;
	private static final int MAX_HISTORY = 100;
	private static final long TYPING_GROUP_MS = 700L;
	private static final long STATUS_MS = 3500L;
	private static final Identifier FRIENDS_ICON = Identifier.withDefaultNamespace("friends/friends");
	private static final Identifier LANGUAGE_ICON = Identifier.withDefaultNamespace("icon/language");
	private static final Identifier ACCESSIBILITY_ICON = Identifier.withDefaultNamespace("icon/accessibility");

	private final MenuLayout layout = PretupidClient.get().menuLayout();
	private final Deque<String> undo = new ArrayDeque<>();
	private final Deque<String> redo = new ArrayDeque<>();
	private final List<int[]> guides = new ArrayList<>();
	private final ScrollState scroll = new ScrollState();
	private String recorded = layout.toJson().toString();
	private long lastTyped;
	private MenuElement selected;
	private MenuElement dragging;
	private MenuElement resizing;
	private boolean editingBackground;
	private boolean toolbarAtTop;
	private double grabX;
	private double grabY;
	private Component status;
	private boolean statusFailed;
	private long statusAt;

	public MenuEditorScreen(Screen parent) {
		super(Component.translatable("pretupid.menu_editor.title"), parent);
	}

	MenuLayout layout() {
		return layout;
	}

	void show(Component message, boolean failed) {
		status = message;
		statusFailed = failed;
		statusAt = System.currentTimeMillis();
	}

	@Override
	protected void renderScreenBackground(Gfx graphics, int mouseX, int mouseY, float partialTick) {
		drawPanorama(graphics, partialTick);
		MenuPainter.background(graphics, layout.background(), width, height, System.currentTimeMillis(), 1f, animated());
	}

	private boolean animated() {
		return PretupidClient.get().settings().animations.enabled();
	}

	private MenuPainter.Bounds bounds(MenuElement element) {
		return MenuPainter.bounds(element, font, width, height, TitleMenu.iconCount());
	}

	@Override
	protected void drawContent(UiContext ui) {
		var g = ui.g();
		for (MenuElement element : List.copyOf(layout.elements())) {
			if (element.type() != MenuElement.Type.BUTTON) {
				drawElement(ui, element);
			}
		}
		for (MenuElement element : List.copyOf(layout.elements())) {
			if (element.type() == MenuElement.Type.BUTTON) {
				drawElement(ui, element);
			}
		}
		if (selected != null) {
			drawSelection(ui, selected);
		}
		for (int[] guide : guides) {
			if (guide[0] == 0) {
				Draw.rect(g, guide[1], 0, 1, height, Theme.accent(170));
			} else {
				Draw.rect(g, 0, guide[1], width, 1, Theme.accent(170));
			}
		}
		if (dragging != null || resizing != null) {
			return;
		}
		g.nextStratum();
		if (selected != null || editingBackground) {
			drawInspector(ui);
		}
		drawToolbar(ui);
		drawStatus(ui);
	}

	private void drawElement(UiContext ui, MenuElement element) {
		var g = ui.g();
		MenuPainter.Bounds bounds = bounds(element);
		if (element.type() == MenuElement.Type.BUTTON) {
			MenuPainter.button(g, font, element, bounds.x(), bounds.y(), bounds.width(), bounds.height(), false, true, 1f);
		} else if (element.type() == MenuElement.Type.ICONS) {
			drawIcons(g, element, bounds);
		} else {
			MenuPainter.element(g, font, element, bounds, System.currentTimeMillis(), 1f, animated() && element != dragging && element != resizing);
		}
		if (element.type() == MenuElement.Type.NEWS) {
			MenuPainter.fakeButton(g, font, Component.translatable("pretupid.title.read_news"), bounds.x() + MenuPanels.PADDING, bounds.y() + MenuPanels.NEWS_BODY,
				bounds.width() - 2 * MenuPanels.PADDING, MenuPanels.BUTTON_HEIGHT);
		} else if (element.type() == MenuElement.Type.ACCOUNT && MenuPanels.canRejoin()) {
			MenuPainter.fakeButton(g, font, MenuPanels.rejoinLabel(font, bounds.width()), bounds.x() + MenuPanels.PADDING, bounds.y() + MenuPanels.ACCOUNT_BODY,
				bounds.width() - 2 * MenuPanels.PADDING, MenuPanels.BUTTON_HEIGHT);
		}
		boolean hover = ui.interactive(bounds.x(), bounds.y(), bounds.width(), bounds.height(), new UiContext.Handler() {
			@Override
			public boolean click(double mouseX, double mouseY, int button) {
				if (button == 2) {
					return false;
				}
				select(element);
				if (button == 0) {
					dragging = element;
					grabX = mouseX - bounds.x();
					grabY = mouseY - bounds.y();
				}
				return true;
			}

			@Override
			public void drag(double mouseX, double mouseY) {
				if (dragging == element) {
					move(element, mouseX - grabX, mouseY - grabY);
				}
			}

			@Override
			public void release(double mouseX, double mouseY) {
				dragging = null;
				guides.clear();
			}

			@Override
			public boolean clickSound() {
				return false;
			}
		});
		if (hover) {
			ui.setCursor(Gfx.Cursor.RESIZE_ALL);
		}
		if (element.type() == MenuElement.Type.IMAGE) {
			drawMissingImage(g, element, bounds);
		}
		if (hover && element != selected) {
			Draw.border(g, bounds.x() - 1, bounds.y() - 1, bounds.width() + 2, bounds.height() + 2, Theme.accent(150));
		}
	}

	private void drawMissingImage(Gfx g, MenuElement element, MenuPainter.Bounds bounds) {
		String name = element.image.get();
		if (!name.isEmpty() && PretupidClient.get().menuImages().get(name, bounds.width(), bounds.height()) != null) {
			return;
		}
		Draw.rect(g, bounds.x(), bounds.y(), bounds.width(), bounds.height(), 0x60000000);
		Draw.border(g, bounds.x(), bounds.y(), bounds.width(), bounds.height(), 0x80FFFFFF);
		Component label = Draw.ellipsize(font, Component.translatable("pretupid.menu_editor.no_image"), bounds.width() - 6);
		Draw.centered(g, font, label, bounds.x() + bounds.width() / 2, bounds.y() + (bounds.height() - 8) / 2, 0xFFFFFFFF);
	}

	private void drawIcons(Gfx g, MenuElement element, MenuPainter.Bounds bounds) {
		boolean logoButton = PretupidClient.get().settings().titleScreenButton.enabled();
		int count = TitleMenu.iconCount();
		List<Identifier> sprites = count - (logoButton ? 1 : 0) > 2 ? List.of(FRIENDS_ICON, LANGUAGE_ICON, ACCESSIBILITY_ICON) : List.of(LANGUAGE_ICON, ACCESSIBILITY_ICON);
		for (int i = 0; i < count; i++) {
			int offset = i * (MenuPainter.ICON_SIZE + MenuPainter.ICON_GAP);
			int x = bounds.x() + (element.vertical.enabled() ? 0 : offset);
			int y = bounds.y() + (element.vertical.enabled() ? offset : 0);
			MenuPainter.fakeButton(g, font, null, x, y, MenuPainter.ICON_SIZE, MenuPainter.ICON_SIZE);
			if (logoButton && i == count - 1) {
				UiIcon.drawLogo(g, x + 2, y + 2, 16);
			} else if (i < sprites.size()) {
				g.blitSprite(sprites.get(i), x + 2, y + 2, 16, 16, 0xFFFFFFFF);
			}
		}
	}

	private void drawSelection(UiContext ui, MenuElement element) {
		var g = ui.g();
		MenuPainter.Bounds bounds = bounds(element);
		Draw.border(g, bounds.x() - 1, bounds.y() - 1, bounds.width() + 2, bounds.height() + 2, Theme.accent());
		if (element.type().sizing() == MenuElement.Sizing.FIXED) {
			return;
		}
		for (int i = 0; i < 4; i++) {
			boolean leftEdge = i % 2 == 0;
			boolean topEdge = i < 2;
			int cornerX = leftEdge ? bounds.x() : bounds.right();
			int cornerY = topEdge ? bounds.y() : bounds.bottom();
			int anchorX = leftEdge ? bounds.right() : bounds.x();
			int anchorY = topEdge ? bounds.bottom() : bounds.y();
			boolean hover = ui.interactive(cornerX - HANDLE, cornerY - HANDLE, HANDLE * 2, HANDLE * 2, new UiContext.Handler() {
				@Override
				public boolean click(double mouseX, double mouseY, int button) {
					if (button != 0) {
						return false;
					}
					resizing = element;
					return true;
				}

				@Override
				public void drag(double mouseX, double mouseY) {
					resize(element, anchorX, anchorY, leftEdge, topEdge, mouseX, mouseY);
				}

				@Override
				public void release(double mouseX, double mouseY) {
					resizing = null;
				}

				@Override
				public boolean clickSound() {
					return false;
				}
			});
			if (hover) {
				ui.setCursor(Gfx.Cursor.RESIZE_ALL);
			}
			Draw.rect(g, cornerX - 3, cornerY - 3, 6, 6, 0xFF000000);
			Draw.rect(g, cornerX - 2, cornerY - 2, 4, 4, hover || resizing == element ? 0xFFFFFFFF : Theme.accent());
		}
	}

	private void select(MenuElement element) {
		if (selected != element || editingBackground) {
			scroll.reset();
		}
		selected = element;
		editingBackground = false;
	}

	private void resize(MenuElement element, int anchorX, int anchorY, boolean leftEdge, boolean topEdge, double mouseX, double mouseY) {
		double wantedWidth = Math.max(1.0, leftEdge ? anchorX - mouseX : mouseX - anchorX);
		double wantedHeight = Math.max(1.0, topEdge ? anchorY - mouseY : mouseY - anchorY);
		switch (element.type().sizing()) {
			case SCALE -> {
				MenuPainter.Bounds current = bounds(element);
				double scale = element.scale.get();
				element.scale.set(Math.max(wantedWidth / (current.width() / scale), wantedHeight / (current.height() / scale)));
			}
			case WIDTH -> element.width.set(wantedWidth);
			case FREE -> {
				MenuImages.Texture texture = element.type() == MenuElement.Type.IMAGE
					? PretupidClient.get().menuImages().get(element.image.get(), element.width.intValue(), element.height.intValue()) : null;
				if (texture != null) {
					double ratio = texture.height() / (double) texture.width();
					double next = Math.max(wantedWidth, wantedHeight / ratio);
					element.width.set(next);
					element.height.set(next * ratio);
				} else {
					element.width.set(wantedWidth);
					element.height.set(wantedHeight);
				}
			}
			case FIXED -> {
				return;
			}
		}
		MenuPainter.Bounds resized = bounds(element);
		int x = leftEdge ? anchorX - resized.width() : anchorX;
		int y = topEdge ? anchorY - resized.height() : anchorY;
		element.position().place(x, y, resized.width(), resized.height(), width, height);
	}

	private void move(MenuElement element, double rawX, double rawY) {
		MenuPainter.Bounds current = bounds(element);
		int[] snapX = snap((int) Math.round(rawX), current.width(), width, true, element);
		int[] snapY = snap((int) Math.round(rawY), current.height(), height, false, element);
		guides.clear();
		if (snapX[1] >= 0) {
			guides.add(new int[] {0, snapX[1]});
		}
		if (snapY[1] >= 0) {
			guides.add(new int[] {1, snapY[1]});
		}
		element.position().place(snapX[0], snapY[0], current.width(), current.height(), width, height);
	}

	private int[] snap(int position, int size, int screenSize, boolean horizontal, MenuElement self) {
		int best = position;
		int guide = -1;
		int bestDistance = SNAP_DISTANCE;
		List<int[]> targets = new ArrayList<>();
		targets.add(new int[] {EDGE_MARGIN, EDGE_MARGIN});
		targets.add(new int[] {screenSize - size - EDGE_MARGIN, screenSize - EDGE_MARGIN});
		targets.add(new int[] {(screenSize - size) / 2, screenSize / 2});
		for (MenuElement other : layout.elements()) {
			if (other == self) {
				continue;
			}
			MenuPainter.Bounds bounds = bounds(other);
			int start = horizontal ? bounds.x() : bounds.y();
			int end = horizontal ? bounds.right() : bounds.bottom();
			targets.add(new int[] {start, start});
			targets.add(new int[] {end - size, end});
			targets.add(new int[] {(start + end - size) / 2, (start + end) / 2});
			targets.add(new int[] {end + 4, end + 2});
			targets.add(new int[] {start - size - 4, start - 2});
		}
		for (int[] target : targets) {
			int distance = Math.abs(position - target[0]);
			if (distance < bestDistance) {
				bestDistance = distance;
				best = target[0];
				guide = target[1];
			}
		}
		return new int[] {best, guide};
	}

	private void drawInspector(UiContext ui) {
		var g = ui.g();
		List<Setting<?>> rows = (editingBackground ? layout.background().settings() : selected.settings()).stream().filter(Setting::isVisible).toList();
		int room = height - TOOLBAR_HEIGHT - 20;
		int footer = editingBackground ? 0 : FOOTER_HEIGHT;
		int listHeight = Math.min(rows.size() * Widgets.ROW_HEIGHT, room - HEADER_HEIGHT - footer - 6);
		int h = HEADER_HEIGHT + listHeight + footer + 6;
		int w = Math.min(PANEL_WIDTH, width / 2);
		boolean left = !editingBackground && centerX(selected) > width / 2;
		int x = left ? 6 : width - w - 6;
		int y = Math.max(6, (room - h) / 2 + 6) + (toolbarAtTop ? TOOLBAR_HEIGHT + 6 : 0);
		Draw.shadow(g, x, y, w, h, 3, 0.8f);
		Draw.window(g, x, y, w, h, Theme.window(), Theme.windowBorder());
		blockClicks(ui, x, y, w, h);
		Component title = editingBackground ? Component.translatable("pretupid.menu_editor.background") : selected.type().label();
		Draw.text(g, font, Draw.ellipsize(font, title, w - 40), x + 8, y + 8, Theme.text());
		Widgets.iconButton(ui, "menu_editor.close", x + w - 20, y + 4, 15, 15, UiIcon.CLOSE, this::closeInspector);
		int listY = y + HEADER_HEIGHT;
		scroll.begin(ui, "menu_editor.inspector", x + 1, listY, w - 2, listHeight, rows.size() * Widgets.ROW_HEIGHT);
		int rowY = listY - scroll.offset();
		for (Setting<?> setting : rows) {
			if (rowY + Widgets.ROW_HEIGHT > listY && rowY < listY + listHeight) {
				drawRow(ui, setting, x + 3, rowY, w - 8);
			}
			rowY += Widgets.ROW_HEIGHT;
		}
		scroll.end(ui, x + 1, listY, w - 2, listHeight);
		if (!editingBackground) {
			drawElementTools(ui, x + 6, y + h - FOOTER_HEIGHT + 1, w - 12);
		}
	}

	private int centerX(MenuElement element) {
		MenuPainter.Bounds bounds = bounds(element);
		return bounds.x() + bounds.width() / 2;
	}

	static void blockClicks(UiContext ui, int x, int y, int w, int h) {
		ui.hit(x, y, w, h, new UiContext.Handler() {
			@Override
			public boolean click(double mouseX, double mouseY, int button) {
				return true;
			}

			@Override
			public boolean pointer() {
				return false;
			}

			@Override
			public boolean clickSound() {
				return false;
			}
		});
	}

	private void closeInspector() {
		selected = null;
		editingBackground = false;
	}

	private void drawRow(UiContext ui, Setting<?> setting, int x, int y, int w) {
		Runnable picker = setting instanceof TextSetting text ? picker(text) : null;
		if (picker == null) {
			Widgets.settingRow(ui, this, setting, x, y, w);
			return;
		}
		String value = ((TextSetting) setting).get();
		int controlWidth = Math.min(Widgets.CONTROL_WIDTH, Math.max(60, w / 2 - 6));
		int controlX = x + w - controlWidth - 6;
		Draw.text(ui.g(), font, Draw.ellipsize(font, setting.label(), controlX - x - 14), x + 6, y + 7, Theme.text());
		boolean sprite = value.startsWith("item/") || value.startsWith("block/");
		Component label = value.isEmpty() ? Component.translatable("pretupid.menu_editor.choose")
			: Component.literal(sprite ? value.substring(value.indexOf('/') + 1).replace('_', ' ') : value);
		Widgets.button(ui, "menu_editor.pick." + setting.id(), controlX, y + 4, controlWidth, 14, Draw.ellipsize(font, label, controlWidth - 8), Widgets.ButtonStyle.SECONDARY, picker);
	}

	private Runnable picker(TextSetting setting) {
		return switch (setting.id()) {
			case "sprite" -> () -> openPopup(new MenuPickers.Sprites(this, setting, selected != null && selected.type() == MenuElement.Type.BUTTON, false));
			case "block" -> () -> openPopup(new MenuPickers.Sprites(this, setting, false, true));
			case "image", "background_image" -> () -> openPopup(new MenuPickers.Images(this, setting));
			case "target" -> selected != null && selected.action != null && selected.action.get() == MenuAction.WORLD
				? () -> openPopup(new MenuPickers.Worlds(this, setting)) : null;
			default -> null;
		};
	}

	private void drawElementTools(UiContext ui, int x, int y, int w) {
		MenuElement element = selected;
		int gap = 3;
		int buttonWidth = (w - gap * 3) / 4;
		Widgets.button(ui, "menu_editor.back", x, y, buttonWidth, 16, Component.translatable("pretupid.menu_editor.backward"), Widgets.ButtonStyle.SECONDARY, () -> reorder(element, -1));
		Widgets.button(ui, "menu_editor.front", x + buttonWidth + gap, y, buttonWidth, 16, Component.translatable("pretupid.menu_editor.forward"), Widgets.ButtonStyle.SECONDARY,
			() -> reorder(element, 1));
		if (!element.type().unique()) {
			Widgets.button(ui, "menu_editor.copy", x + (buttonWidth + gap) * 2, y, buttonWidth, 16, Component.translatable("pretupid.menu_editor.duplicate"), Widgets.ButtonStyle.SECONDARY,
				() -> duplicate(element));
		}
		Widgets.button(ui, "menu_editor.delete", x + (buttonWidth + gap) * 3, y, buttonWidth, 16, Component.translatable("pretupid.menu_editor.delete"), Widgets.ButtonStyle.DANGER,
			() -> remove(element));
	}

	private void reorder(MenuElement element, int direction) {
		List<MenuElement> elements = layout.elements();
		boolean button = element.type() == MenuElement.Type.BUTTON;
		int from = elements.indexOf(element);
		int to = from + direction;
		while (to >= 0 && to < elements.size() && (elements.get(to).type() == MenuElement.Type.BUTTON) != button) {
			to += direction;
		}
		if (from >= 0 && to >= 0 && to < elements.size()) {
			elements.remove(from);
			elements.add(to, element);
		}
	}

	private void duplicate(MenuElement element) {
		if (element.type().unique() || layout.elements().size() >= MenuLayout.MAX_ELEMENTS) {
			return;
		}
		MenuElement copy = element.copy();
		MenuPainter.Bounds bounds = bounds(copy);
		copy.position().place(bounds.x() + 8, bounds.y() + 8, bounds.width(), bounds.height(), width, height);
		layout.elements().add(copy);
		select(copy);
	}

	private void remove(MenuElement element) {
		layout.elements().remove(element);
		closeInspector();
	}

	void add(MenuElement.Type type) {
		closePopup();
		if (layout.elements().size() >= MenuLayout.MAX_ELEMENTS) {
			show(Component.translatable("pretupid.menu_editor.full"), true);
			return;
		}
		MenuElement element = new MenuElement(type);
		layout.elements().add(element);
		select(element);
		track();
		if (type == MenuElement.Type.IMAGE) {
			openPopup(new MenuPickers.Images(this, element.image));
		}
	}

	private void drawToolbar(UiContext ui) {
		var g = ui.g();
		int gap = 4;
		int buttonWidth = Math.min(66, (width - 44 - 5 * gap) / 6);
		int toolbarWidth = buttonWidth * 6 + gap * 6 + DOCK_WIDTH + 8;
		int x = (width - toolbarWidth) / 2;
		int y = toolbarAtTop ? 6 : height - TOOLBAR_HEIGHT - 6;
		Draw.shadow(g, x, y, toolbarWidth, TOOLBAR_HEIGHT, 3, 0.8f);
		Draw.window(g, x, y, toolbarWidth, TOOLBAR_HEIGHT, Theme.window(), Theme.windowBorder());
		blockClicks(ui, x, y, toolbarWidth, TOOLBAR_HEIGHT);
		int bx = x + 4;
		Widgets.button(ui, "menu_editor.dock", bx, y + 4, DOCK_WIDTH, 18, Component.literal(toolbarAtTop ? "\u25bc" : "\u25b2"), Widgets.ButtonStyle.GHOST, () -> toolbarAtTop = !toolbarAtTop);
		bx += DOCK_WIDTH + gap;
		Widgets.button(ui, "menu_editor.presets", bx, y + 4, buttonWidth, 18, Component.translatable("pretupid.menu_editor.presets"), Widgets.ButtonStyle.SECONDARY,
			() -> openPopup(new MenuPickers.Presets(this)));
		bx += buttonWidth + gap;
		int addX = bx;
		Widgets.button(ui, "menu_editor.add", bx, y + 4, buttonWidth, 18, Component.translatable("pretupid.menu_editor.add"), Widgets.ButtonStyle.SECONDARY,
			() -> openPopup(new MenuPickers.Elements(this, addX, toolbarAtTop ? y + TOOLBAR_HEIGHT + 4 : y - 4, toolbarAtTop)));
		bx += buttonWidth + gap;
		Widgets.button(ui, "menu_editor.background", bx, y + 4, buttonWidth, 18, Component.translatable("pretupid.menu_editor.background"), Widgets.ButtonStyle.SECONDARY, () -> {
			boolean open = !editingBackground;
			closeInspector();
			scroll.reset();
			editingBackground = open;
		});
		bx += buttonWidth + gap;
		Widgets.button(ui, "menu_editor.undo", bx, y + 4, buttonWidth, 18, dimmed("pretupid.menu_editor.undo", undo.isEmpty()), Widgets.ButtonStyle.SECONDARY, () -> restore(undo, redo));
		bx += buttonWidth + gap;
		Widgets.button(ui, "menu_editor.redo", bx, y + 4, buttonWidth, 18, dimmed("pretupid.menu_editor.redo", redo.isEmpty()), Widgets.ButtonStyle.SECONDARY, () -> restore(redo, undo));
		bx += buttonWidth + gap;
		Widgets.button(ui, "menu_editor.done", bx, y + 4, buttonWidth, 18, Component.translatable("pretupid.ui.done"), Widgets.ButtonStyle.PRIMARY, this::onClose);
	}

	private static Component dimmed(String key, boolean dim) {
		return dim ? Component.translatable(key).withStyle(style -> style.withColor(Theme.textDim() & 0xFFFFFF)) : Component.translatable(key);
	}

	private void drawStatus(UiContext ui) {
		if (status == null || System.currentTimeMillis() - statusAt > STATUS_MS) {
			return;
		}
		int w = Math.min(width - 12, font.width(status) + 16);
		int x = (width - w) / 2;
		int y = toolbarAtTop ? TOOLBAR_HEIGHT + 12 : height - TOOLBAR_HEIGHT - 28;
		Draw.window(ui.g(), x, y, w, 16, Theme.popup(), statusFailed ? Theme.danger() : Theme.windowBorder());
		Draw.centered(ui.g(), font, Draw.ellipsize(font, status, w - 10), width / 2, y + 4, statusFailed ? Theme.danger() : Theme.text());
	}

	private void restore(Deque<String> from, Deque<String> to) {
		if (from.isEmpty()) {
			return;
		}
		int index = layout.elements().indexOf(selected);
		to.push(recorded);
		recorded = from.pop();
		layout.apply(JsonParser.parseString(recorded).getAsJsonObject());
		selected = index >= 0 && index < layout.elements().size() ? layout.elements().get(index) : null;
		changed();
	}

	void track() {
		String current = layout.toJson().toString();
		if (current.equals(recorded)) {
			return;
		}
		undo.push(recorded);
		if (undo.size() > MAX_HISTORY) {
			undo.removeLast();
		}
		recorded = current;
		redo.clear();
		changed();
	}

	private void changed() {
		layout.refreshCustom();
		PretupidClient.get().config().markDirty();
	}

	void applyLayout(com.google.gson.JsonObject json) {
		closeInspector();
		layout.apply(json);
		track();
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		boolean handled = super.mouseReleased(event);
		track();
		return handled;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		boolean handled = super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
		trackGrouped();
		return handled;
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		boolean handled = super.charTyped(event);
		trackGrouped();
		return handled;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		boolean handled = super.keyPressed(event);
		trackGrouped();
		return handled;
	}

	private void trackGrouped() {
		String current = layout.toJson().toString();
		if (current.equals(recorded)) {
			return;
		}
		long now = System.currentTimeMillis();
		if (now - lastTyped < TYPING_GROUP_MS && !undo.isEmpty()) {
			recorded = current;
			redo.clear();
			changed();
		} else {
			track();
		}
		lastTyped = now;
	}

	@Override
	protected boolean handleKey(KeyEvent event) {
		if (hasPopup() || ui.focusedInput() != null) {
			return false;
		}
		if (event.hasControlDown()) {
			if (event.key() == InputConstants.KEY_Z) {
				if (event.hasShiftDown()) {
					restore(redo, undo);
				} else {
					restore(undo, redo);
				}
				return true;
			}
			if (event.key() == InputConstants.KEY_Y) {
				restore(redo, undo);
				return true;
			}
			if (event.key() == InputConstants.KEY_D && selected != null) {
				duplicate(selected);
				return true;
			}
		}
		if (selected == null) {
			return false;
		}
		if (event.isEscape()) {
			closeInspector();
			return true;
		}
		if (event.key() == InputConstants.KEY_DELETE || event.key() == InputConstants.KEY_BACKSPACE) {
			remove(selected);
			return true;
		}
		int step = event.hasShiftDown() ? 5 : 1;
		int dx = event.isLeft() ? -step : event.isRight() ? step : 0;
		int dy = event.isUp() ? -step : event.isDown() ? step : 0;
		if (dx == 0 && dy == 0) {
			return false;
		}
		MenuPainter.Bounds bounds = bounds(selected);
		selected.position().place(bounds.x() + dx, bounds.y() + dy, bounds.width(), bounds.height(), width, height);
		return true;
	}

	@Override
	protected boolean onBackgroundClick(double mouseX, double mouseY, int button) {
		closeInspector();
		return false;
	}

	@Override
	public void onFilesDrop(List<Path> paths) {
		boolean forBackground = editingBackground;
		MenuElement target = selected != null && selected.image != null ? selected : null;
		closePopup();
		for (Path path : paths) {
			PretupidClient.get().menuImages().importFile(path, name -> onImported(name, path, forBackground, target));
		}
	}

	private void onImported(String name, Path source, boolean forBackground, MenuElement target) {
		if (name == null) {
			show(Component.translatable("pretupid.menu_editor.import_failed", source.getFileName().toString()), true);
			return;
		}
		if (forBackground) {
			layout.background().backdrop.set(MenuBackground.MenuBackdrop.IMAGE);
			layout.background().image.set(name);
		} else if (target != null && layout.elements().contains(target)) {
			if (target.type() == MenuElement.Type.LOGO) {
				target.logoStyle.set(MenuElement.MenuLogoStyle.IMAGE);
			}
			target.image.set(name);
		} else if (layout.elements().size() < MenuLayout.MAX_ELEMENTS) {
			MenuElement element = new MenuElement(MenuElement.Type.IMAGE);
			element.image.set(name);
			layout.elements().add(element);
			select(element);
		}
		track();
	}

	@Override
	public void onClose() {
		track();
		PretupidClient.get().config().saveAsync();
		Platform.setScreen(parent instanceof TitleScreen ? new TitleScreen() : parent);
	}
}
