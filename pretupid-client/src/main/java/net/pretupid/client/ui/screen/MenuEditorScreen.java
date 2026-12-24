package net.pretupid.client.ui.screen;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Deque;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.ToIntFunction;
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
import net.pretupid.client.menu.MenuPresets;
import net.pretupid.client.menu.MenuSprites;
import net.pretupid.client.platform.Gfx;
import net.pretupid.client.platform.Platform;
import net.pretupid.client.setting.Setting;
import net.pretupid.client.setting.TextSetting;
import net.pretupid.client.ui.Draw;
import net.pretupid.client.ui.NumberField;
import net.pretupid.client.ui.PretupidScreen;
import net.pretupid.client.ui.ScrollState;
import net.pretupid.client.ui.Theme;
import net.pretupid.client.ui.UiContext;
import net.pretupid.client.ui.UiIcon;
import net.pretupid.client.ui.Widgets;

public final class MenuEditorScreen extends PretupidScreen {
	private static final int SNAP_DISTANCE = 4;
	private static final int EDGE_MARGIN = 6;
	private static final int GRIP_HIT = 5;
	private static final int GRIP_FRAME = 24;
	private static final int TURN_DISTANCE = 14;
	private static final int TURN_STEP = 15;
	private static final int TURN_SNAP = 3;
	private static final int PASTE_OFFSET = 8;
	private static final int TOOLBAR_HEIGHT = 26;
	private static final int DOCK_WIDTH = 16;
	private static final int PANEL_WIDTH = 212;
	private static final int PANEL_MIN_WIDTH = 146;
	private static final int PANEL_CLEARANCE = 15;
	private static final int HEADER_HEIGHT = 22;
	private static final int FOOTER_HEIGHT = 43;
	private static final int TOOL_ROW = 20;
	private static final int MARQUEE_START = 3;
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
	private final NumberField fieldX = new NumberField();
	private final NumberField fieldY = new NumberField();
	private String recorded = layout.toJson().toString();
	private long lastTyped;
	private final List<MenuElement> selection = new ArrayList<>();
	private final Map<MenuElement, MenuPainter.Bounds> grabbed = new LinkedHashMap<>();
	private List<MenuElement> marqueeBase = List.of();
	private double[] marqueeFrom;
	private double[] marqueeTo;
	private MenuElement selected;
	private MenuElement dragging;
	private MenuElement pointed;
	private MenuElement pointing;
	private MenuElement shaping;
	private MenuElement fitting;
	private Component measure;
	private boolean editingBackground;
	private boolean toolbarAtTop;
	private int[] panelAt;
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

	private void settle() {
		FreeCorner.settle(layout, font, width, height);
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
		settle();
		pointed = pointing;
		pointing = null;
		fitImage();
		ui.hit(0, 0, width, height, new Backdrop());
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
		for (MenuElement element : selection) {
			outline(g, element, bounds(element));
		}
		if (marqueeTo != null) {
			MenuPainter.Bounds area = marquee();
			Draw.rect(g, area.x(), area.y(), area.width(), area.height(), Theme.accent(40));
			Draw.border(g, area.x(), area.y(), area.width(), area.height(), Theme.accent());
			return;
		}
		for (int[] guide : guides) {
			if (guide[0] == 0) {
				Draw.rect(g, guide[1], 0, 1, height, Theme.accent(170));
			} else {
				Draw.rect(g, 0, guide[1], width, 1, Theme.accent(170));
			}
		}
		if (dragging != null || shaping != null) {
			drawMeasure(ui);
			return;
		}
		g.nextStratum();
		if (selected != null || editingBackground) {
			drawInspector(ui);
		} else if (!selection.isEmpty()) {
			drawSelectionTools(ui);
		}
		drawToolbar(ui);
		drawStatus(ui);
	}

	private void drawElement(UiContext ui, MenuElement element) {
		var g = ui.g();
		MenuPainter.Bounds bounds = bounds(element);
		element.updateHover(element == pointed && dragging == null && shaping == null, animated());
		if (element.type() == MenuElement.Type.BUTTON) {
			MenuPainter.button(g, font, element, bounds, false, true, 1f, animated());
		} else if (element.type() == MenuElement.Type.ICONS) {
			drawIcons(g, element, bounds);
		} else {
			MenuPainter.element(g, font, element, bounds, System.currentTimeMillis(), 1f, animated() && element != shaping && (dragging == null || !grabbed.containsKey(element)));
		}
		if (element.type() == MenuElement.Type.NEWS) {
			MenuPainter.fakeButton(g, font, Component.translatable("pretupid.title.read_news"), bounds.x() + MenuPanels.PADDING, bounds.y() + MenuPanels.NEWS_BODY,
				bounds.width() - 2 * MenuPanels.PADDING, MenuPanels.BUTTON_HEIGHT);
		} else if (element.type() == MenuElement.Type.ACCOUNT && MenuPanels.canRejoin()) {
			MenuPainter.fakeButton(g, font, MenuPanels.rejoinLabel(font, bounds.width()), bounds.x() + MenuPanels.PADDING, bounds.y() + MenuPanels.ACCOUNT_BODY,
				bounds.width() - 2 * MenuPanels.PADDING, MenuPanels.BUTTON_HEIGHT);
		}
		float turn = element.turn();
		MenuPainter.Bounds area = bounds.envelope(turn);
		boolean hover = ui.interactive(area.x(), area.y(), area.width(), area.height(), (x, y) -> bounds.contains(x, y, turn), new ElementHandler(element));
		if (hover) {
			pointing = element;
			if (!element.locked.enabled()) {
				ui.setCursor(Gfx.Cursor.RESIZE_ALL);
			}
		}
		g.pose().pushMatrix();
		MenuPainter.turn(g, turn, bounds.centerX(), bounds.centerY());
		if (element.image != null && usesImage(element)) {
			drawMissingImage(g, element, bounds);
		}
		if (hover && !chosen().contains(element)) {
			Draw.border(g, bounds.x() - 1, bounds.y() - 1, bounds.width() + 2, bounds.height() + 2, Theme.accent(150));
		}
		g.pose().popMatrix();
	}

	private final class ElementHandler implements UiContext.Handler {
		private final MenuElement element;
		private double pressedX;
		private double pressedY;
		private boolean chosenBefore;
		private boolean moved;

