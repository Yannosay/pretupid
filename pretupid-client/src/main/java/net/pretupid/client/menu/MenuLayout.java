package net.pretupid.client.menu;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

public final class MenuLayout {
	public static final int MAX_ELEMENTS = 64;
	private static final String CODE_PREFIX = "PRETUPID-MENU-1:";
	private static final int MAX_CODE_LENGTH = 200_000;

	private final MenuBackground background = new MenuBackground();
	private final List<MenuElement> elements = new ArrayList<>();
	private boolean custom;

	public boolean custom() {
		return custom;
	}

	public MenuBackground background() {
		return background;
	}

	public List<MenuElement> elements() {
		return elements;
	}

	public boolean has(MenuElement.Type type) {
		return find(type).isPresent();
	}

	public Optional<MenuElement> find(MenuElement.Type type) {
		return elements.stream().filter(element -> element.type() == type).findFirst();
	}

	public boolean hasAction(MenuAction action) {
		return elements.stream().anyMatch(element -> element.type() == MenuElement.Type.BUTTON && element.action.get() == action);
	}

	public JsonObject toJson() {
		JsonObject object = new JsonObject();
		object.add("background", background.toJson());
		JsonArray array = new JsonArray();
		elements.forEach(element -> array.add(element.toJson()));
		object.add("elements", array);
		return object;
	}

	public JsonObject save() {
		JsonObject object = custom ? toJson() : new JsonObject();
		object.addProperty("custom", custom);
		return object;
	}

	public void load(JsonObject object) {
		boolean wanted = object.has("custom") && object.get("custom").isJsonPrimitive() && object.get("custom").getAsBoolean();
		if (wanted) {
			apply(object);
		} else {
			reset();
		}
	}

	public void apply(JsonObject object) {
		background.fromJson(object.get("background"));
		elements.clear();
		if (object.has("elements") && object.get("elements").isJsonArray()) {
			for (JsonElement entry : object.getAsJsonArray("elements")) {
				MenuElement element = MenuElement.fromJson(entry);
				if (element != null && elements.size() < MAX_ELEMENTS && !(element.type().unique() && has(element.type()))) {
					elements.add(element);
				}
			}
		}
		custom = true;
	}

	public void reset() {
		apply(MenuPresets.standard().layout());
		custom = false;
	}

	public void refreshCustom() {
		custom = !toJson().equals(MenuPresets.standardJson());
	}

	public String toCode() {
		return CODE_PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(toJson().toString().getBytes(StandardCharsets.UTF_8));
	}

	public static Optional<JsonObject> parseCode(String code) {
		String trimmed = code == null ? "" : code.strip();
		if (!trimmed.startsWith(CODE_PREFIX) || trimmed.length() > MAX_CODE_LENGTH) {
			return Optional.empty();
		}
		try {
			String json = new String(Base64.getUrlDecoder().decode(trimmed.substring(CODE_PREFIX.length())), StandardCharsets.UTF_8);
			JsonElement parsed = JsonParser.parseString(json);
			return parsed.isJsonObject() && parsed.getAsJsonObject().has("elements") ? Optional.of(parsed.getAsJsonObject()) : Optional.empty();
		} catch (IllegalArgumentException | IllegalStateException | JsonParseException exception) {
			return Optional.empty();
		}
	}
}
