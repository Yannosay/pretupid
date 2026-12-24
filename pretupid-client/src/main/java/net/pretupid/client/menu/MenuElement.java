package net.pretupid.client.menu;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.pretupid.client.hud.HudPosition;
import net.pretupid.client.setting.BooleanSetting;
import net.pretupid.client.setting.ColorSetting;
import net.pretupid.client.setting.EnumSetting;
import net.pretupid.client.setting.NumberSetting;
import net.pretupid.client.setting.Setting;
import net.pretupid.client.setting.TextSetting;

public final class MenuElement {
	public enum Type {
		LOGO(Sizing.SCALE, false),
		SPLASH(Sizing.SCALE, false),
		BUTTON(Sizing.FREE, false),
		ICONS(Sizing.FIXED, true),
		ACCOUNT(Sizing.WIDTH, true),
		NEWS(Sizing.WIDTH, true),
		VERSION(Sizing.SCALE, false),
		TEXT(Sizing.SCALE, false),
		IMAGE(Sizing.FREE, false),
		SPRITE(Sizing.SCALE, false),
		BOX(Sizing.FREE, false);

		private final Sizing sizing;
		private final boolean unique;

		Type(Sizing sizing, boolean unique) {
			this.sizing = sizing;
			this.unique = unique;
		}

		public Sizing sizing() {
			return sizing;
		}

		public boolean unique() {
			return unique;
		}

		public boolean clickable() {
			return turns();
		}

		public boolean turns() {
			return this != ICONS && this != ACCOUNT && this != NEWS;
		}

		public Component label() {
			return Component.translatable("pretupid.menu_element." + name().toLowerCase(Locale.ROOT));
		}
	}

	public enum Sizing {
		FREE,
		WIDTH,
		SCALE,
		FIXED
	}

	public enum MenuLogoStyle {
		MINECRAFT,
		WORDMARK,
		EDITION,
		MINCERAFT,
		REALMS,
		PRETUPID,
		PRETUPID_TEXT,
		TEXT,
		IMAGE
	}

	public enum MenuButtonStyle {
		VANILLA,
		SLAB,
		GLASS,
		OUTLINE,
		CLASSIC,
		PLAIN,
		IMAGE
	}

	public enum MenuMotion {
		NONE,
		FLOAT,
		PULSE,
		SWAY,
		SHAKE,
		SPIN,
		BOUNCE
	}

	public enum MenuHover {
		STANDARD,
		NONE,
		GROW,
		SHRINK,
		LIFT,
		SLIDE,
		TILT,
		SHAKE,
		OUTLINE,
		COLOR
	}

	public static final int MIN_SIZE = 8;
	public static final int MAX_WIDTH = 2560;
	public static final int MAX_HEIGHT = 1440;
	private static final double SIZE_CURVE = 2.5;
	private static final float HOVER_MS = 120f;

	private final Type type;
	private final HudPosition position = new HudPosition(HudPosition.Anchor.CENTER, 0, HudPosition.Anchor.CENTER, 0);
	private final List<Setting<?>> settings = new ArrayList<>();
	private final List<Setting<?>> view = Collections.unmodifiableList(settings);

	public final EnumSetting<MenuAction> action;
	public final TextSetting target;
	public final EnumSetting<MenuLogoStyle> logoStyle;
	public final TextSetting text;
	public final TextSetting sprite;
	public final TextSetting image;
	public final EnumSetting<MenuButtonStyle> buttonStyle;
	public final ColorSetting fill;
	public final ColorSetting color;
	public final BooleanSetting shadow;
	public final BooleanSetting bold;
	public final BooleanSetting vertical;
	public final NumberSetting tilt;
	public final NumberSetting width;
	public final NumberSetting height;
	public final NumberSetting scale;
	public final NumberSetting stretchX;
	public final NumberSetting stretchY;
	public final NumberSetting opacity;
	public final EnumSetting<MenuMotion> motion;
	public final NumberSetting motionSpeed;
	public final NumberSetting motionStrength;
	public final NumberSetting motionOffset;
	public final NumberSetting motionDirection;
	public final BooleanSetting motionReverse;
	public final EnumSetting<MenuHover> hover;
	public final ColorSetting hoverColor;
	public final BooleanSetting locked;
	public final TextSetting group;
	private boolean hovered;
	private float hoverProgress;
	private long hoverAt;

