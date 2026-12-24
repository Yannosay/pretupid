package net.pretupid.client.ui.screen;

import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.pretupid.client.PretupidClient;
import net.pretupid.client.menu.MenuAction;
import net.pretupid.client.menu.MenuBackground;
import net.pretupid.client.menu.MenuElement;
import net.pretupid.client.menu.MenuImages;
import net.pretupid.client.menu.MenuLayout;
import net.pretupid.client.menu.MenuPainter;
import net.pretupid.client.menu.MenuPresets;
import net.pretupid.client.menu.MenuSprites;
import net.pretupid.client.platform.Gfx;
import net.pretupid.client.setting.EnumSetting;
import net.pretupid.client.setting.TextSetting;
import net.pretupid.client.ui.Draw;
import net.pretupid.client.ui.Popup;
import net.pretupid.client.ui.ScrollState;
import net.pretupid.client.ui.TextInput;
import net.pretupid.client.ui.Theme;
import net.pretupid.client.ui.UiContext;
import net.pretupid.client.ui.UiIcon;
import net.pretupid.client.ui.Widgets;
import net.pretupid.client.util.PlatformOpener;

final class MenuPickers {
	private static final int VIRTUAL_WIDTH = 480;
	private static final int VIRTUAL_HEIGHT = 270;
	private static final int ROW = 16;
	static final int CARD_WIDTH = 96;
	static final int CARD_HEIGHT = 54;

	private MenuPickers() {
	}

	record PresetPreview(MenuPresets.Preset preset, MenuLayout layout) {
		static List<PresetPreview> all() {
			List<PresetPreview> previews = new ArrayList<>();
			for (MenuPresets.Preset preset : MenuPresets.all()) {
				MenuLayout layout = new MenuLayout();
				layout.apply(preset.layout());
				previews.add(new PresetPreview(preset, layout));
			}
			return previews;
		}
	}

	static void preview(UiContext ui, Font font, MenuLayout layout, int x, int y, int w, int h, boolean animated) {
		Gfx g = ui.g();
		long now = System.currentTimeMillis();
		ui.pushClip(x, y, w, h);
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(w / (float) VIRTUAL_WIDTH, h / (float) VIRTUAL_HEIGHT);
		if (layout.background().backdrop.get() == MenuBackground.MenuBackdrop.PANORAMA) {
			Draw.verticalGradient(g, 0, 0, VIRTUAL_WIDTH, VIRTUAL_HEIGHT * 2 / 3, 0xFF6E9FD8, 0xFFBFD9EE);
			Draw.verticalGradient(g, 0, VIRTUAL_HEIGHT * 2 / 3, VIRTUAL_WIDTH, VIRTUAL_HEIGHT / 3, 0xFF6C9A55, 0xFF41663A);
		}
		MenuPainter.background(g, layout.background(), VIRTUAL_WIDTH, VIRTUAL_HEIGHT, now, 1f, animated);
		for (MenuElement element : layout.elements()) {
			MenuPainter.Bounds bounds = MenuPainter.bounds(element, font, VIRTUAL_WIDTH, VIRTUAL_HEIGHT, 3);
			switch (element.type()) {
				case BUTTON -> MenuPainter.button(g, font, element, bounds, false, true, 1f, animated);
				case ICONS -> {
					for (int i = 0; i < 3; i++) {
						int offset = i * (MenuPainter.ICON_SIZE + MenuPainter.ICON_GAP);
						boolean vertical = element.vertical.enabled();
						MenuPainter.fakeButton(g, font, null, bounds.x() + (vertical ? 0 : offset), bounds.y() + (vertical ? offset : 0), MenuPainter.ICON_SIZE, MenuPainter.ICON_SIZE);
					}
				}
				case ACCOUNT, NEWS -> {
				}
				default -> MenuPainter.element(g, font, element, bounds, now, 1f, animated);
			}
		}
		g.pose().popMatrix();
		ui.popClip();
	}

	private static void frame(UiContext ui, int x, int y, int w, int h, Component title) {
		Draw.shadow(ui.g(), x, y, w, h, 4, 1f);
		Draw.window(ui.g(), x, y, w, h, Theme.popup(), Theme.windowBorder());
		MenuEditorScreen.blockClicks(ui, x, y, w, h);
		if (title != null) {
			Draw.text(ui.g(), ui.font(), title, x + 8, y + 8, Theme.text());
		}
	}