		ElementHandler(MenuElement element) {
			this.element = element;
		}

		@Override
		public boolean click(double mouseX, double mouseY, int button) {
			if (button == 2) {
				return false;
			}
			chosenBefore = chosen().contains(element);
			if (button == 0 && shiftDown()) {
				toggle(element);
				return true;
			}
			if (!chosenBefore) {
				choose(layout.members(element));
			}
			if (button != 0) {
				openContext(mouseX, mouseY);
			} else if (element.locked.enabled()) {
				startMarquee(mouseX, mouseY, List.of());
			} else {
				pressedX = mouseX;
				pressedY = mouseY;
				dragging = element;
				grabbed.clear();
				grabbed.putAll(movable());
				MenuPainter.Bounds area = union(grabbed.keySet());
				grabX = mouseX - area.x();
				grabY = mouseY - area.y();
			}
			return true;
		}

		@Override
		public void drag(double mouseX, double mouseY) {
			if (marqueeFrom != null) {
				dragMarquee(mouseX, mouseY);
			} else if (dragging == element) {
				moved |= Math.abs(mouseX - pressedX) >= 1 || Math.abs(mouseY - pressedY) >= 1;
				move(mouseX - grabX, mouseY - grabY);
			}
		}

		@Override
		public void release(double mouseX, double mouseY) {
			endMarquee();
			guides.clear();
			grabbed.clear();
			if (dragging == null) {
				return;
			}
			dragging = null;
			if (moved || !chosenBefore || selection.isEmpty()) {
				return;
			}
			List<MenuElement> members = layout.members(element);
			choose(members.equals(selection) ? List.of(element) : members);
		}

		@Override
		public boolean clickSound() {
			return false;
		}
	}

	private final class Backdrop implements UiContext.Handler {
		@Override
		public boolean click(double mouseX, double mouseY, int button) {
			boolean adding = button == 0 && shiftDown() && !editingBackground;
			if (!adding) {
				closeInspector();
			}
			if (button == 1) {
				openContext(mouseX, mouseY);
				return true;
			}
			if (button == 0) {
				startMarquee(mouseX, mouseY, chosen());
			}
			return button == 0;
		}

		@Override
		public void drag(double mouseX, double mouseY) {
			dragMarquee(mouseX, mouseY);
		}

		@Override
		public void release(double mouseX, double mouseY) {
			endMarquee();
		}

		@Override
		public boolean pointer() {
			return false;
		}

		@Override
		public boolean clickSound() {
			return false;
		}
	}

	private void startMarquee(double x, double y, List<MenuElement> base) {
		marqueeFrom = new double[] {x, y};
		marqueeTo = null;
		marqueeBase = base;
	}

	private void dragMarquee(double x, double y) {
		if (marqueeFrom == null || marqueeTo == null && Math.abs(x - marqueeFrom[0]) < MARQUEE_START && Math.abs(y - marqueeFrom[1]) < MARQUEE_START) {
			return;
		}
		marqueeTo = new double[] {x, y};
		MenuPainter.Bounds area = marquee();
		Set<MenuElement> found = new HashSet<>(marqueeBase);
		for (MenuElement element : layout.elements()) {
			MenuPainter.Bounds bounds = bounds(element).envelope(element.turn());
			if (!element.locked.enabled() && bounds.x() < area.right() && bounds.right() > area.x() && bounds.y() < area.bottom() && bounds.bottom() > area.y()) {
				found.addAll(layout.members(element));
			}
		}
		choose(found);
	}

	private void endMarquee() {
		marqueeFrom = null;
		marqueeTo = null;
	}

	private MenuPainter.Bounds marquee() {
		int left = (int) Math.floor(Math.min(marqueeFrom[0], marqueeTo[0]));
		int top = (int) Math.floor(Math.min(marqueeFrom[1], marqueeTo[1]));
		return new MenuPainter.Bounds(left, top, (int) Math.ceil(Math.max(marqueeFrom[0], marqueeTo[0])) - left + 1, (int) Math.ceil(Math.max(marqueeFrom[1], marqueeTo[1])) - top + 1);
	}

	private List<MenuElement> chosen() {
		return selected != null ? List.of(selected) : List.copyOf(selection);
	}

	private void choose(Collection<MenuElement> elements) {
		List<MenuElement> next = layout.elements().stream().filter(elements::contains).toList();
		if (editingBackground || !next.equals(chosen())) {
			scroll.reset();
		}
		editingBackground = false;
		selected = next.size() == 1 ? next.getFirst() : null;
		selection.clear();
		if (next.size() > 1) {
			selection.addAll(next);
		}
	}

	private void toggle(MenuElement element) {
		Set<MenuElement> next = new HashSet<>(chosen());
		List<MenuElement> members = layout.members(element);
		if (next.contains(element)) {
			members.forEach(next::remove);
		} else {
			next.addAll(members);
		}
		choose(next);
	}

	private Map<MenuElement, MenuPainter.Bounds> movable() {
		Map<MenuElement, MenuPainter.Bounds> result = new LinkedHashMap<>();
		chosen().stream().filter(element -> !element.locked.enabled()).forEach(element -> result.put(element, bounds(element)));
		return result;
	}

	private MenuPainter.Bounds union(Collection<MenuElement> elements) {
		List<MenuPainter.Bounds> areas = elements.stream().map(element -> bounds(element).envelope(element.turn())).toList();
		int left = areas.stream().mapToInt(MenuPainter.Bounds::x).min().orElse(0);
		int top = areas.stream().mapToInt(MenuPainter.Bounds::y).min().orElse(0);
		return new MenuPainter.Bounds(left, top, areas.stream().mapToInt(MenuPainter.Bounds::right).max().orElse(0) - left, areas.stream().mapToInt(MenuPainter.Bounds::bottom).max().orElse(0) - top);
	}

	private void shift(Map<MenuElement, MenuPainter.Bounds> starts, int dx, int dy) {
		starts.forEach((element, start) -> place(element, start.x() + dx, start.y() + dy));
		int reachX = dx;
		int reachY = dy;
		for (Map.Entry<MenuElement, MenuPainter.Bounds> entry : starts.entrySet()) {
			MenuPainter.Bounds now = bounds(entry.getKey());
			reachX = closer(reachX, now.x() - entry.getValue().x());
			reachY = closer(reachY, now.y() - entry.getValue().y());
		}
		if (reachX != dx || reachY != dy) {
			int x = reachX;
			int y = reachY;
			starts.forEach((element, start) -> place(element, start.x() + x, start.y() + y));
		}
	}

