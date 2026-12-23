package net.pretupid.client.module.hud;

import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.world.entity.LivingEntity;
import net.pretupid.client.PretupidClient;
import net.pretupid.client.hud.HudModule;
import net.pretupid.client.hud.HudPosition;
import net.pretupid.client.platform.Gfx;
import net.pretupid.client.setting.ColorSetting;
import net.pretupid.client.setting.NumberSetting;
import net.pretupid.client.ui.Theme;
import net.pretupid.client.util.Colors;

public final class TargetHud extends HudModule {
	private static final int WIDTH = 110;
	private static final int HEIGHT = 24;

	private final NumberSetting duration = add(new NumberSetting("duration", 5, 1, 15, 1, " s"));
	private final ColorSetting textColor = shared(new ColorSetting("value_color", 0xFFFFFFFF));

	public TargetHud() {
		super("target", "diamond_sword", false, new HudPosition(HudPosition.Anchor.CENTER, 0, HudPosition.Anchor.CENTER, 40));
	}

	private LivingEntity target(Minecraft minecraft) {
		return PretupidClient.get().combat().target(minecraft, Math.round(duration.floatValue() * 1000f));
	}

	@Override
	public boolean visible(Minecraft minecraft) {
		return super.visible(minecraft) && target(minecraft) != null;
	}

	@Override
	public int width(Font font, Minecraft minecraft, boolean preview) {
		return WIDTH + padding() * 2;
	}

	@Override
	public int height(Font font, Minecraft minecraft, boolean preview) {
		return HEIGHT + padding() * 2;
	}

	@Override
	public void render(Gfx graphics, Font font, Minecraft minecraft, boolean preview) {
		LivingEntity target = target(minecraft);
		if (target == null && !preview) {
			return;
		}
		drawBackground(graphics, width(font, minecraft, preview), height(font, minecraft, preview));
		float health = target == null ? 14f : target.getHealth() + target.getAbsorptionAmount();
		float maximum = target == null ? 20f : Math.max(1f, target.getMaxHealth());
		float ratio = Math.clamp(health / maximum, 0f, 1f);
		String value = String.format(Locale.ROOT, "%.1f ❤", health / 2f);
		String name = target == null ? "Steve" : target.getName().getString();
		int x = padding();
		int y = padding();
		boolean shadow = textShadow.enabled();
		int valueWidth = font.width(value);
		graphics.text(font, font.plainSubstrByWidth(name, WIDTH - valueWidth - 6), x, y + 2, textColor.resolve(), shadow);
		graphics.text(font, value, x + WIDTH - valueWidth, y + 2, textColor.resolve(), shadow);
		int bar = ratio > 0.5f ? Colors.lerp(Theme.warning(), Theme.success(), (ratio - 0.5f) * 2f) : Colors.lerp(Theme.danger(), Theme.warning(), ratio * 2f);
		graphics.fill(x, y + 15, x + WIDTH, y + 20, 0x80000000);
		graphics.fill(x, y + 15, x + Math.round(WIDTH * ratio), y + 20, bar);
	}
}