	static final class Presets implements Popup {
		private final MenuEditorScreen editor;
		private final List<PresetPreview> previews = PresetPreview.all();
		private final ScrollState scroll = new ScrollState();

		Presets(MenuEditorScreen editor) {
			this.editor = editor;
		}

		@Override
		public void draw(UiContext ui, int screenWidth, int screenHeight) {
			int columns = Math.clamp((screenWidth - 28) / (CARD_WIDTH + 4), 1, 4);
			int rowHeight = CARD_HEIGHT + 16;
			int rows = (previews.size() + columns - 1) / columns;
			int w = columns * (CARD_WIDTH + 4) + 14;
			int listHeight = Math.min(rows * rowHeight, screenHeight - 70);
			int h = listHeight + 54;
			int x = (screenWidth - w) / 2;
			int y = (screenHeight - h) / 2;
			frame(ui, x, y, w, h, Component.translatable("pretupid.menu_editor.presets"));
			int listY = y + 22;
			scroll.begin(ui, "menu_presets", x + 4, listY, w - 8, listHeight, rows * rowHeight);
			for (int i = 0; i < previews.size(); i++) {
				PresetPreview entry = previews.get(i);
				int cx = x + 8 + i % columns * (CARD_WIDTH + 4);
				int cy = listY + i / columns * rowHeight - scroll.offset();
				if (cy + rowHeight < listY || cy > listY + listHeight) {
					continue;
				}
				presetCard(ui, entry, cx, cy, false, () -> {
					editor.applyPreset(entry.preset());
					editor.closePopup();
				});
			}
			scroll.end(ui, x + 4, listY, w - 8, listHeight);
			int half = (w - 20) / 2;
			int footerY = y + h - 24;
			Widgets.button(ui, "menu_presets.copy", x + 8, footerY, half, 18, Component.translatable("pretupid.menu_editor.copy_code"), Widgets.ButtonStyle.SECONDARY, () -> {
				Minecraft.getInstance().keyboardHandler.setClipboard(editor.layout().toCode());
				editor.show(Component.translatable("pretupid.menu_editor.code_copied"), false);
				editor.closePopup();
			});
			Widgets.button(ui, "menu_presets.paste", x + 12 + half, footerY, half, 18, Component.translatable("pretupid.menu_editor.paste_code"), Widgets.ButtonStyle.SECONDARY, () -> {
				Optional<JsonObject> parsed = MenuLayout.parseCode(Minecraft.getInstance().keyboardHandler.getClipboard());
				parsed.ifPresent(editor::applyShared);
				editor.show(Component.translatable(parsed.isPresent() ? "pretupid.menu_editor.code_applied" : "pretupid.menu_editor.code_invalid"), parsed.isEmpty());
				editor.closePopup();
			});
		}
	}

	static void presetCard(UiContext ui, PresetPreview entry, int x, int y, boolean active, Runnable action) {
		boolean hover = ui.interactive(x, y, CARD_WIDTH, CARD_HEIGHT + 13, UiContext.Handler.onClick(action));
		Draw.border(ui.g(), x - 1, y - 1, CARD_WIDTH + 2, CARD_HEIGHT + 2, active || hover ? Theme.accent() : Theme.surfaceBorder());
		preview(ui, ui.font(), entry.layout(), x, y, CARD_WIDTH, CARD_HEIGHT, ui.animationsEnabled() && (hover || active));
		Draw.centered(ui.g(), ui.font(), entry.preset().label(), x + CARD_WIDTH / 2, y + CARD_HEIGHT + 4, active || hover ? Theme.text() : Theme.textMuted());
	}

	record Entry(String id, String keys, Runnable action) {
		Component label() {
			return Component.translatable("pretupid.menu_editor." + id);
		}
	}

	private static boolean row(UiContext ui, int x, int y, int w, Component label, boolean active, Runnable action) {
		boolean hover = ui.interactive(x, y, w, ROW, UiContext.Handler.onClick(action));
		if (hover || active) {
			Draw.rect(ui.g(), x, y, w, ROW, hover ? Theme.surfaceHover() : Theme.surface());
		}
		Draw.text(ui.g(), ui.font(), Draw.ellipsize(ui.font(), label, w - 10), x + 5, y + 4, hover || active ? Theme.text() : Theme.textMuted());
		return hover;
	}

