package net.pretupid.client.ui;

import net.pretupid.client.platform.Gfx;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.pretupid.client.util.Colors;

public final class Draw {
	private static final int TOOLTIP_WIDTH = 190;

	private Draw() {
	}

	public static void rect(Gfx g, int x, int y, int w, int h, int color) {
		if (w <= 0 || h <= 0 || Colors.alpha(color) == 0) {
			return;
		}
		g.fill(x, y, x + w, y + h, color);
	}

	public static void box(Gfx g, int x, int y, int w, int h, int color) {
		rect(g, x, y, w, h, color);
	}

	public static void border(Gfx g, int x, int y, int w, int h, int color) {
		rect(g, x, y, w, 1, color);
		rect(g, x, y + h - 1, w, 1, color);
		rect(g, x, y + 1, 1, h - 2, color);
		rect(g, x + w - 1, y + 1, 1, h - 2, color);
	}

	public static void slab(Gfx g, int x, int y, int w, int h, int color, boolean pressed) {
		rect(g, x, y, w, h, color);
		rect(g, x, pressed ? y : y + h - 2, w, 2, Colors.withAlpha(0, Colors.alpha(color) / 4));
	}

	public static void well(Gfx g, int x, int y, int w, int h) {
		rect(g, x, y, w, h, Theme.input());
		rect(g, x, y, w, 1, Colors.withAlpha(0, 90));
	}

	public static void window(Gfx g, int x, int y, int w, int h, int fill, int border) {
		rect(g, x, y, w, h, border);
		rect(g, x + 1, y + 1, w - 2, h - 2, fill);
	}

	public static void shadow(Gfx g, int x, int y, int w, int h, int offset, float strength) {
		int color = Colors.withAlpha(0, Math.clamp(Math.round(strength * 105f), 0, 255));
		rect(g, x + w, y + offset, offset, h, color);
		rect(g, x + offset, y + h, w - offset, offset, color);
	}

	public static boolean paragraph(Gfx g, Font font, Component text, int x, int y, int maxWidth, int maxLines, int lineHeight, int color) {
		String rest = text.getString();
		for (int line = 0; line < maxLines && !rest.isEmpty(); line++) {
			boolean last = line == maxLines - 1;
			String part = rest;
			if (font.width(rest) > maxWidth) {
				part = last ? ellipsize(font, rest, maxWidth) : wrapAtWord(rest, font.plainSubstrByWidth(rest, maxWidth));
				if (last) {
					text(g, font, part, x, y + line * lineHeight, color);
					return true;
				}
			}
			text(g, font, part, x, y + line * lineHeight, color);
			rest = rest.substring(part.length()).stripLeading();
		}
		return false;
	}

	public static void tooltip(Gfx g, Font font, Component text, int mouseX, int mouseY) {
		int screenWidth = Minecraft.getInstance().getWindow().getGuiScaledWidth();
		int screenHeight = Minecraft.getInstance().getWindow().getGuiScaledHeight();
		List<String> lines = wrap(font, text.getString(), Math.min(TOOLTIP_WIDTH, screenWidth - 24));
		int width = lines.stream().mapToInt(font::width).max().orElse(0) + 10;
		int height = lines.size() * 10 + 8;
		int x = mouseX + 10 + width > screenWidth - 4 ? mouseX - width - 6 : mouseX + 10;
		int y = Math.clamp(mouseY - 6, 4, Math.max(4, screenHeight - height - 4));
		x = Math.clamp(x, 4, Math.max(4, screenWidth - width - 4));
		shadow(g, x, y, width, height, 2, 1f);
		box(g, x, y, width, height, Theme.popup());
		border(g, x, y, width, height, Theme.windowBorder());
		for (int i = 0; i < lines.size(); i++) {
			text(g, font, lines.get(i), x + 5, y + 5 + i * 10, Theme.text());
		}
	}

	private static List<String> wrap(Font font, String text, int maxWidth) {
		List<String> lines = new ArrayList<>();
		for (String paragraph : text.split("\\R")) {
			String rest = paragraph;
			while (font.width(rest) > maxWidth) {
				String part = wrapAtWord(rest, font.plainSubstrByWidth(rest, maxWidth));
				lines.add(part);
				rest = rest.substring(part.length()).stripLeading();
			}
			lines.add(rest);
		}
		return lines;
	}

	private static String wrapAtWord(String text, String fitting) {
		if (fitting.isEmpty()) {
			return text.substring(0, text.offsetByCodePoints(0, 1));
		}
		if (text.charAt(fitting.length()) == ' ') {
			return fitting;
		}
		int space = fitting.lastIndexOf(' ');
		return space > 0 ? fitting.substring(0, space) : fitting;
	}

	public static void verticalGradient(Gfx g, int x, int y, int w, int h, int top, int bottom) {
		if (w > 0 && h > 0) {
			g.fillGradient(x, y, x + w, y + h, top, bottom);
		}
	}

	public static void text(Gfx g, Font font, String text, int x, int y, int color) {
		if (Colors.alpha(color) > 3) {
			g.text(font, text, x, y, color, false);
		}
	}

	public static void text(Gfx g, Font font, Component text, int x, int y, int color) {
		if (Colors.alpha(color) > 3) {
			g.text(font, text, x, y, color, false);
		}
	}

	public static void textShadow(Gfx g, Font font, Component text, int x, int y, int color) {
		if (Colors.alpha(color) > 3) {
			g.text(font, text, x, y, color, true);
		}
	}

	public static void text(Gfx g, Font font, FormattedCharSequence text, int x, int y, int color, boolean shadow) {
		if (Colors.alpha(color) > 3) {
			g.text(font, text, x, y, color, shadow);
		}
	}

	public static void centered(Gfx g, Font font, Component text, int centerX, int y, int color) {
		text(g, font, text, centerX - font.width(text) / 2, y, color);
	}

	public static void scaled(Gfx g, Font font, Component text, float x, float y, float scale, int color, boolean shadow) {
		if (Colors.alpha(color) <= 3) {
			return;
		}
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(scale, scale);
		g.text(font, text, 0, 0, color, shadow);
		g.pose().popMatrix();
	}

	public static String ellipsize(Font font, String text, int maxWidth) {
		if (font.width(text) <= maxWidth) {
			return text;
		}
		String ellipsis = "...";
		int available = maxWidth - font.width(ellipsis);
		if (available <= 0) {
			return "";
		}
		return font.plainSubstrByWidth(text, available) + ellipsis;
	}

	public static Component ellipsize(Font font, Component text, int maxWidth) {
		if (font.width(text) <= maxWidth) {
			return text;
		}
		return Component.literal(ellipsize(font, text.getString(), maxWidth)).withStyle(text.getStyle());
	}

	public static void trash(Gfx g, int x, int y, int color) {
		rect(g, x + 2, y, 3, 1, color);
		rect(g, x, y + 1, 7, 1, color);
		rect(g, x + 1, y + 3, 5, 1, color);
		rect(g, x + 1, y + 3, 1, 5, color);
		rect(g, x + 5, y + 3, 1, 5, color);
		rect(g, x + 1, y + 7, 5, 1, color);
		rect(g, x + 3, y + 4, 1, 3, color);
	}
}
