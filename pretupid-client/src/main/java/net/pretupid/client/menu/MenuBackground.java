package net.pretupid.client.menu;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.pretupid.client.setting.BooleanSetting;
import net.pretupid.client.setting.ColorSetting;
import net.pretupid.client.setting.EnumSetting;
import net.pretupid.client.setting.NumberSetting;
import net.pretupid.client.setting.Setting;
import net.pretupid.client.setting.TextSetting;

public final class MenuBackground {
	public enum MenuBackdrop {
		PANORAMA,
		COLOR,
		BLOCK,
		IMAGE
	}

	private final List<Setting<?>> settings = new ArrayList<>();
	private final List<Setting<?>> view = Collections.unmodifiableList(settings);

	public final EnumSetting<MenuBackdrop> backdrop = add(new EnumSetting<>("backdrop", MenuBackdrop.PANORAMA));
	public final ColorSetting top = add(new ColorSetting("top", 0xFF211F2E));
	public final ColorSetting bottom = add(new ColorSetting("bottom", 0xFF15131E));
	public final TextSetting block = add(new TextSetting("block", "block/dirt", 80));
	public final TextSetting image = add(new TextSetting("background_image", "", 80));
	public final ColorSetting tint = add(new ColorSetting("tint", 0x00000000, true));
	public final NumberSetting vignette = add(new NumberSetting("vignette", 0, 0, 100, 1, "%"));
	public final BooleanSetting flicker = add(new BooleanSetting("flicker", false));
	public final EnumSetting<MenuEffect> effect = add(new EnumSetting<>("effect", MenuEffect.NONE));
	public final ColorSetting effectColor = add(new ColorSetting("effect_color", 0xFFFFFFFF));
	public final NumberSetting effectAmount = add(new NumberSetting("effect_amount", 40, 5, 160, 1));

	public MenuBackground() {
		top.visibleWhen(() -> backdrop.get() == MenuBackdrop.COLOR);
		bottom.visibleWhen(() -> backdrop.get() == MenuBackdrop.COLOR);
		block.visibleWhen(() -> backdrop.get() == MenuBackdrop.BLOCK);
		image.visibleWhen(() -> backdrop.get() == MenuBackdrop.IMAGE);
		effectColor.visibleWhen(() -> effect.get() != MenuEffect.NONE);
		effectAmount.visibleWhen(() -> effect.get() != MenuEffect.NONE);
	}

	private <S extends Setting<?>> S add(S setting) {
		setting.bindTranslation("pretupid.menu_setting");
		settings.add(setting);
		return setting;
	}

	public List<Setting<?>> settings() {
		return view;
	}

	public JsonObject toJson() {
		JsonObject object = new JsonObject();
		for (Setting<?> setting : settings) {
			if (!setting.isDefault()) {
				object.add(setting.id(), setting.toJson());
			}
		}
		return object;
	}

	public void fromJson(JsonElement element) {
		JsonObject object = element != null && element.isJsonObject() ? element.getAsJsonObject() : new JsonObject();
		for (Setting<?> setting : settings) {
			setting.reset();
			JsonElement value = object.get(setting.id());
			if (value != null) {
				setting.fromJson(value);
			}
		}
	}
}