	static final class Context implements Popup {
		private static final int WIDTH = 142;
		private final MenuEditorScreen editor;
		private final List<Entry> entries;
		private final int anchorX;
		private final int anchorY;

		Context(MenuEditorScreen editor, List<Entry> entries, int anchorX, int anchorY) {
			this.editor = editor;
			this.entries = entries;
			this.anchorX = anchorX;
			this.anchorY = anchorY;
		}

		@Override
		public void draw(UiContext ui, int screenWidth, int screenHeight) {
			int h = entries.size() * ROW + 8;
			int x = Math.clamp(anchorX, 4, Math.max(4, screenWidth - WIDTH - 4));
			int y = Math.clamp(anchorY, 4, Math.max(4, screenHeight - h - 4));
			frame(ui, x, y, WIDTH, h, null);
			for (int i = 0; i < entries.size(); i++) {
				Entry entry = entries.get(i);
				int rowY = y + 4 + i * ROW;
				row(ui, x + 4, rowY, WIDTH - 8, entry.label(), false, () -> {
					editor.closePopup();
					entry.action().run();
				});
				Draw.text(ui.g(), ui.font(), entry.keys(), x + WIDTH - 9 - ui.font().width(entry.keys()), rowY + 4, Theme.textDim());
			}
		}
	}

	static final class Elements implements Popup {
		private static final int COLUMN = 104;
		private final MenuEditorScreen editor;
		private final int anchorX;
		private final int anchorY;
		private final boolean below;
		private final List<Column> columns = new ArrayList<>();

		private record Item(Component label, MenuElement element) {
		}

		private record Column(Component title, List<Item> items) {
		}

		Elements(MenuEditorScreen editor, int anchorX, int anchorY, boolean below) {
			this.editor = editor;
			this.anchorX = anchorX;
			this.anchorY = anchorY;
			this.below = below;
			List<Item> logos = new ArrayList<>();
			for (MenuElement.MenuLogoStyle style : MenuElement.MenuLogoStyle.values()) {
				MenuElement element = new MenuElement(MenuElement.Type.LOGO);
				element.logoStyle.set(style);
				logos.add(new Item(Component.translatable("pretupid.enum.menulogostyle." + style.name().toLowerCase(Locale.ROOT)), element));
			}
			column("elements", items(MenuElement.Type.BUTTON, MenuElement.Type.TEXT, MenuElement.Type.IMAGE, MenuElement.Type.SPRITE, MenuElement.Type.BOX));
			column("logos", logos);
			List<Item> extras = items(MenuElement.Type.SPLASH, MenuElement.Type.VERSION, MenuElement.Type.ICONS, MenuElement.Type.ACCOUNT, MenuElement.Type.NEWS);
			extras.addFirst(new Item(Component.translatable("pretupid.menu_editor.open"), editor.layout().createEditButton()));
			extras.add(text("clock", "{time}"));
			extras.add(text("greeting", "{greeting}, {player}!"));
			column("extras", extras);
		}

		private static Item text(String id, String content) {
			MenuElement element = new MenuElement(MenuElement.Type.TEXT);
			element.text.set(content);
			element.scale.set(2.0);
			return new Item(Component.translatable("pretupid.menu_editor.add_" + id), element);
		}

		private List<Item> items(MenuElement.Type... types) {
			List<Item> items = new ArrayList<>();
			for (MenuElement.Type type : types) {
				if (!type.unique() || !editor.layout().has(type)) {
					items.add(new Item(type.label(), new MenuElement(type)));
				}
			}
			return items;
		}

		private void column(String id, List<Item> items) {
			columns.add(new Column(Component.translatable("pretupid.menu_editor.add_" + id), items));
		}

		@Override
		public void draw(UiContext ui, int screenWidth, int screenHeight) {
			int rows = columns.stream().mapToInt(column -> column.items().size()).max().orElse(0);
			int columnWidth = Math.min(COLUMN, (screenWidth - 16) / columns.size());
			int w = columns.size() * columnWidth + 8;
			int h = rows * ROW + 24;
			int x = Math.clamp(anchorX, 4, Math.max(4, screenWidth - w - 4));
			int y = below ? anchorY : Math.max(4, anchorY - h);
			frame(ui, x, y, w, h, null);
			for (int i = 0; i < columns.size(); i++) {
				Column column = columns.get(i);
				int columnX = x + 4 + i * columnWidth;
				Draw.text(ui.g(), ui.font(), column.title(), columnX + 5, y + 7, Theme.accentText());
				for (int j = 0; j < column.items().size(); j++) {
					Item item = column.items().get(j);
					row(ui, columnX, y + 20 + j * ROW, columnWidth, item.label(), false, () -> editor.add(item.element()));
				}
			}
		}
	}

