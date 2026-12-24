package net.pretupid.client.ui;

import net.pretupid.client.platform.Gfx;

public enum MenuTheme {
	AMETHYST(0x211F2E, 0x2B283B, 0x38344D, 0x453F5F, 0x5B5478, 0x15131E, 0xF4F2FB, 0xBDB7D2, 0x958DB0),
	DEEPSLATE(0x1C1E23, 0x26292F, 0x32363E, 0x3E434D, 0x565D6B, 0x121417, 0xF0F1F4, 0xB4B9C4, 0x8B919D),
	OBSIDIAN(0x110E17, 0x1A1622, 0x272033, 0x33293F, 0x4C4160, 0x09070C, 0xF0EDF6, 0xB5ACCB, 0x8B819F),
	BLACK(0x000000, 0x101012, 0x1F1F22, 0x2B2B30, 0x45454C, 0x08080A, 0xF2F2F4, 0xB0B0B8, 0x85858E),
	NETHER(0x211315, 0x2E1B1E, 0x41272B, 0x523237, 0x6F474D, 0x150B0D, 0xF9EFEE, 0xCDB0B1, 0xA1837F),
	WARPED(0x0F1F1D, 0x172B28, 0x223C38, 0x2D4C47, 0x44695F, 0x091412, 0xECF7F3, 0xA9C4BD, 0x7C9C94);

	private static final int OPAQUE = 0xFF000000;

	final int window;
	final int panel;
	final int surface;
	final int surfaceHover;
	final int surfaceActive;
	final int well;
	final int text;
	final int textMuted;
	final int textDim;

	MenuTheme(int window, int panel, int surface, int surfaceHover, int surfaceActive, int well, int text, int textMuted, int textDim) {
		this.window = OPAQUE | window;
		this.panel = OPAQUE | panel;
		this.surface = OPAQUE | surface;
		this.surfaceHover = OPAQUE | surfaceHover;
		this.surfaceActive = OPAQUE | surfaceActive;
		this.well = OPAQUE | well;
		this.text = OPAQUE | text;
		this.textMuted = OPAQUE | textMuted;
		this.textDim = OPAQUE | textDim;
	}

	public int textColor() {
		return text;
	}

	public void preview(Gfx g, int x, int y, int w, int h) {
		Draw.rect(g, x, y, w, h, window);
		Draw.rect(g, x + w - 34, y + 7, 26, 5, surfaceActive);
		Draw.rect(g, x + w - 34, y + 15, 26, 5, surfaceHover);
		Draw.rect(g, x + w - 34, y + 23, 26, 5, well);
	}
}
