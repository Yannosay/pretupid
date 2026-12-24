package net.pretupid.client.menu;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.pretupid.client.PretupidClient;
import net.pretupid.client.PretupidInfo;
import net.pretupid.client.platform.Gfx;
import net.pretupid.client.ui.Draw;
import net.pretupid.client.ui.Theme;
import net.pretupid.client.util.Colors;

public final class MenuPainter {
	public record Bounds(int x, int y, int width, int height) {
		public int right() {
			return x + width;
		}

		public int bottom() {
			return y + height;
		}

		public double centerX() {
			return x + width / 2.0;
		}

		public double centerY() {
			return y + height / 2.0;
		}

		public boolean contains(double px, double py, float turn) {
			double radians = Math.toRadians(turn);
			double dx = px - centerX();
			double dy = py - centerY();
			double localX = dx * Math.cos(radians) + dy * Math.sin(radians);
			double localY = dy * Math.cos(radians) - dx * Math.sin(radians);
			return localX >= -width / 2.0 && localX < width / 2.0 && localY >= -height / 2.0 && localY < height / 2.0;
		}

		public Bounds envelope(float turn) {
			int marginX = marginX(turn);
			int marginY = marginY(turn);
			return new Bounds(x - marginX, y - marginY, width + 2 * marginX, height + 2 * marginY);
		}

		public int marginX(float turn) {
			return turn == 0f ? 0 : (int) Math.ceil((span(width, height, turn) - width) / 2.0 - 0.01);
		}

		public int marginY(float turn) {
			return turn == 0f ? 0 : (int) Math.ceil((span(height, width, turn) - height) / 2.0 - 0.01);
		}

		private static double span(int along, int across, float turn) {
			double radians = Math.toRadians(turn);
			return along * Math.abs(Math.cos(radians)) + across * Math.abs(Math.sin(radians));
		}
	}

	private static final Identifier LOGO = Identifier.withDefaultNamespace("textures/gui/title/minecraft.png");
	private static final Identifier EDITION = Identifier.withDefaultNamespace("textures/gui/title/edition.png");
	private static final Identifier MINCERAFT = Identifier.withDefaultNamespace("textures/gui/title/minceraft.png");
	private static final Identifier REALMS = Identifier.withDefaultNamespace("textures/gui/title/realms.png");
	private static final Identifier SPLASHES = Identifier.withDefaultNamespace("texts/splashes.txt");
	private static final Identifier BUTTON = Identifier.withDefaultNamespace("widget/button");
	private static final Identifier BUTTON_HOVER = Identifier.withDefaultNamespace("widget/button_highlighted");
	private static final Identifier BUTTON_DISABLED = Identifier.withDefaultNamespace("widget/button_disabled");
	private static final int LOGO_WIDTH = 256;
	private static final int LOGO_HEIGHT = 51;
	private static final int WORDMARK_HEIGHT = 44;
	private static final int EDITION_WIDTH = 128;
	private static final int EDITION_HEIGHT = 14;
	private static final int REALMS_HEIGHT = 35;
	private static final int VERSION_HEIGHT = 20;
	public static final int SPRITE_SIZE = 16;
	private static final int PRETUPID_LOGO = 64;
	private static final int PRETUPID_TEXT_SCALE = 4;
	private static final int TEXT_LOGO_SCALE = 4;
	private static final float CHROMA_SPREAD = 0.25f;
	private static final int BLOCK_SIZE = 32;
	private static final int MIN_PANEL_WIDTH = 90;
	private static final int PANEL_CLEARANCE = 116;
	public static final int ICON_SIZE = 20;
	public static final int ICON_GAP = 4;
	private static final String FALLBACK_SPLASH = "Pretupid!";
	private static String splash;

	private MenuPainter() {
	}