	static final class Actions implements Popup {
		private static final int COLUMN = 128;
		private final MenuEditorScreen editor;
		private final EnumSetting<MenuAction> setting;
		private final ScrollState scroll = new ScrollState();

		Actions(MenuEditorScreen editor, EnumSetting<MenuAction> setting) {
			this.editor = editor;
			this.setting = setting;
		}

		static Component label(MenuAction action) {
			return Component.translatable("pretupid.enum.menuaction." + action.name().toLowerCase(Locale.ROOT));
		}

		@Override
		public void draw(UiContext ui, int screenWidth, int screenHeight) {
			MenuAction[] actions = MenuAction.values();
			int columns = Math.clamp((screenWidth - 24) / COLUMN, 1, 3);
			int rows = (actions.length + columns - 1) / columns;
			int w = columns * COLUMN + 14;
			int listHeight = Math.min(rows * ROW, screenHeight - 50);
			int h = listHeight + 30;
			int x = (screenWidth - w) / 2;
			int y = (screenHeight - h) / 2;
			frame(ui, x, y, w, h, Component.translatable("pretupid.menu_setting.action"));
			int listY = y + 22;
			scroll.begin(ui, "menu_actions", x + 4, listY, w - 8, listHeight, rows * ROW);
			for (int i = 0; i < actions.length; i++) {
				MenuAction action = actions[i];
				int rowY = listY + i % rows * ROW - scroll.offset();
				if (rowY + ROW > listY && rowY < listY + listHeight) {
					row(ui, x + 5 + i / rows * COLUMN, rowY, COLUMN - 2, label(action), action == setting.get(), () -> {
						setting.set(action);
						editor.track();
						editor.closePopup();
					});
				}
			}
			scroll.end(ui, x + 4, listY, w - 8, listHeight);
		}
	}

	static final class Sprites implements Popup {
		private static final int CELL = 20;
		private final MenuEditorScreen editor;
		private final TextSetting setting;
		private final boolean optional;
		private final Map<String, List<String>> folders = new LinkedHashMap<>();
		private final List<String> shown = new ArrayList<>();
		private final TextInput search = new TextInput(40);
		private String folder;
		private final ScrollState scroll = new ScrollState();

		Sprites(MenuEditorScreen editor, TextSetting setting, boolean optional, boolean blocksOnly) {
			this.editor = editor;
			this.setting = setting;
			this.optional = optional;
			for (String name : blocksOnly ? List.of("block") : MenuSprites.FOLDERS) {
				List<String> names = MenuSprites.all(name);
				if (!names.isEmpty()) {
					folders.put(name, names);
				}
			}
			folder = folders.keySet().stream().filter(name -> setting.get().startsWith(name + "/")).findFirst().orElse(blocksOnly ? "block" : "item");
			filter("");
			search.onChange(this::filter);
		}

		private void filter(String text) {
			String query = text.strip().toLowerCase(Locale.ROOT).replace(' ', '_');
			shown.clear();
			if (query.isEmpty()) {
				shown.addAll(folders.getOrDefault(folder, List.of()));
			} else {
				folders.forEach((name, names) -> names.stream().filter(entry -> entry.substring(name.length() + 1).contains(query)).forEach(shown::add));
			}
			scroll.reset();
		}

		private void tabs(UiContext ui, int x, int y, int w) {
			int width = w / folders.size();
			int index = 0;
			for (String name : folders.keySet()) {
				boolean active = search.value().isBlank() && name.equals(folder);
				Component label = Component.translatable("pretupid.menu_editor.folder." + name.substring(name.lastIndexOf('/') + 1));
				Widgets.button(ui, "menu_sprites." + name, x + index++ * width, y, width - 2, 15, label, active ? Widgets.ButtonStyle.PRIMARY : Widgets.ButtonStyle.SECONDARY, () -> {
					folder = name;
					search.setValueSilently("");
					filter("");
				});
			}
		}

		private void choose(String name) {
			setting.set(name);
			editor.track();
			editor.closePopup();
		}