	private static int closer(int wanted, int reached) {
		return Math.abs(reached) < Math.abs(wanted) ? reached : wanted;
	}

	private void align(boolean horizontal, double at) {
		Map<MenuElement, MenuPainter.Bounds> elements = movable();
		MenuPainter.Bounds area = union(chosen());
		elements.forEach((element, bounds) -> {
			MenuPainter.Bounds box = bounds.envelope(element.turn());
			double x = area.x() + (area.width() - box.width()) * at + bounds.x() - box.x();
			double y = area.y() + (area.height() - box.height()) * at + bounds.y() - box.y();
			place(element, horizontal ? x : bounds.x(), horizontal ? bounds.y() : y);
		});
	}

	private void space(boolean horizontal) {
		ToIntFunction<MenuPainter.Bounds> start = horizontal ? MenuPainter.Bounds::x : MenuPainter.Bounds::y;
		ToIntFunction<MenuPainter.Bounds> size = horizontal ? MenuPainter.Bounds::width : MenuPainter.Bounds::height;
		Map<MenuElement, MenuPainter.Bounds> elements = movable();
		if (elements.size() < 3) {
			return;
		}
		MenuPainter.Bounds area = union(elements.keySet());
		Map<MenuElement, MenuPainter.Bounds> boxes = new LinkedHashMap<>();
		elements.forEach((element, bounds) -> boxes.put(element, bounds.envelope(element.turn())));
		double gap = (size.applyAsInt(area) - boxes.values().stream().mapToInt(size).sum()) / (elements.size() - 1.0);
		double at = start.applyAsInt(area);
		for (MenuElement element : boxes.keySet().stream().sorted(Comparator.comparingDouble(key -> start.applyAsInt(boxes.get(key)) + size.applyAsInt(boxes.get(key)) / 2.0)).toList()) {
			MenuPainter.Bounds bounds = elements.get(element);
			double moved = at + start.applyAsInt(bounds) - start.applyAsInt(boxes.get(element));
			place(element, horizontal ? moved : bounds.x(), horizontal ? bounds.y() : moved);
			at += size.applyAsInt(boxes.get(element)) + gap;
		}
	}

	private boolean oneGroup() {
		return !selection.isEmpty() && layout.members(selection.getFirst()).equals(selection);
	}

	private boolean anyGroup() {
		return chosen().stream().anyMatch(element -> !element.group.get().isEmpty());
	}

	private void group() {
		if (selection.size() > 1) {
			layout.group(List.copyOf(selection));
		}
	}

	private void ungroup() {
		Set<MenuElement> members = new HashSet<>();
		chosen().forEach(element -> members.addAll(layout.members(element)));
		members.forEach(element -> element.group.set(""));
		choose(members);
	}

	private static boolean usesImage(MenuElement element) {
		return switch (element.type()) {
			case IMAGE -> true;
			case LOGO -> element.logoStyle.get() == MenuElement.MenuLogoStyle.IMAGE;
			case BUTTON -> element.buttonStyle.get() == MenuElement.MenuButtonStyle.IMAGE;
			default -> false;
		};
	}

	private void fitImage() {
		if (fitting == null) {
			return;
		}
		if (!layout.elements().contains(fitting) || PretupidClient.get().menuImages().failed(fitting.image.get())) {
			fitting = null;
			return;
		}
		MenuImages.Texture texture = PretupidClient.get().menuImages().get(fitting.image.get(), fitting.width.intValue(), fitting.height.intValue());
		if (texture == null) {
			return;
		}
		MenuPainter.Bounds before = bounds(fitting);
		double ratio = texture.height() / (double) texture.width();
		double fitted = Math.min(fitting.width.get(), MenuElement.MAX_HEIGHT / ratio);
		fitting.width.set(fitted);
		fitting.height.set(fitted * ratio);
		MenuPainter.Bounds after = bounds(fitting);
		place(fitting, before.centerX() - after.width() / 2.0, before.centerY() - after.height() / 2.0);
		fitting = null;
		String previous = recorded;
		recorded = layout.toJson().toString();
		if (!recorded.equals(previous)) {
			changed();
		}
	}

	void imageChosen(TextSetting setting) {
		if (selected != null && selected.type() == MenuElement.Type.IMAGE && setting == selected.image) {
			fitting = selected;
		}
	}

	private void place(MenuElement element, double x, double y) {
		MenuPainter.place(element, (int) Math.round(x), (int) Math.round(y), bounds(element), width, height);
	}