	public static Bounds bounds(MenuElement element, Font font, int screenWidth, int screenHeight, int icons) {
		int width;
		int height;
		switch (element.type()) {
			case LOGO -> {
				float scale = element.scale.floatValue();
				width = Math.round(logoWidth(element, font) * scale);
				height = Math.round(logoHeight(element) * scale);
			}
			case TEXT, SPLASH -> {
				float scale = textScale(element, font);
				width = Math.round(Math.max(4, font.width(textOf(element))) * scale);
				height = Math.round(9 * scale);
			}
			case SPRITE -> {
				MenuSprites.Sprite sprite = MenuSprites.texture(element.sprite.get()).orElse(null);
				float size = SPRITE_SIZE * element.scale.floatValue();
				float longest = sprite == null ? 1f : Math.max(sprite.width(), sprite.height());
				width = Math.round(sprite == null ? size : size * sprite.width() / longest);
				height = Math.round(sprite == null ? size : size * sprite.height() / longest);
			}
			case ICONS -> {
				int length = Math.max(1, icons) * (ICON_SIZE + ICON_GAP) - ICON_GAP;
				width = element.vertical.enabled() ? ICON_SIZE : length;
				height = element.vertical.enabled() ? length : ICON_SIZE;
			}
			case ACCOUNT -> {
				width = panelWidth(element, screenWidth);
				height = MenuPanels.accountHeight();
			}
			case NEWS -> {
				width = panelWidth(element, screenWidth);
				height = MenuPanels.newsHeight();
			}
			case VERSION -> {
				float scale = element.scale.floatValue();
				width = Math.round(versionWidth(font) * scale);
				height = Math.round(VERSION_HEIGHT * scale);
			}
			default -> {
				width = element.width.intValue();
				height = element.height.intValue();
			}
		}
		if (element.stretchX != null) {
			width = Math.round(width * element.stretchX.floatValue() / 100f);
			height = Math.round(height * element.stretchY.floatValue() / 100f);
		}
		Bounds size = new Bounds(0, 0, Math.max(1, width), Math.max(1, height));
		float turn = element.turn();
		return new Bounds(element.position().resolveX(screenWidth, size.width(), size.marginX(turn)),
			element.position().resolveY(screenHeight, size.height(), size.marginY(turn)), size.width(), size.height());
	}

	public static void place(MenuElement element, int x, int y, Bounds size, int screenWidth, int screenHeight) {
		float turn = element.turn();
		element.position().place(x, y, size.width(), size.height(), screenWidth, screenHeight, size.marginX(turn), size.marginY(turn));
	}

	private static int versionWidth(Font font) {
		return Math.max(font.width(gameVersion()), font.width(clientVersion()));
	}

	private static int logoWidth(MenuElement element, Font font) {
		return switch (element.logoStyle.get()) {
			case MINECRAFT, WORDMARK, MINCERAFT -> LOGO_WIDTH;
			case EDITION, REALMS -> EDITION_WIDTH;
			case PRETUPID -> PRETUPID_LOGO;
			case PRETUPID_TEXT -> MenuLogo.PRETUPID_TEXT.width() * PRETUPID_TEXT_SCALE;
			case TEXT -> Math.max(8, font.width(logoText(element))) * TEXT_LOGO_SCALE;
			case IMAGE -> 200;
		};
	}

	private static int logoHeight(MenuElement element) {
		return switch (element.logoStyle.get()) {
			case MINECRAFT -> LOGO_HEIGHT;
			case WORDMARK, MINCERAFT -> WORDMARK_HEIGHT;
			case EDITION -> EDITION_HEIGHT;
			case REALMS -> REALMS_HEIGHT;
			case PRETUPID -> PRETUPID_LOGO;
			case PRETUPID_TEXT -> MenuLogo.PRETUPID_TEXT.height() * PRETUPID_TEXT_SCALE;
			case TEXT -> 9 * TEXT_LOGO_SCALE;
			case IMAGE -> {
				MenuImages.Texture texture = images().get(element.image.get(), Math.round(200 * element.scale.floatValue()), 0);
				yield texture == null ? 60 : Math.clamp(Math.round(200f * texture.height() / texture.width()), 4, 200);
			}
		};
	}

	private static Component logoText(MenuElement element) {
		String text = element.text.get().strip();
		return Component.literal(text.isEmpty() ? "Minecraft" : MenuText.fill(text)).withStyle(style -> style.withBold(true));
	}

	private static Component textOf(MenuElement element) {
		String text = element.text.get();
		Component shown = Component.literal(element.type() == MenuElement.Type.SPLASH && text.isBlank() ? splash() : MenuText.fill(text));
		return element.bold != null && element.bold.enabled() ? shown.copy().withStyle(style -> style.withBold(true)) : shown;
	}

