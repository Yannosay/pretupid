package net.pretupid.client.ui.screen;

import java.util.List;
import java.util.Set;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.pretupid.client.PretupidClient;
import net.pretupid.client.config.ClientSettings;
import net.pretupid.client.hud.HudLayer;
import net.pretupid.client.hud.HudModule;
import net.pretupid.client.menu.MenuLayout;
import net.pretupid.client.menu.MenuPainter;
import net.pretupid.client.module.Module;
import net.pretupid.client.module.hud.ArmorHud;
import net.pretupid.client.module.hud.ComboHud;
import net.pretupid.client.module.hud.CoordinatesHud;
import net.pretupid.client.module.hud.CpsHud;
import net.pretupid.client.module.hud.FpsHud;
import net.pretupid.client.module.hud.KeystrokesHud;
import net.pretupid.client.module.hud.PingHud;
import net.pretupid.client.module.hud.PotionHud;
import net.pretupid.client.platform.Gfx;
import net.pretupid.client.platform.Platform;
import net.pretupid.client.setting.Setting;
import net.pretupid.client.ui.Draw;
import net.pretupid.client.ui.Easing;
import net.pretupid.client.ui.MenuTheme;
import net.pretupid.client.ui.PretupidScreen;
import net.pretupid.client.ui.ScrollState;
import net.pretupid.client.ui.Theme;
import net.pretupid.client.ui.UiContext;
import net.pretupid.client.ui.UiIcon;
import net.pretupid.client.ui.Widgets;

public final class WelcomeScreen extends PretupidScreen {
	private enum Step {
		LOOK,
		MENU,
		HUD,
		ONLINE,
		KEYS
	}

	private enum HudSet {
		NONE(Set.of()),
		BASIC(Set.of(FpsHud.class, PingHud.class, CoordinatesHud.class)),
		PVP(Set.of(FpsHud.class, PingHud.class, CpsHud.class, KeystrokesHud.class, ArmorHud.class, PotionHud.class, ComboHud.class));

		private final Set<Class<? extends HudModule>> modules;

		HudSet(Set<Class<? extends HudModule>> modules) {
			this.modules = modules;
		}
	}

	private static final int[] ACCENTS = {0xFF9399F5, 0xFF4A9EFF, 0xFF2DD4BF, 0xFF4ADE80, 0xFFFACC15, 0xFFFB923C, 0xFFF87171, 0xFFE879F9};
	private static final int HEADER = 40;
	private static final int FOOTER = 32;
	private static final int PADDING = 14;

	private final ClientSettings settings = PretupidClient.get().settings();
	private final MenuLayout layout = PretupidClient.get().menuLayout();
	private final List<MenuPickers.PresetPreview> presets = MenuPickers.PresetPreview.all();
	private final ScrollState scroll = new ScrollState();
	private Step step = Step.LOOK;
	private String preset = "standard";
	private HudSet hudSet;

	public WelcomeScreen(Screen parent) {
		super(Component.translatable("pretupid.welcome.title"), parent);
	}

	@Override
	protected void renderScreenBackground(Gfx graphics, int mouseX, int mouseY, float partialTick) {
		drawPanorama(graphics, partialTick);
		MenuPainter.background(graphics, layout.background(), width, height, System.currentTimeMillis(), 1f, settings.animations.enabled());
	}

	@Override
	protected void drawContent(UiContext ui) {
		var g = ui.g();
		if (step == Step.HUD) {
			for (Module module : PretupidClient.get().modules().all()) {
				if (module.isEnabled() && module instanceof HudModule hud) {
					HudLayer.draw(g, font, minecraft, hud, width, height, true);
				}
			}
			g.nextStratum();
		}
		int w = Math.min(436, width - 16);
		int h = Math.min(228, height - 12);
		int x = (width - w) / 2;
		int y = (height - h) / 2;
		float open = Easing.outCubic(openProgress());
		g.pose().pushMatrix();
		g.pose().translate(0f, (1f - open) * 10f);
		Draw.shadow(g, x, y, w, h, 4, 1f);
		Draw.window(g, x, y, w, h, Theme.window(), Theme.windowBorder());
		MenuEditorScreen.blockClicks(ui, x, y, w, h);
		UiIcon.drawLogo(g, x + PADDING, y + 10, 20);
		Draw.scaled(g, font, Component.translatable("pretupid.welcome." + id(step)), x + PADDING + 28, y + 13, 1.5f, Theme.text(), false);
		drawProgress(g, x + w - PADDING, y + 17);
		int bodyX = x + PADDING;
		int bodyY = y + HEADER;
		int bodyWidth = w - PADDING * 2;
		int bodyHeight = h - HEADER - FOOTER;
		float slide = ui.animateFrom("welcome.step." + step, 1f, 0f, 14f);
		g.pose().pushMatrix();
		g.pose().translate(Math.round(slide * 14f), 0f);
		switch (step) {
			case LOOK -> drawLook(ui, bodyX, bodyY, bodyWidth);
			case MENU -> drawMenu(ui, bodyX, bodyY, bodyWidth, bodyHeight);
			case HUD -> drawHud(ui, bodyX, bodyY, bodyWidth);
			case ONLINE -> drawRows(ui, bodyX, bodyY, bodyWidth, List.of(settings.sharePresence, settings.showCosmetics, settings.allowFriendRequests, settings.shareServerWithFriends, settings.serverCompatibility));
			case KEYS -> drawKeys(ui, bodyX, bodyY, bodyWidth);
		}
		g.pose().popMatrix();
		drawFooter(ui, x, y + h - FOOTER, w);
		g.pose().popMatrix();
	}