	private void drawMeasure(UiContext ui) {
		if (shaping == null || measure == null) {
			return;
		}
		MenuPainter.Bounds area = bounds(shaping).envelope(shaping.turn());
		int w = font.width(measure) + 10;
		int x = Math.clamp(area.x() + (area.width() - w) / 2, 2, Math.max(2, width - w - 2));
		int y = area.bottom() + 20 + 14 > height ? Math.max(2, area.y() - 34) : area.bottom() + 20;
		ui.g().nextStratum();
		Draw.window(ui.g(), x, y, w, 14, Theme.popup(), Theme.windowBorder());
		Draw.text(ui.g(), font, measure, x + 5, y + 3, Theme.text());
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

	private static void outline(Gfx g, MenuElement element, MenuPainter.Bounds bounds) {
		g.pose().pushMatrix();
		MenuPainter.turn(g, element.turn(), bounds.centerX(), bounds.centerY());
		Draw.border(g, bounds.x() - 1, bounds.y() - 1, bounds.width() + 2, bounds.height() + 2, Theme.accent());
		g.pose().popMatrix();
	}

	private void drawSelection(UiContext ui, MenuElement element) {
		MenuPainter.Bounds bounds = bounds(element);
		float turn = element.turn();
		outline(ui.g(), element, bounds);
		MenuElement.Sizing sizing = element.type().sizing();
		if (sizing == MenuElement.Sizing.FIXED || element.locked.enabled()) {
			return;
		}
		if (element.type().turns()) {
			drawTurnGrip(ui, element, bounds, turn);
		}
		for (int vertical = -1; vertical <= 1; vertical++) {
			for (int horizontal = -1; horizontal <= 1; horizontal++) {
				if (horizontal == 0 && vertical == 0 || sizing == MenuElement.Sizing.WIDTH && vertical != 0) {
					continue;
				}
				drawSizeGrip(ui, element, bounds, turn, horizontal, vertical);
			}
		}
	}

	private static double[] local(MenuPainter.Bounds bounds, float turn, double x, double y) {
		double radians = Math.toRadians(turn);
		return new double[] {
			bounds.centerX() + x * Math.cos(radians) - y * Math.sin(radians),
			bounds.centerY() + x * Math.sin(radians) + y * Math.cos(radians)
		};
	}

	private void drawSizeGrip(UiContext ui, MenuElement element, MenuPainter.Bounds bounds, float turn, int horizontal, int vertical) {
		double[] at = local(bounds, turn, horizontal * Math.max(bounds.width(), GRIP_FRAME) / 2.0, vertical * Math.max(bounds.height(), GRIP_FRAME) / 2.0);
		boolean hover = ui.interactive((int) Math.round(at[0]) - GRIP_HIT, (int) Math.round(at[1]) - GRIP_HIT, GRIP_HIT * 2, GRIP_HIT * 2,
			new SizeGrip(element, bounds, turn, horizontal, vertical));
		if (hover) {
			boolean upright = Math.abs(Math.round(turn / 90f)) % 2 == 0;
			ui.setCursor(horizontal != 0 && vertical != 0 ? Gfx.Cursor.RESIZE_ALL : (vertical == 0) == upright ? Gfx.Cursor.RESIZE_EW : Gfx.Cursor.RESIZE_NS);
		}
		int w = horizontal == 0 ? 9 : 5;
		int h = vertical == 0 ? 9 : 5;
		drawGrip(ui.g(), at, turn, w, h, hover && dragging == null || shaping == element);
	}

	private static void drawGrip(Gfx g, double[] at, float turn, int w, int h, boolean bright) {
		g.pose().pushMatrix();
		g.pose().translate((float) at[0], (float) at[1]);
		g.pose().rotate((float) Math.toRadians(turn));
		g.pose().translate(-w / 2f, -h / 2f);
		Draw.rect(g, 0, 0, w, h, 0xFF000000);
		Draw.rect(g, 1, 1, w - 2, h - 2, bright ? 0xFFFFFFFF : Theme.accent());
		g.pose().popMatrix();
	}

	private void drawTurnGrip(UiContext ui, MenuElement element, MenuPainter.Bounds bounds, float turn) {
		double reach = Math.max(bounds.height(), GRIP_FRAME) / 2.0;
		TurnGrip grip = null;
		double[] at = null;
		for (int side : new int[] {-1, 1}) {
			double[] candidate = local(bounds, turn, 0, side * (reach + TURN_DISTANCE));
			boolean inside = candidate[0] >= GRIP_HIT && candidate[1] >= GRIP_HIT && candidate[0] <= width - GRIP_HIT && candidate[1] <= height - GRIP_HIT;
			if (at == null || inside) {
				at = candidate;
				grip = new TurnGrip(element, bounds, side);
			}
			if (inside) {
				break;
			}
		}
		var g = ui.g();
		g.pose().pushMatrix();
		MenuPainter.turn(g, turn, bounds.centerX(), bounds.centerY());
		int middle = (int) Math.round(bounds.centerX());
		int start = (int) Math.round(bounds.centerY() + grip.side * reach);
		Draw.rect(g, middle, grip.side < 0 ? start - TURN_DISTANCE : start, 1, TURN_DISTANCE, Theme.accent());
		g.pose().popMatrix();
		boolean hover = ui.interactive((int) Math.round(at[0]) - GRIP_HIT - 1, (int) Math.round(at[1]) - GRIP_HIT - 1, GRIP_HIT * 2 + 2, GRIP_HIT * 2 + 2, grip);
		drawGrip(g, at, turn + 45f, 7, 7, hover && dragging == null || shaping == element);
	}

	private abstract class Grip implements UiContext.Handler {
		final MenuElement element;
		final MenuPainter.Bounds start;

		Grip(MenuElement element, MenuPainter.Bounds start) {
			this.element = element;
			this.start = start;
		}

		abstract void grab(double mouseX, double mouseY);

		@Override
		public boolean click(double mouseX, double mouseY, int button) {
			if (button != 0) {
				return false;
			}
			shaping = element;
			measure = null;
			grab(mouseX, mouseY);
			return true;
		}

		@Override
		public void release(double mouseX, double mouseY) {
			shaping = null;
			measure = null;
		}

		@Override
		public boolean clickSound() {
			return false;
		}
	}

	private final class SizeGrip extends Grip {
		private final float turn;
		private final int horizontal;
		private final int vertical;
		private double offsetX;
		private double offsetY;

		SizeGrip(MenuElement element, MenuPainter.Bounds start, float turn, int horizontal, int vertical) {
			super(element, start);
			this.turn = turn;
			this.horizontal = horizontal;
			this.vertical = vertical;
		}

		@Override
		void grab(double mouseX, double mouseY) {
			double[] handle = local(start, turn, horizontal * start.width() / 2.0, vertical * start.height() / 2.0);
			offsetX = handle[0] - mouseX;
			offsetY = handle[1] - mouseY;
		}

		@Override
		public void drag(double mouseX, double mouseY) {
			double[] anchor = local(start, turn, -horizontal * start.width() / 2.0, -vertical * start.height() / 2.0);
			double radians = Math.toRadians(turn);
			double dx = mouseX + offsetX - anchor[0];
			double dy = mouseY + offsetY - anchor[1];
			double wantedWidth = horizontal == 0 ? start.width() : Math.max(1.0, horizontal * (dx * Math.cos(radians) + dy * Math.sin(radians)));
			double wantedHeight = vertical == 0 ? start.height() : Math.max(1.0, vertical * (dy * Math.cos(radians) - dx * Math.sin(radians)));
			resize(wantedWidth, wantedHeight);
			MenuPainter.Bounds resized = bounds(element);
			double towardX = horizontal * resized.width() / 2.0;
			double towardY = vertical * resized.height() / 2.0;
			double centerX = anchor[0] + towardX * Math.cos(radians) - towardY * Math.sin(radians);
			double centerY = anchor[1] + towardX * Math.sin(radians) + towardY * Math.cos(radians);
			place(element, centerX - resized.width() / 2.0, centerY - resized.height() / 2.0);
			measure = Component.literal(resized.width() + " x " + resized.height());
		}

		private void resize(double wantedWidth, double wantedHeight) {
			boolean corner = horizontal != 0 && vertical != 0;
			double factor = Math.max(wantedWidth / start.width(), wantedHeight / start.height());
			if (element.type().sizing() == MenuElement.Sizing.SCALE) {
				MenuPainter.Bounds current = bounds(element);
				if (corner) {
					element.scale.set(element.scale.get() * factor * start.width() / current.width());
				} else if (horizontal != 0) {
					element.stretchX.set(element.stretchX.get() * wantedWidth / current.width());
				} else {
					element.stretchY.set(element.stretchY.get() * wantedHeight / current.height());
				}
				return;
			}
			boolean proportional = corner && (element.type() == MenuElement.Type.IMAGE || shiftDown());
			if (horizontal != 0) {
				element.width.set(proportional ? start.width() * factor : wantedWidth);
			}
			if (vertical != 0) {
				element.height.set(proportional ? start.height() * factor : wantedHeight);
			}
		}
	}

	private final class TurnGrip extends Grip {
		private final int side;
		private double offset;

		TurnGrip(MenuElement element, MenuPainter.Bounds start, int side) {
			super(element, start);
			this.side = side;
		}

		private double angle(double mouseX, double mouseY) {
			return Math.toDegrees(Math.atan2(mouseY - start.centerY(), mouseX - start.centerX()));
		}

		@Override
		void grab(double mouseX, double mouseY) {
			offset = element.tilt.get() - angle(mouseX, mouseY);
		}

		@Override
		public void drag(double mouseX, double mouseY) {
			double wanted = angle(mouseX, mouseY) + offset;
			double nearest = Math.round(wanted / TURN_STEP) * TURN_STEP;
			boolean quarter = nearest % 45 == 0;
			if (shiftDown() || quarter && Math.abs(wanted - nearest) <= TURN_SNAP) {
				wanted = nearest;
			}
			wanted = Math.IEEEremainder(wanted, 360.0);
			element.tilt.set(wanted);
			place(element, start.x(), start.y());
			measure = Component.literal(element.tilt.format());
		}
	}

	private static boolean shiftDown() {
		return Platform.isKeyDown(InputConstants.KEY_LSHIFT) || Platform.isKeyDown(InputConstants.KEY_RSHIFT);
	}

	private void move(double rawX, double rawY) {
		if (grabbed.isEmpty()) {
			return;
		}
		int left = Integer.MAX_VALUE;
		int top = Integer.MAX_VALUE;
		int right = Integer.MIN_VALUE;
		int bottom = Integer.MIN_VALUE;
		for (Map.Entry<MenuElement, MenuPainter.Bounds> entry : grabbed.entrySet()) {
			MenuPainter.Bounds box = entry.getValue().envelope(entry.getKey().turn());
			left = Math.min(left, box.x());
			top = Math.min(top, box.y());
			right = Math.max(right, box.right());
			bottom = Math.max(bottom, box.bottom());
		}
		int[] snapX = snap((int) Math.round(rawX), right - left, width, true);
		int[] snapY = snap((int) Math.round(rawY), bottom - top, height, false);
		guides.clear();
		if (snapX[1] >= 0) {
			guides.add(new int[] {0, snapX[1]});
		}
		if (snapY[1] >= 0) {
			guides.add(new int[] {1, snapY[1]});
		}
		shift(grabbed, snapX[0] - left, snapY[0] - top);
	}

	private int[] snap(int position, int size, int screenSize, boolean horizontal) {
		int best = position;
		int guide = -1;
		int bestDistance = SNAP_DISTANCE;
		List<int[]> targets = new ArrayList<>();
		targets.add(new int[] {EDGE_MARGIN, EDGE_MARGIN});
		targets.add(new int[] {screenSize - size - EDGE_MARGIN, screenSize - EDGE_MARGIN});
		targets.add(new int[] {(screenSize - size) / 2, screenSize / 2});
		for (MenuElement other : layout.elements()) {
			if (grabbed.containsKey(other)) {
				continue;
			}
			MenuPainter.Bounds bounds = bounds(other).envelope(other.turn());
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
		int placementRows = editingBackground ? 0 : resizable(selected) ? 2 : 1;
		int contentHeight = (rows.size() + placementRows) * Widgets.ROW_HEIGHT;
		int listHeight = Math.min(contentHeight, room - HEADER_HEIGHT - footer - 6);
		int h = HEADER_HEIGHT + listHeight + footer + 6;
		Component title = editingBackground ? Component.translatable("pretupid.menu_editor.background") : selected.type().label();
		Panel panel = drawPanel(ui, title, h);
		int x = panel.x();
		int y = panel.y();
		int w = panel.w();
		int listY = y + HEADER_HEIGHT;
		scroll.begin(ui, "menu_editor.inspector", x + 1, listY, w - 2, listHeight, contentHeight);
		int rowY = listY - scroll.offset();
		if (placementRows > 0) {
			drawPlacement(ui, selected, x + 3, rowY, w - 8);
			rowY += placementRows * Widgets.ROW_HEIGHT;
		}
		for (Setting<?> setting : rows) {
			if (rowY + Widgets.ROW_HEIGHT > listY && rowY < listY + listHeight) {
				drawRow(ui, setting, x + 3, rowY, w - 8);
			}
			rowY += Widgets.ROW_HEIGHT;
		}
		scroll.end(ui, x + 1, listY, w - 2, listHeight);
		if (!editingBackground) {
			drawElementTools(ui, panel, y + h - FOOTER_HEIGHT + 1);
		}
	}

	private record Panel(int x, int y, int w) {
	}

	private Panel drawPanel(UiContext ui, Component title, int h) {
		var g = ui.g();
		int room = height - TOOLBAR_HEIGHT - 20;
		int w = Math.min(PANEL_WIDTH, width / 2);
		boolean left = false;
		if (!editingBackground) {
			MenuPainter.Bounds area = union(chosen());
			left = area.x() > width - area.right();
			int beside = Math.max(area.x(), width - area.right()) - PANEL_CLEARANCE;
			w = Math.clamp(beside, Math.min(PANEL_MIN_WIDTH, w), w);
		}
		int x = left ? 6 : width - w - 6;
		int y = Math.max(6, (room - h) / 2 + 6) + (toolbarAtTop ? TOOLBAR_HEIGHT + 6 : 0);
		if (panelAt != null) {
			x = Math.clamp(panelAt[0], 0, Math.max(0, width - w));
			y = Math.clamp(panelAt[1], 0, Math.max(0, height - h));
		}
		Draw.shadow(g, x, y, w, h, 3, 0.8f);
		Draw.window(g, x, y, w, h, Theme.window(), Theme.windowBorder());
		blockClicks(ui, x, y, w, h);
		if (ui.interactive(x, y, w, HEADER_HEIGHT, new PanelHandle(x, y))) {
			ui.setCursor(Gfx.Cursor.RESIZE_ALL);
		}
		Draw.text(g, font, Draw.ellipsize(font, title, w - 40), x + 8, y + 8, Theme.text());
		Widgets.iconButton(ui, "menu_editor.close", x + w - 20, y + 4, 15, 15, UiIcon.CLOSE, this::closeInspector);
		return new Panel(x, y, w);
	}

	private void drawSelectionTools(UiContext ui) {
		boolean grouped = oneGroup();
		Panel panel = drawPanel(ui, Component.translatable("pretupid.menu_editor.selected", selection.size()), HEADER_HEIGHT + 5 * TOOL_ROW + 4);
		int y = panel.y() + HEADER_HEIGHT;
		drawTools(ui, panel, y, new Tool("align_left", () -> align(true, 0)), new Tool("align_center", () -> align(true, 0.5)), new Tool("align_right", () -> align(true, 1)));
		drawTools(ui, panel, y + TOOL_ROW, new Tool("align_top", () -> align(false, 0)), new Tool("align_middle", () -> align(false, 0.5)), new Tool("align_bottom", () -> align(false, 1)));
		drawTools(ui, panel, y + 2 * TOOL_ROW, new Tool("space_x", () -> space(true)), new Tool("space_y", () -> space(false)));
		drawTools(ui, panel, y + 3 * TOOL_ROW, new Tool(grouped ? "ungroup" : "group", grouped ? this::ungroup : this::group), new Tool("paste", () -> paste(null)));
		drawTools(ui, panel, y + 4 * TOOL_ROW, new Tool("copy", () -> copy(chosen())), new Tool("duplicate", () -> duplicate(chosen())), new Tool("delete", () -> remove(chosen())));
	}

	private record Tool(String id, Runnable action) {
	}

	private void drawTools(UiContext ui, Panel panel, int y, Tool... tools) {
		int gap = 3;
		int column = (panel.w() - 12 - gap * (tools.length - 1)) / tools.length;
		for (int i = 0; i < tools.length; i++) {
			Tool tool = tools[i];
			Component label = Draw.ellipsize(font, Component.translatable("pretupid.menu_editor." + tool.id()), column - 4);
			Widgets.button(ui, "menu_editor." + tool.id(), panel.x() + 6 + i * (column + gap), y, column, 17, label,
				tool.id().equals("delete") ? Widgets.ButtonStyle.DANGER : Widgets.ButtonStyle.SECONDARY, tool.action());
		}
	}

	private static boolean resizable(MenuElement element) {
		return element.type().sizing() != MenuElement.Sizing.FIXED;
	}

	private void drawPlacement(UiContext ui, MenuElement element, int x, int y, int w) {
		MenuPainter.Bounds bounds = bounds(element);
		int fieldWidth = Math.min(46, (w - 50) / 2);
		int fieldsX = x + w - 6 - 2 * fieldWidth - 4;
		Draw.text(ui.g(), font, Component.translatable("pretupid.menu_editor.position"), x + 6, y + 7, Theme.text());
		fieldX.draw(ui, fieldsX, y + 4, fieldWidth, 14, Integer.toString(bounds.x()), value -> place(element, value, bounds(element).y()));
		fieldY.draw(ui, fieldsX + fieldWidth + 4, y + 4, fieldWidth, 14, Integer.toString(bounds.y()), value -> place(element, bounds(element).x(), value));
		if (resizable(element)) {
			int rowY = y + Widgets.ROW_HEIGHT;
			Draw.text(ui.g(), font, Draw.ellipsize(font, Component.literal(bounds.width() + " x " + bounds.height()), w - 2 * fieldWidth - 22), x + 6, rowY + 7, Theme.textMuted());
			Widgets.button(ui, "menu_editor.reset_size", fieldsX, rowY + 4, 2 * fieldWidth + 4, 14, Component.translatable("pretupid.menu_editor.reset_size"),
				Widgets.ButtonStyle.SECONDARY, () -> resetSize(element));
		}
	}

	private void resetSize(MenuElement element) {
		MenuPainter.Bounds before = bounds(element);
		if (element.stretchX != null) {
			element.stretchX.reset();
			element.stretchY.reset();
			element.scale.reset();
		}
		if (element.width != null) {
			element.width.reset();
		}
		if (element.height != null) {
			element.height.reset();
		}
		if (element.type() == MenuElement.Type.SPRITE) {
			MenuSprites.texture(element.sprite.get()).ifPresent(sprite -> element.scale.set(Math.max(sprite.width(), sprite.height()) / (double) MenuPainter.SPRITE_SIZE));
		} else if (usesImage(element) && element.width != null) {
			PretupidClient.get().menuImages().storedSize(element.image.get()).ifPresent(size -> {
				double guiScale = Math.max(1, minecraft.getWindow().getGuiScale());
				double shown = Math.min(1.0 / guiScale, Math.min(width / (double) size.width(), height / (double) size.height()));
				element.width.set(size.width() * shown);
				element.height.set(size.height() * shown);
			});
		}
		MenuPainter.Bounds after = bounds(element);
		place(element, before.centerX() - after.width() / 2.0, before.centerY() - after.height() / 2.0);
	}

	private final class PanelHandle implements UiContext.Handler {
		private final int startX;
		private final int startY;
		private double pressedX;
		private double pressedY;

		PanelHandle(int startX, int startY) {
			this.startX = startX;
			this.startY = startY;
		}

		@Override
		public boolean click(double mouseX, double mouseY, int button) {
			pressedX = mouseX;
			pressedY = mouseY;
			return button == 0;
		}

		@Override
		public void drag(double mouseX, double mouseY) {
			panelAt = new int[] {startX + (int) Math.round(mouseX - pressedX), startY + (int) Math.round(mouseY - pressedY)};
		}

		@Override
		public boolean clickSound() {
			return false;
		}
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
		selection.clear();
		editingBackground = false;
		panelAt = null;
	}

	private void drawRow(UiContext ui, Setting<?> setting, int x, int y, int w) {
		boolean action = selected != null && setting == selected.action;
		Runnable picker = action ? () -> openPopup(new MenuPickers.Actions(this, selected.action)) : setting instanceof TextSetting text ? picker(text) : null;
		if (picker == null) {
			Widgets.settingRow(ui, this, setting, x, y, w);
			return;
		}
		String value = setting instanceof TextSetting text ? text.get() : "";
		int controlWidth = Math.min(Widgets.CONTROL_WIDTH, Math.max(60, w / 2 - 6));
		int controlX = x + w - controlWidth - 6;
		Draw.text(ui.g(), font, Draw.ellipsize(font, setting.label(), controlX - x - 14), x + 6, y + 7, Theme.text());
		Component label = action ? MenuPickers.Actions.label(selected.action.get()) : value.isEmpty() ? Component.translatable("pretupid.menu_editor.choose")
			: Component.literal(setting.id().equals("sprite") || setting.id().equals("block") ? MenuSprites.title(value) : value);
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

	private void drawElementTools(UiContext ui, Panel panel, int y) {
		Tool copy = new Tool("copy", () -> copy(chosen()));
		Tool paste = new Tool("paste", () -> paste(null));
		if (selected.type().unique()) {
			drawTools(ui, panel, y, copy, paste);
		} else {
			drawTools(ui, panel, y, copy, paste, new Tool("duplicate", () -> duplicate(chosen())));
		}
		drawTools(ui, panel, y + TOOL_ROW, new Tool("backward", () -> reorder(chosen(), -1)), new Tool("forward", () -> reorder(chosen(), 1)), new Tool("delete", () -> remove(chosen())));
	}

	private void openContext(double mouseX, double mouseY) {
		List<MenuElement> elements = chosen();
		boolean any = !elements.isEmpty();
		List<MenuPickers.Entry> entries = new ArrayList<>();
		if (any) {
			entries.add(new MenuPickers.Entry("cut", "Ctrl+X", () -> cut(elements)));
			entries.add(new MenuPickers.Entry("copy", "Ctrl+C", () -> copy(elements)));
		}
		entries.add(new MenuPickers.Entry("paste", "Ctrl+V", () -> paste(new double[] {mouseX, mouseY})));
		if (!any) {
			entries.add(new MenuPickers.Entry("select_all", "Ctrl+A", this::chooseAll));
		} else {
			if (elements.stream().anyMatch(element -> !element.type().unique())) {
				entries.add(new MenuPickers.Entry("duplicate", "Ctrl+D", () -> duplicate(elements)));
			}
			if (elements.size() > 1 && !oneGroup()) {
				entries.add(new MenuPickers.Entry("group", "Ctrl+G", this::group));
			}
			if (anyGroup()) {
				entries.add(new MenuPickers.Entry("ungroup", "Ctrl+Shift+G", this::ungroup));
			}
			entries.add(new MenuPickers.Entry("forward", "", () -> reorder(elements, 1)));
			entries.add(new MenuPickers.Entry("backward", "", () -> reorder(elements, -1)));
			entries.add(new MenuPickers.Entry("center_x", "", () -> center(true)));
			entries.add(new MenuPickers.Entry("center_y", "", () -> center(false)));
			if (elements.stream().anyMatch(MenuEditorScreen::resizable)) {
				entries.add(new MenuPickers.Entry("reset_size", "", () -> elements.stream().filter(MenuEditorScreen::resizable).forEach(this::resetSize)));
			}
			entries.add(new MenuPickers.Entry("delete", "Del", () -> remove(elements)));
		}
		openPopup(new MenuPickers.Context(this, entries, (int) mouseX, (int) mouseY));
	}

	private void chooseAll() {
		choose(layout.elements().stream().filter(element -> !element.locked.enabled()).toList());
	}

	private void center(boolean horizontal) {
		Map<MenuElement, MenuPainter.Bounds> elements = movable();
		MenuPainter.Bounds area = union(elements.keySet());
		shift(elements, horizontal ? (width - area.width()) / 2 - area.x() : 0, horizontal ? 0 : (height - area.height()) / 2 - area.y());
	}

	private void copy(List<MenuElement> elements) {
		minecraft.keyboardHandler.setClipboard(MenuLayout.elementsCode(elements));
		Component name = elements.size() == 1 ? elements.getFirst().type().label() : Component.translatable("pretupid.menu_editor.count", elements.size());
		show(Component.translatable("pretupid.menu_editor.copied", name), false);
	}

	private void cut(List<MenuElement> elements) {
		copy(elements);
		remove(elements);
	}

	private void paste(double[] at) {
		String clipboard = minecraft.keyboardHandler.getClipboard();
		List<MenuElement> elements = MenuLayout.parseElements(clipboard);
		if (elements.isEmpty()) {
			Optional<com.google.gson.JsonObject> menu = MenuLayout.parseCode(clipboard);
			menu.ifPresent(this::applyShared);
			show(Component.translatable(menu.isPresent() ? "pretupid.menu_editor.code_applied" : "pretupid.menu_editor.paste_invalid"), menu.isEmpty());
			return;
		}
		if (!insert(elements)) {
			return;
		}
		if (at == null) {
			separate(chosen());
			return;
		}
		Map<MenuElement, MenuPainter.Bounds> starts = starts(chosen());
		MenuPainter.Bounds area = union(starts.keySet());
		shift(starts, (int) Math.round(at[0] - area.centerX()), (int) Math.round(at[1] - area.centerY()));
	}

	private Map<MenuElement, MenuPainter.Bounds> starts(List<MenuElement> elements) {
		Map<MenuElement, MenuPainter.Bounds> starts = new LinkedHashMap<>();
		elements.forEach(element -> starts.put(element, bounds(element)));
		return starts;
	}

	private boolean insert(List<MenuElement> elements) {
		Set<MenuElement.Type> taken = EnumSet.noneOf(MenuElement.Type.class);
		List<MenuElement> added = elements.stream().filter(element -> !element.type().unique() || !layout.has(element.type()) && taken.add(element.type())).toList();
		if (added.isEmpty()) {
			show(Component.translatable("pretupid.menu_editor.only_one", elements.getFirst().type().label()), true);
			return false;
		}
		if (layout.elements().size() + added.size() > MenuLayout.MAX_ELEMENTS) {
			show(Component.translatable("pretupid.menu_editor.full"), true);
			return false;
		}
		layout.addCopies(added);
		choose(added);
		return true;
	}

	private void separate(List<MenuElement> elements) {
		MenuElement first = elements.getFirst();
		for (int i = 0; i < MenuLayout.MAX_ELEMENTS; i++) {
			MenuPainter.Bounds bounds = bounds(first);
			boolean covered = layout.elements().stream().filter(other -> !elements.contains(other) && other.type() == first.type()).map(this::bounds)
				.anyMatch(other -> other.x() == bounds.x() && other.y() == bounds.y());
			if (!covered) {
				return;
			}
			shift(starts(elements), PASTE_OFFSET, PASTE_OFFSET);
			MenuPainter.Bounds moved = bounds(first);
			if (moved.x() == bounds.x() && moved.y() == bounds.y()) {
				shift(starts(elements), i * PASTE_OFFSET - bounds.x(), i * PASTE_OFFSET - bounds.y());
			}
		}
	}

	private void reorder(List<MenuElement> chosen, int direction) {
		List<MenuElement> order = layout.elements().stream().filter(chosen::contains).toList();
		for (MenuElement element : direction > 0 ? order.reversed() : order) {
			reorder(element, chosen, direction);
		}
	}

	private void reorder(MenuElement element, List<MenuElement> chosen, int direction) {
		List<MenuElement> elements = layout.elements();
		boolean button = element.type() == MenuElement.Type.BUTTON;
		int from = elements.indexOf(element);
		int to = from + direction;
		while (to >= 0 && to < elements.size() && (elements.get(to).type() == MenuElement.Type.BUTTON) != button) {
			to += direction;
		}
		if (from >= 0 && to >= 0 && to < elements.size() && !chosen.contains(elements.get(to))) {
			elements.remove(from);
			elements.add(to, element);
		}
	}

	private void duplicate(List<MenuElement> elements) {
		List<MenuElement> copies = elements.stream().filter(element -> !element.type().unique()).map(MenuElement::copy).toList();
		if (!copies.isEmpty() && insert(copies)) {
			separate(chosen());
		}
	}

	private void remove(List<MenuElement> elements) {
		boolean hadEditButton = elements.stream().anyMatch(MenuElement::opensEditor);
		layout.elements().removeAll(elements);
		layout.pruneGroups();
		closeInspector();
		if (hadEditButton && layout.editButtons().isEmpty()) {
			show(Component.translatable("pretupid.menu_editor.edit_button_removed", PretupidClient.get().keybinds().openMenu().getTranslatedKeyMessage()), false);
		}
	}

	void add(MenuElement element) {
		closePopup();
		if (!insert(List.of(element))) {
			return;
		}
		if (element.opensEditor()) {
			FreeCorner.place(element, layout, font, width, height);
		} else {
			separate(List.of(element));
		}
		track();
		if (element.image != null && usesImage(element)) {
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
		List<Integer> chosen = chosen().stream().map(layout.elements()::indexOf).toList();
		to.push(recorded);
		recorded = from.pop();
		layout.apply(JsonParser.parseString(recorded).getAsJsonObject());
		boolean background = editingBackground;
		choose(chosen.stream().filter(index -> index >= 0 && index < layout.elements().size()).map(layout.elements()::get).toList());
		editingBackground = background;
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

	void applyPreset(MenuPresets.Preset preset) {
		closeInspector();
		layout.applyPreset(preset);
		track();
	}

	void applyShared(com.google.gson.JsonObject json) {
		closeInspector();
		layout.applyShared(json);
		settle();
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
		List<MenuElement> chosen = chosen();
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
			if (event.key() == InputConstants.KEY_V) {
				paste(null);
				track();
				return true;
			}
			if (event.key() == InputConstants.KEY_A) {
				chooseAll();
				return true;
			}
			if (event.key() == InputConstants.KEY_G) {
				if (event.hasShiftDown()) {
					ungroup();
				} else {
					group();
				}
				track();
				return true;
			}
			if (!chosen.isEmpty() && event.key() == InputConstants.KEY_D) {
				duplicate(chosen);
				track();
				return true;
			}
			if (!chosen.isEmpty() && event.key() == InputConstants.KEY_C) {
				copy(chosen);
				return true;
			}
			if (!chosen.isEmpty() && event.key() == InputConstants.KEY_X) {
				cut(chosen);
				track();
				return true;
			}
		}
		if (chosen.isEmpty()) {
			return false;
		}
		if (event.isEscape()) {
			closeInspector();
			return true;
		}
		if (event.key() == InputConstants.KEY_DELETE || event.key() == InputConstants.KEY_BACKSPACE) {
			remove(chosen);
			return true;
		}
		int step = event.hasShiftDown() ? 5 : 1;
		int dx = event.isLeft() ? -step : event.isRight() ? step : 0;
		int dy = event.isUp() ? -step : event.isDown() ? step : 0;
		if (dx == 0 && dy == 0) {
			return false;
		}
		shift(movable(), dx, dy);
		return true;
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
			} else if (target.type() == MenuElement.Type.BUTTON) {
				target.buttonStyle.set(MenuElement.MenuButtonStyle.IMAGE);
			} else {
				fitting = target;
			}
			target.image.set(name);
		} else {
			MenuElement element = new MenuElement(MenuElement.Type.IMAGE);
			element.image.set(name);
			if (insert(List.of(element))) {
				separate(List.of(element));
				fitting = element;
			}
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