	private static float textScale(MenuElement element, Font font) {
		float scale = element.scale.floatValue();
		return element.type() == MenuElement.Type.SPLASH ? scale * 180f / (font.width(textOf(element)) + 32) : scale;
	}

	private static int panelWidth(MenuElement element, int screenWidth) {
		return Math.min(element.width.intValue(), Math.max(MIN_PANEL_WIDTH, screenWidth / 2 - PANEL_CLEARANCE));
	}

	public static String gameVersion() {
		return "Minecraft " + SharedConstants.getCurrentVersion().name() + "/Fabric";
	}

	public static String clientVersion() {
		return "Pretupid Client " + PretupidInfo.displayVersion();
	}

	private static MenuImages images() {
		return PretupidClient.get().menuImages();
	}

	private static String splash() {
		if (splash == null) {
			splash = FALLBACK_SPLASH;
			try (BufferedReader reader = Minecraft.getInstance().getResourceManager().openAsReader(SPLASHES)) {
				List<String> lines = reader.lines().map(String::strip).filter(line -> !line.isEmpty()).toList();
				if (!lines.isEmpty()) {
					splash = lines.get(java.util.concurrent.ThreadLocalRandom.current().nextInt(lines.size()));
				}
			} catch (IOException | UncheckedIOException exception) {
				PretupidClient.LOGGER.debug("Could not read the splash texts", exception);
			}
		}
		return splash;
	}

	public static void background(Gfx g, MenuBackground background, int width, int height, long now, float fade, boolean animated) {
		switch (background.backdrop.get()) {
			case PANORAMA -> {
			}
			case COLOR -> Draw.verticalGradient(g, 0, 0, width, height, background.top.resolve(), background.bottom.resolve(CHROMA_SPREAD));
			case BLOCK -> {
				Draw.rect(g, 0, 0, width, height, 0xFF000000);
				MenuSprites.texture(background.block.get()).ifPresent(sprite -> {
					for (int y = 0; y < height; y += BLOCK_SIZE) {
						for (int x = 0; x < width; x += BLOCK_SIZE) {
							MenuSprites.draw(g, sprite, x, y, BLOCK_SIZE, BLOCK_SIZE, 0xFFFFFFFF);
						}
					}
				});
			}
			case IMAGE -> cover(g, background, width, height);
		}
		Draw.rect(g, 0, 0, width, height, background.tint.resolve());
		if (background.flicker.enabled() && animated) {
			double seconds = (now % 3_600_000L) / 1000.0;
			double wave = Math.sin(seconds * 7.3) * Math.sin(seconds * 3.1) * Math.sin(seconds * 13.7);
			Draw.rect(g, 0, 0, width, height, Colors.withAlpha(0, (int) Math.round(26 + 70 * Math.max(0, wave))));
		}
		vignette(g, width, height, background.vignette.intValue() / 100f);
		background.effect.get().draw(g, width, height, background.effectColor.resolve(), background.effectAmount.intValue(), animated ? now : 0L, fade);
	}

	private static void cover(Gfx g, MenuBackground background, int width, int height) {
		Draw.verticalGradient(g, 0, 0, width, height, background.top.resolve(), background.bottom.resolve(CHROMA_SPREAD));
		MenuImages.Texture texture = images().get(background.image.get(), width, height);
		if (texture == null) {
			return;
		}
		float scale = Math.max(width / (float) texture.width(), height / (float) texture.height());
		int regionWidth = Math.clamp(Math.round(width / scale), 1, texture.width());
		int regionHeight = Math.clamp(Math.round(height / scale), 1, texture.height());
		g.blit(texture.id(), 0, 0, (texture.width() - regionWidth) / 2f, (texture.height() - regionHeight) / 2f, width, height,
			regionWidth, regionHeight, texture.width(), texture.height());
	}

	private static void vignette(Gfx g, int width, int height, float strength) {
		if (strength <= 0f) {
			return;
		}
		int edge = Math.round(230 * strength);
		Draw.verticalGradient(g, 0, 0, width, height / 3, Colors.withAlpha(0, edge), 0);
		Draw.verticalGradient(g, 0, height * 2 / 3, width, height - height * 2 / 3, 0, Colors.withAlpha(0, edge));
		int side = Math.max(24, width / 4);
		for (int x = 0; x < side; x += 2) {
			float falloff = 1f - x / (float) side;
			int shade = Colors.withAlpha(0, Math.round(edge * 0.8f * falloff * falloff));
			Draw.rect(g, x, 0, 2, height, shade);
			Draw.rect(g, width - x - 2, 0, 2, height, shade);
		}
	}