	public MenuElement(Type type) {
		this.type = type;
		boolean button = type == Type.BUTTON;
		boolean logo = type == Type.LOGO;
		action = type.clickable() ? new EnumSetting<>("action", button ? MenuAction.SINGLEPLAYER : MenuAction.NONE) : null;
		target = type.clickable() ? new TextSetting("target", "", 253) : null;
		hover = type.clickable() ? new EnumSetting<>("hover", MenuHover.STANDARD) : null;
		hoverColor = type.clickable() ? new ColorSetting("hover_color", 0xFF9499F6, true) : null;
		if (button) {
			add(action);
			add(target);
		}
		logoStyle = logo ? add(new EnumSetting<>("logo_style", MenuLogoStyle.MINECRAFT)) : null;
		text = button || logo || type == Type.SPLASH || type == Type.TEXT
			? add(new TextSetting("text", type == Type.TEXT ? "Text" : "", 80)) : null;
		sprite = button || type == Type.SPRITE ? add(new TextSetting("sprite", button ? "" : "item/diamond", 80)) : null;
		buttonStyle = button ? add(new EnumSetting<>("button_style", MenuButtonStyle.VANILLA)) : null;
		image = button || logo || type == Type.IMAGE ? add(new TextSetting("image", "", 80)) : null;
		fill = button || type == Type.BOX ? add(new ColorSetting("fill", button ? 0xFF38344D : 0x90000000, true)) : null;
		color = button || logo || type == Type.TEXT || type == Type.VERSION || type == Type.SPLASH || type == Type.BOX
			? add(new ColorSetting("color", type == Type.SPLASH ? 0xFFFFFF00 : type == Type.BOX ? 0x30FFFFFF : 0xFFFFFFFF, true)) : null;
		shadow = type == Type.TEXT ? add(new BooleanSetting("shadow", true)) : null;
		bold = type == Type.TEXT ? add(new BooleanSetting("bold", false)) : null;
		vertical = type == Type.ICONS ? add(new BooleanSetting("vertical", false)) : null;
		tilt = type.turns() ? add(new NumberSetting("tilt", type == Type.SPLASH ? -20 : 0, -180, 180, 1, "°")) : null;
		boolean freeWidth = type.sizing() == Sizing.FREE || type.sizing() == Sizing.WIDTH;
		width = freeWidth ? add(new NumberSetting("width", defaultWidth(type), type == Type.ACCOUNT || type == Type.NEWS ? 90 : MIN_SIZE, MAX_WIDTH, 1).curved(SIZE_CURVE)) : null;
		height = type.sizing() == Sizing.FREE ? add(new NumberSetting("height", type == Type.BUTTON ? 20 : 80, MIN_SIZE, MAX_HEIGHT, 1).curved(SIZE_CURVE)) : null;
		scale = type.sizing() == Sizing.SCALE ? add(new NumberSetting("scale", type == Type.SPRITE ? 2 : 1, 0.25, 48, 0.01, "x").curved(SIZE_CURVE)) : null;
		stretchX = type.sizing() == Sizing.SCALE ? add(new NumberSetting("stretch_x", 100, 10, 1000, 1, "%").curved(SIZE_CURVE)) : null;
		stretchY = type.sizing() == Sizing.SCALE ? add(new NumberSetting("stretch_y", 100, 10, 1000, 1, "%").curved(SIZE_CURVE)) : null;
		opacity = type == Type.ICONS ? null : add(new NumberSetting("opacity", 100, 5, 100, 1, "%"));
		motion = button || type == Type.ICONS || type == Type.ACCOUNT || type == Type.NEWS || type == Type.VERSION
			? null : add(new EnumSetting<>("motion", MenuMotion.NONE));
		motionSpeed = motion == null ? null : add(new NumberSetting("motion_speed", 100, 10, 500, 1, "%"));
		motionStrength = motion == null ? null : add(new NumberSetting("motion_strength", 100, 10, 1000, 1, "%").curved(SIZE_CURVE));
		motionDirection = motion == null ? null : add(new NumberSetting("motion_direction", 0, -180, 180, 1, "°"));
		motionReverse = motion == null ? null : add(new BooleanSetting("motion_reverse", false));
		motionOffset = motion == null ? null : add(new NumberSetting("motion_offset", 0, 0, 100, 1, "%"));
		if (type.clickable()) {
			if (!button) {
				add(action);
				add(target);
			}
			add(hover);
			add(hoverColor);
		}
		locked = add(new BooleanSetting("locked", false));
		group = add(new TextSetting("group", "", 12));
		bindVisibility();
	}

	private static int defaultWidth(Type type) {
		return switch (type) {
			case BUTTON -> 200;
			case ACCOUNT, NEWS -> 150;
			default -> 120;
		};
	}