	private static String id(Step step) {
		return step.name().toLowerCase(java.util.Locale.ROOT);
	}

	private void drawProgress(Gfx g, int right, int y) {
		Step[] steps = Step.values();
		for (int i = 0; i < steps.length; i++) {
			int color = i <= step.ordinal() ? Theme.accent() : Theme.surfaceHover();
			Draw.rect(g, right - (steps.length - i) * 12 + 2, y, 10, 4, color);
		}
	}

	private void drawLook(UiContext ui, int x, int y, int w) {
		var g = ui.g();
		MenuTheme[] themes = MenuTheme.values();
		int columns = 3;
		int cellWidth = (w - (columns - 1) * 6) / columns;
		for (int i = 0; i < themes.length; i++) {
			MenuTheme theme = themes[i];
			int cx = x + i % columns * (cellWidth + 6);
			int cy = y + i / columns * 42;
			boolean active = settings.menuTheme.get() == theme;
			boolean hover = ui.interactive(cx, cy, cellWidth, 36, UiContext.Handler.onClick(() -> settings.menuTheme.set(theme)));
			theme.preview(g, cx, cy, cellWidth, 36);
			Draw.border(g, cx - 1, cy - 1, cellWidth + 2, 38, active ? Theme.accent() : hover ? Theme.textDim() : Theme.surfaceBorder());
			Draw.text(g, font, settings.menuTheme.valueLabel(theme), cx + 8, cy + 14, theme.textColor());
		}
		int swatchY = y + 94;
		Draw.text(g, font, settings.accent.label(), x, swatchY + 5, Theme.textMuted());
		int start = x + w - ACCENTS.length * 24 + 4;
		for (int i = 0; i < ACCENTS.length; i++) {
			int accent = ACCENTS[i];
			int sx = start + i * 24;
			boolean active = settings.accent.argb() == accent && !settings.accent.chroma();
			boolean hover = ui.interactive(sx, swatchY, 20, 18, UiContext.Handler.onClick(() -> {
				settings.accent.setChroma(false);
				settings.accent.setArgb(accent);
			}));
			Draw.slab(g, sx, swatchY, 20, 18, accent, false);
			if (active || hover) {
				Draw.border(g, sx - 1, swatchY - 1, 22, 20, active ? 0xFFFFFFFF : 0x90FFFFFF);
			}
		}
	}

	private void drawMenu(UiContext ui, int x, int y, int w, int h) {
		int columns = Math.clamp(w / (MenuPickers.CARD_WIDTH + 4), 1, 4);
		int rowHeight = MenuPickers.CARD_HEIGHT + 18;
		int rows = (presets.size() + columns - 1) / columns;
		int gap = Math.min(16, (w - 6 - columns * MenuPickers.CARD_WIDTH) / Math.max(1, columns - 1));
		int left = x + (w - columns * MenuPickers.CARD_WIDTH - (columns - 1) * gap) / 2;
		scroll.begin(ui, "welcome_presets", x - 2, y, w + 4, h, rows * rowHeight);
		for (int i = 0; i < presets.size(); i++) {
			MenuPickers.PresetPreview entry = presets.get(i);
			int cy = y + 2 + i / columns * rowHeight - scroll.offset();
			if (cy + rowHeight < y || cy > y + h) {
				continue;
			}
			MenuPickers.presetCard(ui, entry, left + i % columns * (MenuPickers.CARD_WIDTH + gap), cy, preset.equals(entry.preset().id()), () -> {
				preset = entry.preset().id();
				layout.apply(entry.preset().layout());
				layout.refreshCustom();
			});
		}
		scroll.end(ui, x - 2, y, w + 4, h);
	}