	public static void element(Gfx g, Font font, MenuElement element, Bounds placed, long now, float fade, boolean animated) {
		float alpha = fade * element.opacityFactor();
		if (alpha < 0.02f) {
			return;
		}
		g.pose().pushMatrix();
		transform(g, element, placed, now, animated);
		hover(g, element, placed, now, alpha, animated);
		Bounds bounds = stretch(g, element, placed);
		int white = Colors.multiplyAlpha(tone(element, 0xFFFFFFFF), alpha);
		switch (element.type()) {
			case LOGO -> logo(g, font, element, bounds, alpha);
			case TEXT, SPLASH -> Draw.scaled(g, font, textOf(element), bounds.x(), bounds.y(), textScale(element, font),
				Colors.multiplyAlpha(tone(element, element.color.resolve()), alpha), element.type() == MenuElement.Type.SPLASH || element.shadow.enabled());
			case SPRITE -> MenuSprites.texture(element.sprite.get()).ifPresent(sprite -> MenuSprites.draw(g, sprite, bounds.x(), bounds.y(), bounds.width(), bounds.height(), white));
			case IMAGE -> image(g, element.image.get(), bounds, white);
			case BOX -> {
				Draw.rect(g, bounds.x(), bounds.y(), bounds.width(), bounds.height(), Colors.multiplyAlpha(tone(element, element.fill.resolve()), alpha));
				Draw.border(g, bounds.x(), bounds.y(), bounds.width(), bounds.height(), Colors.multiplyAlpha(element.color.resolve(), alpha));
			}
			case VERSION -> {
				int tint = Colors.multiplyAlpha(tone(element, element.color.resolve()), alpha);
				boolean right = placed.centerX() > g.guiWidth() / 2.0;
				float scale = element.scale.floatValue();
				g.pose().translate(bounds.x(), bounds.y());
				g.pose().scale(scale, scale);
				versionLine(g, font, clientVersion(), 0, tint, right);
				versionLine(g, font, gameVersion(), 10, tint, right);
			}
			case ACCOUNT -> MenuPanels.account(g, font, bounds.x(), bounds.y(), bounds.width(), Math.round(255 * alpha));
			case NEWS -> MenuPanels.news(g, font, bounds.x(), bounds.y(), bounds.width(), Math.round(255 * alpha));
			default -> {
			}
		}
		g.pose().popMatrix();
	}

	private static void versionLine(Gfx g, Font font, String text, int y, int color, boolean right) {
		Draw.textShadow(g, font, Component.literal(text), right ? versionWidth(font) - font.width(text) : 0, y, color);
	}

	private static Bounds stretch(Gfx g, MenuElement element, Bounds bounds) {
		if (element.stretchX == null || element.stretchX.isDefault() && element.stretchY.isDefault()) {
			return bounds;
		}
		float x = element.stretchX.floatValue() / 100f;
		float y = element.stretchY.floatValue() / 100f;
		g.pose().translate(bounds.x(), bounds.y());
		g.pose().scale(x, y);
		return new Bounds(0, 0, Math.max(1, Math.round(bounds.width() / x)), Math.max(1, Math.round(bounds.height() / y)));
	}

	public static void turn(Gfx g, float degrees, double centerX, double centerY) {
		g.pose().translate((float) centerX, (float) centerY);
		g.pose().rotate((float) Math.toRadians(degrees));
		g.pose().translate((float) -centerX, (float) -centerY);
	}