	private void bindVisibility() {
		group.visibleWhen(() -> false);
		if (motion != null) {
			motionSpeed.visibleWhen(() -> motion.get() != MenuMotion.NONE);
			motionOffset.visibleWhen(() -> motion.get() != MenuMotion.NONE);
			motionStrength.visibleWhen(() -> motion.get() != MenuMotion.NONE && motion.get() != MenuMotion.SPIN);
			motionDirection.visibleWhen(() -> motion.get() == MenuMotion.FLOAT || motion.get() == MenuMotion.BOUNCE);
			motionReverse.visibleWhen(() -> motion.get() == MenuMotion.SPIN);
		}
		if (type.clickable()) {
			target.visibleWhen(() -> action.get().needsTarget());
			hoverColor.visibleWhen(() -> hover.get() == MenuHover.OUTLINE || hover.get() == MenuHover.COLOR);
		}
		if (type == Type.BUTTON) {
			fill.visibleWhen(() -> buttonStyle.get() != MenuButtonStyle.VANILLA && buttonStyle.get() != MenuButtonStyle.PLAIN
				&& buttonStyle.get() != MenuButtonStyle.IMAGE);
			image.visibleWhen(() -> buttonStyle.get() == MenuButtonStyle.IMAGE);
		}
		if (type == Type.LOGO) {
			text.visibleWhen(() -> logoStyle.get() == MenuLogoStyle.TEXT);
			color.visibleWhen(() -> logoStyle.get() != MenuLogoStyle.IMAGE);
			image.visibleWhen(() -> logoStyle.get() == MenuLogoStyle.IMAGE);
		}
	}

	private <S extends Setting<?>> S add(S setting) {
		setting.bindTranslation("pretupid.menu_setting");
		settings.add(setting);
		return setting;
	}

	public Type type() {
		return type;
	}

	public HudPosition position() {
		return position;
	}

	public List<Setting<?>> settings() {
		return view;
	}

	public boolean opensEditor() {
		return type == Type.BUTTON && action.get() == MenuAction.EDITOR;
	}

	public float turn() {
		return tilt == null ? 0f : tilt.floatValue();
	}

	public float opacityFactor() {
		return opacity == null ? 1f : opacity.floatValue() / 100f;
	}

	public Component label() {
		if (type == Type.BUTTON) {
			return buttonLabel();
		}
		return type.label();
	}

	public Component buttonLabel() {
		String custom = text.get().strip();
		if (custom.isEmpty()) {
			return action.get() == MenuAction.NONE ? Component.empty() : action.get().label();
		}
		return Component.literal(MenuText.fill(custom));
	}

	public boolean clickable() {
		return type == Type.BUTTON || action != null && action.get() != MenuAction.NONE;
	}

	public void updateHover(boolean over, boolean animated) {
		long now = System.currentTimeMillis();
		float step = (now - hoverAt) / HOVER_MS;
		hovered = over;
		hoverProgress = animated ? Math.clamp(hoverProgress + (over ? step : -step), 0f, 1f) : over ? 1f : 0f;
		hoverAt = now;
	}

	public boolean hovered() {
		return hovered;
	}

	public float hoverProgress() {
		return hoverProgress * hoverProgress * (3f - 2f * hoverProgress);
	}

	public MenuHover hoverEffect() {
		if (hover == null) {
			return MenuHover.NONE;
		}
		return hover.get() == MenuHover.STANDARD && type != Type.BUTTON ? clickable() ? MenuHover.GROW : MenuHover.NONE : hover.get();
	}

	public JsonObject toJson() {
		JsonObject object = new JsonObject();
		object.addProperty("type", type.name());
		object.add("position", position.toJson());
		for (Setting<?> setting : settings) {
			if (!setting.isDefault()) {
				object.add(setting.id(), setting.toJson());
			}
		}
		return object;
	}

	public static MenuElement fromJson(JsonElement element) {
		if (element == null || !element.isJsonObject()) {
			return null;
		}
		JsonObject object = element.getAsJsonObject();
		if (!object.has("type") || !object.get("type").isJsonPrimitive()) {
			return null;
		}
		String name = object.get("type").getAsString();
		for (Type type : Type.values()) {
			if (type.name().equalsIgnoreCase(name)) {
				MenuElement result = new MenuElement(type);
				result.position.fromJson(object.get("position"));
				for (Setting<?> setting : result.settings) {
					JsonElement value = object.get(setting.id());
					if (value != null) {
						setting.fromJson(value);
					}
				}
				return result;
			}
		}
		return null;
	}

	public MenuElement copy() {
		return fromJson(toJson());
	}
}
