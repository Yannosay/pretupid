package net.pretupid.client.module.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.pretupid.client.hud.HudPosition;
import net.pretupid.client.hud.TextHudModule;
import net.pretupid.client.setting.BooleanSetting;

public final class ExperienceHud extends TextHudModule {
	private final BooleanSetting showRemaining = add(new BooleanSetting("show_remaining", true));

	public ExperienceHud() {
		super("experience", "experience_bottle", false, new HudPosition(HudPosition.Anchor.END, 4, HudPosition.Anchor.START, 56));
	}

	@Override
	protected String value(Minecraft minecraft, boolean preview) {
		LocalPlayer player = minecraft.player;
		int level = player == null ? 30 : player.experienceLevel;
		if (!showRemaining.enabled()) {
			return Integer.toString(level);
		}
		int remaining = player == null ? 45 : (int) Math.ceil(player.getXpNeededForNextLevel() * (1f - player.experienceProgress));
		return level + " (-" + remaining + ")";
	}
}
