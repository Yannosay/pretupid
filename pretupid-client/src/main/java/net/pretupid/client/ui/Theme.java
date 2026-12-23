package net.pretupid.client.ui;

import net.pretupid.client.PretupidClient;
import net.pretupid.client.util.Colors;

public final class Theme {
	public static final int DEFAULT_ACCENT = 0xFF9399F5;
	private static final int INK = 0xFF15122B;
	private static final float LIGHT_ACCENT = 0.3f;

	private Theme() {
	}

	private static MenuTheme current() {
		PretupidClient client = PretupidClient.getOrNull();
		return client == null ? MenuTheme.AMETHYST : client.settings().menuTheme.get();
	}

	public static int backdropTop() {
		return Colors.withAlpha(current().window, 0x80);
	}

	public static int backdropBottom() {
		return Colors.withAlpha(current().well, 0xD0);
	}

	public static int window() {
		return current().window;
	}

	public static int windowBorder() {
		return current().surfaceActive;
	}

	public static int panel() {
		return current().panel;
	}

	public static int popup() {
		return current().panel;
	}

	public static int surface() {
		return current().surface;
	}

	public static int surfaceHover() {
		return current().surfaceHover;
	}

	public static int surfaceActive() {
		return current().surfaceActive;
	}

	public static int surfaceBorder() {
		return current().well;
	}

	public static int input() {
		return current().well;
	}

	public static int divider() {
		return current().surface;
	}

	public static int text() {
		return current().text;
	}

	public static int textMuted() {
		return current().textMuted;
	}

	public static int textDim() {
		return current().textDim;
	}

	public static int success() {
		return 0xFF45C46B;
	}

	public static int warning() {
		return 0xFFEEB83F;
	}

	public static int danger() {
		return 0xFFFF8078;
	}

	public static int dangerSurface() {
		return 0xFF8C3A46;
	}

	public static int accent() {
		PretupidClient client = PretupidClient.getOrNull();
		return client == null ? DEFAULT_ACCENT : Colors.withAlpha(client.settings().accent.resolve(), 255);
	}

	public static int accent(int alpha) {
		return Colors.withAlpha(accent(), alpha);
	}

	public static int accentText() {
		return Colors.brighten(accent(), 0.35f);
	}

	public static int onAccent() {
		return Colors.luminance(accent()) > LIGHT_ACCENT ? INK : 0xFFFFFFFF;
	}
}