	private static void transform(Gfx g, MenuElement element, Bounds bounds, long now, boolean animated) {
		float tilt = element.turn();
		float scale = 1f;
		float dx = 0f;
		float dy = 0f;
		double seconds = (now % 3_600_000L) / 1000.0;
		if (animated && element.type() == MenuElement.Type.SPLASH) {
			scale = 1f - 0.06f * Math.abs((float) Math.sin(seconds * Math.PI * 2));
		}
		if (animated && element.motion != null) {
			double pace = seconds * element.motionSpeed.get() / 100.0;
			double offset = element.motionOffset.get() / 100.0;
			float strength = element.motionStrength.floatValue() / 100f;
			float travel = 0f;
			switch (element.motion.get()) {
				case FLOAT -> travel = (float) -Math.sin(pace * 1.5 + offset * Math.PI * 2 + bounds.x() * 0.03) * 3f * strength;
				case PULSE -> scale *= Math.max(0.05f, 1f + 0.04f * strength * (float) Math.sin(pace * 2.6 + offset * Math.PI * 2));
				case SWAY -> tilt += (float) Math.sin(pace * 1.6 + offset * Math.PI * 2 + bounds.x() * 0.03) * 5f * strength;
				case SHAKE -> {
					double moment = pace + offset * Math.PI * 2 / 0.9;
					double burst = Math.max(0, Math.sin(moment * 0.9) * Math.sin(moment * 2.3)) * strength;
					dx = (float) (Math.sin(moment * 71) * 2.2 * burst);
					dy = (float) (Math.cos(moment * 63) * 1.6 * burst);
				}
				case SPIN -> tilt += (float) ((pace * 45 + offset * 360) % 360) * (element.motionReverse.enabled() ? -1f : 1f);
				case BOUNCE -> travel = (float) Math.abs(Math.sin(pace * 2.6 + offset * Math.PI)) * 7f * strength;
				default -> {
				}
			}
			if (travel != 0f) {
				double direction = Math.toRadians(element.motionDirection.get());
				dx = (float) Math.sin(direction) * travel;
				dy = (float) -Math.cos(direction) * travel;
			}
		}
		if (tilt == 0f && scale == 1f && dx == 0f && dy == 0f) {
			return;
		}
		float centerX = bounds.x() + bounds.width() / 2f;
		float centerY = bounds.y() + bounds.height() / 2f;
		g.pose().translate(centerX + dx, centerY + dy);
		if (tilt != 0f) {
			g.pose().rotate((float) Math.toRadians(tilt));
		}
		g.pose().scale(scale, scale);
		g.pose().translate(-centerX, -centerY);
	}

	private static int tone(MenuElement element, int base) {
		return element.hoverEffect() == MenuElement.MenuHover.COLOR ? Colors.lerp(base, element.hoverColor.resolve(), element.hoverProgress()) : base;
	}

	private static void hover(Gfx g, MenuElement element, Bounds bounds, long now, float alpha, boolean animated) {
		float progress = element.hoverProgress();
		if (progress <= 0f) {
			return;
		}
		float reach = progress * Math.min(0.1f, 12f / Math.max(bounds.width(), bounds.height()));
		switch (element.hoverEffect()) {
			case GROW -> scale(g, bounds, 1f + reach);
			case SHRINK -> scale(g, bounds, 1f - reach);
			case LIFT -> g.pose().translate(0f, -3f * progress);
			case SLIDE -> g.pose().translate(5f * progress, 0f);
			case TILT -> turn(g, 4f * progress, bounds.centerX(), bounds.centerY());
			case SHAKE -> {
				if (animated) {
					g.pose().translate((float) Math.sin(now % 3_600_000L * 0.06) * 1.5f * progress, 0f);
				}
			}
			case OUTLINE -> {
				int color = Colors.multiplyAlpha(element.hoverColor.resolve(), alpha * progress);
				Draw.border(g, bounds.x() - 2, bounds.y() - 2, bounds.width() + 4, bounds.height() + 4, color);
				Draw.border(g, bounds.x() - 3, bounds.y() - 3, bounds.width() + 6, bounds.height() + 6, color);
			}
			default -> {
			}
		}
	}

	private static void scale(Gfx g, Bounds bounds, float factor) {
		g.pose().translate((float) bounds.centerX(), (float) bounds.centerY());
		g.pose().scale(factor, factor);
		g.pose().translate((float) -bounds.centerX(), (float) -bounds.centerY());
	}

