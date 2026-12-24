package net.pretupid.client.module.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.pretupid.client.hud.HudPosition;
import net.pretupid.client.hud.TextHudModule;

public final class PlayersHud extends TextHudModule {
	public PlayersHud() {
		super("players", "name_tag", false, new HudPosition(HudPosition.Anchor.START, 4, HudPosition.Anchor.END, 94));
	}

	@Override
	protected String value(Minecraft minecraft, boolean preview) {
		if (minecraft.getConnection() == null) {
			return I18n.get("pretupid.hud.players", 12);
		}
		return I18n.get("pretupid.hud.players", minecraft.getConnection().getOnlinePlayers().size());
	}
}