	private void drawHud(UiContext ui, int x, int y, int w) {
		HudSet[] sets = HudSet.values();
		int cellWidth = (w - (sets.length - 1) * 8) / sets.length;
		for (int i = 0; i < sets.length; i++) {
			HudSet set = sets[i];
			int cx = x + i * (cellWidth + 8);
			boolean active = hudSet == set;
			boolean hover = ui.interactive(cx, y, cellWidth, 124, UiContext.Handler.onClick(() -> applyHud(set)));
			Draw.box(ui.g(), cx, y, cellWidth, 124, active || hover ? Theme.surface() : Theme.panel());
			Draw.border(ui.g(), cx, y, cellWidth, 124, active ? Theme.accent() : Theme.surfaceBorder());
			Draw.text(ui.g(), font, Component.translatable("pretupid.welcome.hud." + set.name().toLowerCase(java.util.Locale.ROOT)), cx + 8, y + 8, Theme.text());
			int rowY = y + 24;
			for (Module module : PretupidClient.get().modules().all()) {
				if (set.modules.contains(module.getClass())) {
					Draw.text(ui.g(), font, Draw.ellipsize(font, module.name(), cellWidth - 16), cx + 8, rowY, Theme.textMuted());
					rowY += 12;
				}
			}
		}
	}

	private void applyHud(HudSet set) {
		hudSet = set;
		for (Module module : PretupidClient.get().modules().all()) {
			if (module instanceof HudModule) {
				module.setEnabled(set.modules.contains(module.getClass()));
			}
		}
	}

	private void drawRows(UiContext ui, int x, int y, int w, List<Setting<?>> rows) {
		int rowY = y;
		for (Setting<?> setting : rows) {
			Widgets.settingRow(ui, this, setting, x, rowY, w);
			rowY += Widgets.ROW_HEIGHT;
		}
	}

	private void drawKeys(UiContext ui, int x, int y, int w) {
		Component menuKey = PretupidClient.get().keybinds().openMenu().getTranslatedKeyMessage();
		int keyWidth = Math.min(Widgets.CONTROL_WIDTH, w / 2 - 6);
		Draw.text(ui.g(), font, Component.translatable("key.pretupid.menu"), x + 6, y + 7, Theme.text());
		Draw.slab(ui.g(), x + w - keyWidth - 6, y + 4, keyWidth, 14, Theme.surface(), false);
		Draw.centered(ui.g(), font, Draw.ellipsize(font, menuKey, keyWidth - 6), x + w - 6 - keyWidth / 2, y + 7, Theme.text());
		Widgets.settingRow(ui, this, settings.hudEditorKey, x, y + Widgets.ROW_HEIGHT, w);
	}

	private void drawFooter(UiContext ui, int x, int y, int w) {
		int buttonWidth = 84;
		int right = x + w - PADDING - buttonWidth;
		boolean last = step.ordinal() == Step.values().length - 1;
		if (!last) {
			Component skip = Component.translatable("pretupid.welcome.skip");
			Widgets.button(ui, "welcome.skip", x + PADDING - 6, y + 4, font.width(skip) + 12, 18, skip, Widgets.ButtonStyle.GHOST, this::onClose);
		}
		if (step != Step.LOOK) {
			Widgets.button(ui, "welcome.back", right - buttonWidth - 6, y + 4, buttonWidth, 18, Component.translatable("gui.back"), Widgets.ButtonStyle.SECONDARY, () -> go(-1));
		}
		Widgets.button(ui, "welcome.next", right, y + 4, buttonWidth, 18, Component.translatable(last ? "pretupid.welcome.finish" : "pretupid.welcome.next"), Widgets.ButtonStyle.PRIMARY, () -> go(1));
	}

	private void go(int direction) {
		int next = step.ordinal() + direction;
		if (next >= Step.values().length) {
			onClose();
			return;
		}
		step = Step.values()[Math.max(0, next)];
		scroll.reset();
		ui.setAnimation("welcome.step." + step, direction);
	}

	@Override
	protected boolean handleKey(KeyEvent event) {
		if (event.isConfirmation()) {
			go(1);
			return true;
		}
		return false;
	}

	@Override
	public void onClose() {
		settings.setupDone.set(true);
		PretupidClient.get().config().saveAsync();
		Platform.setScreen(parent instanceof TitleScreen ? new TitleScreen() : parent);
	}
}