	private static void logo(Gfx g, Font font, MenuElement element, Bounds bounds, float alpha) {
		int tint = Colors.multiplyAlpha(tone(element, element.color.resolve()), alpha);
		float scale = element.scale.floatValue();
		switch (element.logoStyle.get()) {
			case MINECRAFT -> {
				g.pose().pushMatrix();
				g.pose().translate(bounds.x(), bounds.y());
				g.pose().scale(scale, scale);
				g.blit(LOGO, 0, 0, 0f, 0f, LOGO_WIDTH, WORDMARK_HEIGHT, LOGO_WIDTH, 64, tint);
				g.blit(EDITION, 64, 37, 0f, 0f, EDITION_WIDTH, EDITION_HEIGHT, EDITION_WIDTH, 16, tint);
				g.pose().popMatrix();
			}
			case WORDMARK -> title(g, LOGO, bounds, LOGO_WIDTH, WORDMARK_HEIGHT, 64, tint);
			case MINCERAFT -> title(g, MINCERAFT, bounds, LOGO_WIDTH, WORDMARK_HEIGHT, 64, tint);
			case EDITION -> title(g, EDITION, bounds, EDITION_WIDTH, EDITION_HEIGHT, 16, tint);
			case REALMS -> title(g, REALMS, bounds, EDITION_WIDTH, REALMS_HEIGHT, 64, tint);
			case PRETUPID -> MenuLogo.PRETUPID.draw(g, bounds, tint);
			case PRETUPID_TEXT -> MenuLogo.PRETUPID_TEXT.draw(g, bounds, tint);
			case TEXT -> {
				Component text = logoText(element);
				int dark = Colors.multiplyAlpha(Colors.darken(tone(element, element.color.resolve()), 0.62f), alpha);
				float size = TEXT_LOGO_SCALE * scale;
				for (int depth = 3; depth > 0; depth--) {
					Draw.scaled(g, font, text, bounds.x(), bounds.y() + depth * size * 0.22f, size, dark, false);
				}
				Draw.scaled(g, font, text, bounds.x(), bounds.y(), size, tint, false);
			}
			case IMAGE -> image(g, element.image.get(), bounds, Colors.multiplyAlpha(tone(element, 0xFFFFFFFF), alpha));
		}
	}

	private static void title(Gfx g, Identifier texture, Bounds bounds, int width, int height, int sheetHeight, int tint) {
		g.blit(texture, bounds.x(), bounds.y(), 0f, 0f, bounds.width(), bounds.height(), width, height, width, sheetHeight, tint);
	}

	private static void image(Gfx g, String name, Bounds bounds, int tint) {
		MenuImages.Texture texture = images().get(name, bounds.width(), bounds.height());
		if (texture == null) {
			return;
		}
		g.blit(texture.id(), bounds.x(), bounds.y(), 0f, 0f, bounds.width(), bounds.height(), texture.width(), texture.height(), texture.width(), texture.height(), tint);
	}

	public static void button(Gfx g, Font font, MenuElement element, Bounds bounds, boolean focused, boolean active, float fade, boolean animated) {
		float alpha = fade * element.opacityFactor();
		if (alpha < 0.02f) {
			return;
		}
		g.pose().pushMatrix();
		if (element.turn() != 0f) {
			turn(g, element.turn(), bounds.centerX(), bounds.centerY());
		}
		hover(g, element, bounds, System.currentTimeMillis(), alpha, animated);
		boolean bright = focused || element.hovered() && element.hoverEffect() == MenuElement.MenuHover.STANDARD;
		drawButton(g, font, element, bounds.x(), bounds.y(), bounds.width(), bounds.height(), bright, active, alpha);
		g.pose().popMatrix();
	}