		@Override
		public void draw(UiContext ui, int screenWidth, int screenHeight) {
			int columns = Math.clamp((screenWidth - 40) / CELL, 6, 14);
			int w = columns * CELL + 20;
			int h = Math.min(220, screenHeight - 20);
			int x = (screenWidth - w) / 2;
			int y = (screenHeight - h) / 2;
			frame(ui, x, y, w, h, null);
			int clearWidth = optional ? 50 : 0;
			search.draw(ui, x + 8, y + 8, w - 16 - (optional ? clearWidth + 4 : 0), 16, Component.translatable("pretupid.ui.search"));
			if (optional) {
				Widgets.button(ui, "menu_sprites.none", x + w - 8 - clearWidth, y + 8, clearWidth, 16, Component.translatable("pretupid.menu_editor.none"), Widgets.ButtonStyle.SECONDARY,
					() -> choose(""));
			}
			boolean tabbed = folders.size() > 1;
			if (tabbed) {
				tabs(ui, x + 8, y + 28, w - 14);
			}
			int listY = y + (tabbed ? 48 : 30);
			int listHeight = h - (tabbed ? 56 : 38);
			int rows = (shown.size() + columns - 1) / columns;
			scroll.begin(ui, "menu_sprites", x + 8, listY, w - 12, listHeight, rows * CELL);
			int first = Math.max(0, scroll.offset() / CELL);
			int last = Math.min(rows, first + listHeight / CELL + 2);
			for (int index = first * columns; index < Math.min(shown.size(), last * columns); index++) {
				String name = shown.get(index);
				int cx = x + 8 + index % columns * CELL;
				int cy = listY + index / columns * CELL - scroll.offset();
				boolean hover = ui.interactive(cx, cy, CELL - 1, CELL - 1, UiContext.Handler.onClick(() -> choose(name)));
				if (hover || name.equals(setting.get())) {
					Draw.rect(ui.g(), cx, cy, CELL - 1, CELL - 1, hover ? Theme.surfaceActive() : Theme.accent(120));
				}
				MenuSprites.draw(ui.g(), name, cx + 2, cy + 2, 16, -1);
				if (hover) {
					ui.tooltip(Component.literal(MenuSprites.title(name)));
				}
			}
			scroll.end(ui, x + 8, listY, w - 12, listHeight);
			if (shown.isEmpty()) {
				Draw.centered(ui.g(), ui.font(), Component.translatable("pretupid.menu_editor.no_results"), x + w / 2, listY + 20, Theme.textMuted());
			}
		}
	}

	static final class Images implements Popup {
		private static final int CELL_WIDTH = 84;
		private static final int CELL_HEIGHT = 62;
		private final MenuEditorScreen editor;
		private final TextSetting setting;
		private final ScrollState scroll = new ScrollState();
		private List<String> names;

		Images(MenuEditorScreen editor, TextSetting setting) {
			this.editor = editor;
			this.setting = setting;
			this.names = images().names();
		}

		private static MenuImages images() {
			return PretupidClient.get().menuImages();
		}

		@Override
		public void draw(UiContext ui, int screenWidth, int screenHeight) {
			int columns = Math.clamp((screenWidth - 40) / CELL_WIDTH, 2, 4);
			int w = columns * CELL_WIDTH + 18;
			int h = Math.min(210, screenHeight - 20);
			int x = (screenWidth - w) / 2;
			int y = (screenHeight - h) / 2;
			frame(ui, x, y, w, h, Component.translatable("pretupid.menu_editor.images"));
			Widgets.button(ui, "menu_images.folder", x + w - 98, y + 5, 90, 15, Component.translatable("pretupid.menu_editor.open_folder"), Widgets.ButtonStyle.SECONDARY,
				() -> PlatformOpener.openFolder(images().directory()));
			Draw.centered(ui.g(), ui.font(), Draw.ellipsize(ui.font(), Component.translatable("pretupid.menu_editor.drop_images"), w - 16), x + w / 2, y + h - 14, Theme.textMuted());
			int listY = y + 26;
			int listHeight = h - 44;
			int rows = (names.size() + columns - 1) / columns;
			scroll.begin(ui, "menu_images", x + 6, listY, w - 10, listHeight, rows * CELL_HEIGHT);
			for (int i = 0; i < names.size(); i++) {
				int cy = listY + i / columns * CELL_HEIGHT - scroll.offset();
				if (cy + CELL_HEIGHT > listY && cy < listY + listHeight) {
					cell(ui, names.get(i), x + 8 + i % columns * CELL_WIDTH, cy);
				}
			}
			scroll.end(ui, x + 6, listY, w - 10, listHeight);
		}

