package net.pretupid.client.module.hud;

import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.pretupid.client.PretupidClient;
import net.pretupid.client.hud.HudPosition;
import net.pretupid.client.hud.TextHudModule;
import net.pretupid.client.setting.BooleanSetting;
import net.pretupid.client.ui.Theme;

public final class TpsHud extends TextHudModule {
	private final BooleanSetting dynamicColor = add(new BooleanSetting("dynamic_color", true));

	public TpsHud() {
		super("tps", "repeater", false, new HudPosition(HudPosition.Anchor.END, 4, HudPosition.Anchor.START, 40));
	}

	@Override
	protected String value(Minecraft minecraft, boolean preview) {
		float tps = PretupidClient.get().tickRate().current();
		if (tps < 0f) {
			return preview ? "20.0" : "...";
		}
		return String.format(Locale.ROOT, "%.1f", tps);
	}

	@Override
	protected int valueColor(Minecraft minecraft, boolean preview) {
		float tps = PretupidClient.get().tickRate().current();
		if (!dynamicColor.enabled() || tps < 0f) {
			return super.valueColor(minecraft, preview);
		}
		return tps >= 18f ? Theme.success() : tps >= 13f ? Theme.warning() : Theme.danger();
	}
}