	private static void drawButton(Gfx g, Font font, MenuElement element, int x, int y, int w, int h, boolean hover, boolean active, float alpha) {
		int filled = tone(element, element.fill.resolve());
		int fill = Colors.multiplyAlpha(filled, alpha);
		int raised = Colors.multiplyAlpha(Colors.brighten(filled, 0.16f), alpha);
		int color = !active ? 0xFFA0A0A0 : element.buttonStyle.get() == MenuElement.MenuButtonStyle.PLAIN ? tone(element, element.color.resolve()) : element.color.resolve();
		boolean vanilla = element.buttonStyle.get() == MenuElement.MenuButtonStyle.VANILLA;
		switch (element.buttonStyle.get()) {
			case VANILLA -> g.blitSprite(!active ? BUTTON_DISABLED : hover ? BUTTON_HOVER : BUTTON, x, y, w, h, Colors.multiplyAlpha(tone(element, 0xFFFFFFFF), alpha));
			case SLAB -> Draw.slab(g, x, y, w, h, hover ? raised : fill, false);
			case GLASS -> {
				Draw.rect(g, x, y, w, h, Colors.multiplyAlpha(fill, hover ? 0.8f : 0.5f));
				Draw.border(g, x, y, w, h, Colors.multiplyAlpha(color, hover ? alpha : alpha * 0.3f));
			}
			case OUTLINE -> {
				if (hover) {
					Draw.rect(g, x, y, w, h, Colors.multiplyAlpha(fill, 0.45f));
				}
				Draw.border(g, x, y, w, h, hover ? raised : fill);
				Draw.border(g, x + 1, y + 1, w - 2, h - 2, hover ? raised : fill);
			}
			case CLASSIC -> {
				int base = hover ? Colors.lerp(filled, 0xFF7E88BF, 0.55f) : filled;
				Draw.rect(g, x, y, w, h, Colors.withAlpha(0, Math.round(255 * alpha)));
				Draw.verticalGradient(g, x + 1, y + 1, w - 2, h - 2, Colors.multiplyAlpha(Colors.brighten(base, 0.12f), alpha), Colors.multiplyAlpha(Colors.darken(base, 0.2f), alpha));
				int light = Colors.multiplyAlpha(Colors.brighten(base, 0.45f), alpha);
				int dark = Colors.multiplyAlpha(Colors.darken(base, 0.45f), alpha);
				Draw.rect(g, x + 1, y + 1, w - 2, 1, light);
				Draw.rect(g, x + 1, y + 1, 1, h - 2, light);
				Draw.rect(g, x + 1, y + h - 3, w - 2, 2, dark);
				Draw.rect(g, x + w - 2, y + 1, 1, h - 2, dark);
			}
			case IMAGE -> {
				float light = !active ? 0.5f : hover ? 1f : 0.82f;
				int shade = Math.round(255 * light);
				image(g, element.image.get(), new Bounds(x, y, w, h), Colors.multiplyAlpha(Colors.multiply(tone(element, 0xFFFFFFFF), 0xFF000000 | shade << 16 | shade << 8 | shade), alpha));
				if (hover) {
					Draw.border(g, x, y, w, h, Colors.withAlpha(0xFFFFFF, Math.round(255 * alpha)));
				}
			}
			case PLAIN -> {
			}
		}
		boolean plain = element.buttonStyle.get() == MenuElement.MenuButtonStyle.PLAIN;
		String sprite = element.sprite.get();
		int iconSize = sprite.isEmpty() || h < 14 ? 0 : Math.min(16, h - 4);
		Component label = element.buttonLabel();
		int room = w - 8 - (iconSize > 0 ? iconSize + 4 : 0);
		Component shown = Draw.ellipsize(font, label, room);
		int labelWidth = font.width(shown);
		boolean iconOnly = iconSize > 0 && room < 12;
		int content = iconOnly ? iconSize : labelWidth + (iconSize > 0 ? iconSize + 4 : 0);
		int left = plain ? x + 4 + (hover ? 4 : 0) : x + (w - content) / 2;
		if (iconSize > 0) {
			MenuSprites.draw(g, sprite, left, y + (h - iconSize) / 2, iconSize, Colors.withAlpha(0xFFFFFF, Math.round(255 * alpha * (active ? 1f : 0.5f))));
			left += iconSize + 4;
		}
		if (!iconOnly) {
			int tone = plain && hover ? Theme.accentText() : color;
			if (vanilla || plain || element.buttonStyle.get() == MenuElement.MenuButtonStyle.IMAGE || element.buttonStyle.get() == MenuElement.MenuButtonStyle.CLASSIC) {
				Draw.textShadow(g, font, shown, left, y + (h - 8) / 2, Colors.multiplyAlpha(tone, alpha));
			} else {
				Draw.text(g, font, shown, left, y + (h - 8) / 2, Colors.multiplyAlpha(tone, alpha));
			}
		}
	}

	public static void fakeButton(Gfx g, Font font, Component label, int x, int y, int w, int h) {
		g.blitSprite(BUTTON, x, y, w, h, 0xFFFFFFFF);
		if (label != null) {
			Component shown = Draw.ellipsize(font, label, w - 6);
			Draw.textShadow(g, font, shown, x + (w - font.width(shown)) / 2, y + (h - 8) / 2, 0xFFFFFFFF);
		}
	}
}
