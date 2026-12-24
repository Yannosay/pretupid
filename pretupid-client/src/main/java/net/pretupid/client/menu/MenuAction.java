package net.pretupid.client.menu;

import java.util.Locale;
import net.minecraft.network.chat.Component;

public enum MenuAction {
	NONE(null),
	SINGLEPLAYER("menu.singleplayer"),
	MULTIPLAYER("menu.multiplayer"),
	REALMS("menu.online"),
	OPTIONS("menu.options"),
	QUIT("menu.quit"),
	MODS("modmenu.title"),
	REJOIN(null),
	SERVER(null),
	WORLD(null),
	LAST_WORLD(null),
	LINK(null),
	PRETUPID(null),
	COSMETICS(null),
	SKINS(null),
	FRIENDS(null),
	NEWS(null),
	EDITOR(null),
	SCREENSHOTS(null),
	GAME_FOLDER(null),
	VIDEO(null),
	SOUNDS(null),
	CONTROLS(null),
	LANGUAGE(null),
	ACCESSIBILITY(null),
	MODULES(null),
	HUD(null),
	MUSIC(null);

	private final String vanillaKey;

	MenuAction(String vanillaKey) {
		this.vanillaKey = vanillaKey;
	}

	public String vanillaKey() {
		return vanillaKey;
	}

	public boolean needsTarget() {
		return this == SERVER || this == WORLD || this == LINK;
	}

	public Component label() {
		return vanillaKey != null && this != MODS
			? Component.translatable(vanillaKey)
			: Component.translatable("pretupid.enum.menuaction." + name().toLowerCase(Locale.ROOT));
	}
}