		private void cell(UiContext ui, String name, int x, int y) {
			int w = CELL_WIDTH - 6;
			int h = CELL_HEIGHT - 6;
			boolean hover = ui.interactive(x, y, w, h, UiContext.Handler.onClick(() -> {
				setting.set(name);
				editor.imageChosen(setting);
				editor.track();
				editor.closePopup();
			}));
			Draw.rect(ui.g(), x, y, w, h, Theme.input());
			MenuImages.Texture texture = images().get(name, w, h);
			if (texture != null) {
				float scale = Math.min(w / (float) texture.width(), h / (float) texture.height());
				int drawnWidth = Math.max(1, Math.round(texture.width() * scale));
				int drawnHeight = Math.max(1, Math.round(texture.height() * scale));
				ui.g().blit(texture.id(), x + (w - drawnWidth) / 2, y + (h - drawnHeight) / 2, 0f, 0f, drawnWidth, drawnHeight, texture.width(), texture.height(), texture.width(), texture.height());
			}
			Draw.border(ui.g(), x, y, w, h, hover || name.equals(setting.get()) ? Theme.accent() : Theme.surfaceBorder());
			if (hover) {
				ui.tooltip(Component.literal(name));
				Widgets.iconButton(ui, "menu_images.delete." + name, x + w - 15, y + 2, 13, 13, UiIcon.CLOSE, () -> {
					images().delete(name);
					names = images().names();
				});
			}
		}
	}

	static final class Worlds implements Popup {
		private static final int WIDTH = 200;
		private static final int ROW = 18;
		private final MenuEditorScreen editor;
		private final TextSetting setting;
		private final ScrollState scroll = new ScrollState();
		private final List<String> worlds = new ArrayList<>();

		Worlds(MenuEditorScreen editor, TextSetting setting) {
			this.editor = editor;
			this.setting = setting;
			Path saves = MenuActions.savesDirectory();
			if (Files.isDirectory(saves)) {
				try (DirectoryStream<Path> stream = Files.newDirectoryStream(saves, path -> Files.isRegularFile(path.resolve("level.dat")))) {
					for (Path path : stream) {
						worlds.add(path.getFileName().toString());
					}
				} catch (IOException exception) {
					PretupidClient.LOGGER.warn("Could not list worlds", exception);
				}
			}
			worlds.sort(String.CASE_INSENSITIVE_ORDER);
		}

		@Override
		public void draw(UiContext ui, int screenWidth, int screenHeight) {
			int listHeight = Math.min(Math.max(1, worlds.size()) * ROW, screenHeight - 60);
			int h = listHeight + 32;
			int x = (screenWidth - WIDTH) / 2;
			int y = (screenHeight - h) / 2;
			frame(ui, x, y, WIDTH, h, Component.translatable("pretupid.menu_editor.worlds"));
			int listY = y + 24;
			if (worlds.isEmpty()) {
				Draw.text(ui.g(), ui.font(), Component.translatable("pretupid.menu_editor.no_worlds"), x + 8, listY + 4, Theme.textMuted());
				return;
			}
			scroll.begin(ui, "menu_worlds", x + 6, listY, WIDTH - 10, listHeight, worlds.size() * ROW);
			for (int i = 0; i < worlds.size(); i++) {
				String world = worlds.get(i);
				int rowY = listY + i * ROW - scroll.offset();
				boolean hover = ui.interactive(x + 6, rowY, WIDTH - 16, ROW, UiContext.Handler.onClick(() -> {
					setting.set(world);
					editor.track();
					editor.closePopup();
				}));
				if (hover || world.equals(setting.get())) {
					Draw.rect(ui.g(), x + 6, rowY, WIDTH - 16, ROW, hover ? Theme.surfaceHover() : Theme.surface());
				}
				Draw.text(ui.g(), ui.font(), Draw.ellipsize(ui.font(), world, WIDTH - 28), x + 11, rowY + 5, Theme.text());
			}
			scroll.end(ui, x + 6, listY, WIDTH - 10, listHeight);
		}
	}
}
