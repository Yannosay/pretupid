package net.pretupid.client.menu;

import net.pretupid.client.platform.Gfx;
import net.pretupid.client.ui.Draw;
import net.pretupid.client.util.Colors;

public enum MenuEffect {
	NONE,
	FIREFLIES,
	SNOW,
	RAIN,
	EMBERS,
	HEARTS,
	PETALS,
	STARS,
	BUBBLES,
	FOG;

	private static final int[] HEART = {0b01010, 0b11111, 0b11111, 0b01110, 0b00100};
	private static final long CYCLE_MS = 3_600_000L;

	public void draw(Gfx g, int width, int height, int color, int amount, long now, float fade) {
		if (this == NONE || width <= 0 || height <= 0) {
			return;
		}
		double seconds = (now % CYCLE_MS) / 1000.0;
		if (this == FOG) {
			drawFog(g, width, height, color, amount, seconds, fade);
			return;
		}
		for (int i = 0; i < amount; i++) {
			drawParticle(g, i, width, height, color, seconds, fade);
		}
	}

	private static float noise(int index, int salt) {
		long value = index * 2654435761L + salt * 40503L;
		value ^= value >>> 13;
		value *= 1274126177L;
		value ^= value >>> 16;
		return (value & 0xFFFF) / 65535f;
	}

	private static float fraction(double value) {
		return (float) (value - Math.floor(value));
	}

	private static float edges(float life) {
		return Math.min(1f, Math.min(life * 6f, (1f - life) * 6f));
	}

	private void drawParticle(Gfx g, int i, int width, int height, int color, double seconds, float fade) {
		float depth = 0.35f + 0.65f * noise(i, 1);
		float start = noise(i, 2);
		float column = noise(i, 3);
		float phase = noise(i, 4) * 6.283f;
		switch (this) {
			case SNOW -> {
				float life = fraction(start + seconds * (12 + 22 * depth) / height);
				float x = column * width + (float) Math.sin(seconds * 0.8 + phase) * 9f * depth;
				int size = depth > 0.75f ? 2 : 1;
				dot(g, x, life * (height + 8) - 4, size, size, color, (0.35f + 0.6f * depth) * fade);
			}
			case RAIN -> {
				float life = fraction(start + seconds * (320 + 240 * depth) / height);
				float y = life * (height + 24) - 12;
				dot(g, column * (width + 40) - y * 0.08f, y, 1, Math.round(5 + 8 * depth), color, (0.14f + 0.3f * depth) * fade);
			}
			case EMBERS -> {
				float life = fraction(start + seconds * (16 + 34 * depth) / height);
				float x = column * width + (float) Math.sin(seconds * 1.7 + phase) * 12f * depth;
				float glow = 0.55f + 0.45f * (float) Math.sin(seconds * 9 + phase * 3);
				int size = depth > 0.7f ? 2 : 1;
				dot(g, x, height - life * height * 0.9f, size, size, Colors.lerp(color, 0xFFFFE08A, 1f - life), glow * (1f - life) * edges(life) * fade);
			}
			case FIREFLIES -> {
				float life = fraction(start + seconds * (4 + 8 * depth) / height);
				float x = column * width + (float) Math.sin(seconds * 0.47 + phase) * 8f;
				float glow = 0.55f + 0.45f * (float) Math.sin(seconds * 1.9 + phase);
				int size = depth > 0.8f ? 2 : 1;
				dot(g, x, height * (1.05f - life * 1.1f), size, size, color, glow * (0.25f + 0.4f * depth) * edges(life) * fade);
			}
			case STARS -> {
				float glow = 0.35f + 0.65f * (float) Math.pow(0.5 + 0.5 * Math.sin(seconds * (0.6 + depth) + phase), 3);
				int size = depth > 0.9f ? 2 : 1;
				dot(g, column * width, start * height * 0.85f, size, size, color, glow * depth * fade);
			}
			case BUBBLES -> {
				float life = fraction(start + seconds * (14 + 26 * depth) / height);
				int size = Math.round(3 + 4 * depth);
				int x = Math.round(column * width + (float) Math.sin(seconds * 1.4 + phase) * 7f);
				int y = Math.round(height - life * (height + 12));
				int tint = Colors.withAlpha(color, Math.round(255 * 0.5f * edges(life) * fade));
				Draw.rect(g, x + 1, y, size - 2, 1, tint);
				Draw.rect(g, x + 1, y + size - 1, size - 2, 1, tint);
				Draw.rect(g, x, y + 1, 1, size - 2, tint);
				Draw.rect(g, x + size - 1, y + 1, 1, size - 2, tint);
				Draw.rect(g, x + 1, y + 1, 1, 1, tint);
			}
			case PETALS -> {
				float life = fraction(start + seconds * (13 + 16 * depth) / height);
				float x = fraction(column + seconds * 0.012 * depth) * (width + 20) - 10 + (float) Math.sin(seconds * 1.1 + phase) * 14f;
				float turn = (float) Math.sin(seconds * 2.2 + phase);
				int size = depth > 0.6f ? 3 : 2;
				dot(g, x, life * (height + 10) - 5, Math.max(1, Math.round(size * Math.abs(turn))), size, Colors.lerp(color, 0xFFFFFFFF, 0.25f + 0.25f * turn), (0.45f + 0.45f * depth) * fade);
			}
			case HEARTS -> {
				float life = fraction(start + seconds * (12 + 18 * depth) / height);
				int x = Math.round(column * width + (float) Math.sin(seconds + phase) * 8f);
				int y = Math.round(height - life * (height + 14));
				int pixel = depth > 0.75f ? 2 : 1;
				int tint = Colors.withAlpha(color, Math.round(255 * (0.3f + 0.55f * depth) * edges(life) * fade));
				for (int row = 0; row < HEART.length; row++) {
					for (int bit = 0; bit < 5; bit++) {
						if ((HEART[row] >> bit & 1) == 1) {
							Draw.rect(g, x + bit * pixel, y + row * pixel, pixel, pixel, tint);
						}
					}
				}
			}
			default -> {
			}
		}
	}

	private static void dot(Gfx g, float x, float y, int w, int h, int color, float alpha) {
		Draw.rect(g, Math.round(x), Math.round(y), w, h, Colors.withAlpha(color, Math.clamp(Math.round(255 * alpha), 0, 255)));
	}

	private static void drawFog(Gfx g, int width, int height, int color, int amount, double seconds, float fade) {
		int bands = 14;
		int bandHeight = Math.max(4, height / 2 / bands);
		for (int band = 0; band < bands; band++) {
			float rise = band / (float) bands;
			int y = height - (band + 1) * bandHeight;
			for (int layer = 0; layer < 3; layer++) {
				float drift = (float) Math.sin(seconds * (0.11 + layer * 0.05) + band * 0.55 + layer * 2.1);
				int span = Math.round(width * (0.55f + 0.2f * layer));
				int x = Math.round((width - span) / 2f + drift * width * 0.24f);
				int alpha = Math.round(amount * 0.42f * (1f - rise) * fade);
				Draw.rect(g, x, y, span, bandHeight, Colors.withAlpha(color, Math.clamp(alpha, 0, 90)));
			}
		}
	}
}
