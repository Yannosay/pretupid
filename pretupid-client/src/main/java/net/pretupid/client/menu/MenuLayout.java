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
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class MenuLayout {
	public static final int MAX_ELEMENTS = 64;
	private static final String CODE_PREFIX = "PRETUPID-MENU-1:";
	private static final String ELEMENT_PREFIX = "PRETUPID-PART-1:";
	private static final int FORMAT = 2;
	private static final int MAX_CODE_LENGTH = 200_000;

	private final MenuBackground background = new MenuBackground();
	private final List<MenuElement> elements = new ArrayList<>();
	private boolean custom;
	private MenuElement unplaced;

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

	public List<MenuElement> editButtons() {
		return elements.stream().filter(MenuElement::opensEditor).toList();
	}

	public MenuElement createEditButton() {
		MenuElement button = MenuPresets.editButton();
		elements.stream().filter(element -> element.type() == MenuElement.Type.BUTTON && !element.opensEditor()).findFirst().ifPresent(reference -> {
			MenuElement.MenuButtonStyle style = reference.buttonStyle.get();
			if (style != MenuElement.MenuButtonStyle.PLAIN && style != MenuElement.MenuButtonStyle.IMAGE) {
				button.buttonStyle.set(style);
				button.fill.set(reference.fill.get());
				button.color.set(reference.color.get());
			}
		});
		return button;
	}

	public Optional<MenuElement> takeUnplaced() {
		Optional<MenuElement> element = Optional.ofNullable(unplaced).filter(elements::contains);
		unplaced = null;
		return element;
	}

	public boolean hasAction(MenuAction action) {
		return elements.stream().anyMatch(element -> element.action != null && element.action.get() == action);
	}

	public JsonObject toJson() {
		return toJson(elements);
	}

	JsonObject toJsonWithoutEditButtons() {
		return toJson(elements.stream().filter(element -> !element.opensEditor()).toList());
	}

	private JsonObject toJson(List<MenuElement> included) {
		JsonObject object = new JsonObject();
		object.add("background", background.toJson());
		object.add("elements", array(included));
		return object;
	}

	private static JsonArray array(List<MenuElement> included) {
		JsonArray array = new JsonArray();
		included.forEach(element -> array.add(element.toJson()));
		return array;
	}

	public JsonObject save() {
		JsonObject object = custom ? toJson() : new JsonObject();
		if (!custom) {
			object.add("elements", array(editButtons()));
		}
		object.addProperty("custom", custom);
		if (unplaced == null) {
			object.addProperty("format", FORMAT);
		}
		return object;
	}

	public void load(JsonObject object, boolean wantsEditButton) {
		boolean wanted = object.has("custom") && object.get("custom").isJsonPrimitive() && object.get("custom").getAsBoolean();
		boolean current = object.has("format");
		if (wanted) {
			apply(object);
			if (!current && wantsEditButton && editButtons().isEmpty()) {
				addUnplaced(createEditButton());
			}
			return;
		}
		reset();
		if (current) {
			MenuLayout saved = new MenuLayout();
			saved.apply(object);
			elements.removeIf(MenuElement::opensEditor);
			elements.addAll(saved.editButtons());
		} else if (!wantsEditButton) {
			elements.removeIf(MenuElement::opensEditor);
		}
	}

	public void applyPreset(MenuPresets.Preset preset) {
		boolean wantsEditButton = !editButtons().isEmpty();
		apply(preset.layout());
		if (!wantsEditButton) {
			elements.removeIf(MenuElement::opensEditor);
		}
	}

	public void applyShared(JsonObject object) {
		List<MenuElement> kept = editButtons();
		apply(object);
		if (!kept.isEmpty() && editButtons().isEmpty()) {
			addUnplaced(kept.getFirst());
		}
	}

	private void addUnplaced(MenuElement element) {
		if (elements.size() < MAX_ELEMENTS) {
			element.group.set("");
			elements.add(element);
			unplaced = element;
		}
	}

	public void apply(JsonObject object) {
		background.fromJson(object.get("background"));
		elements.clear();
		unplaced = null;
		if (object.has("elements") && object.get("elements").isJsonArray()) {
			for (JsonElement entry : object.getAsJsonArray("elements")) {
				MenuElement element = MenuElement.fromJson(entry);
				if (element != null && elements.size() < MAX_ELEMENTS && !(element.type().unique() && has(element.type()))) {
					elements.add(element);
				}
			}
		}
		pruneGroups();
		custom = true;
	}

	public void reset() {
		apply(MenuPresets.standard().layout());
		custom = false;
	}

	public void refreshCustom() {
		custom = !toJsonWithoutEditButtons().equals(MenuPresets.standardJson());
	}

	public String toCode() {
		return encode(CODE_PREFIX, toJson());
	}

	public static Optional<JsonObject> parseCode(String code) {
		return decode(CODE_PREFIX, code).filter(json -> json.has("elements") && readable(() -> new MenuLayout().apply(json)));
	}

	public static String elementsCode(List<MenuElement> elements) {
		if (elements.size() == 1) {
			return encode(ELEMENT_PREFIX, elements.getFirst().toJson());
		}
		JsonObject object = new JsonObject();
		object.add("elements", array(elements));
		return encode(ELEMENT_PREFIX, object);
	}

	public static List<MenuElement> parseElements(String code) {
		return decode(ELEMENT_PREFIX, code).filter(json -> readable(() -> readElements(json))).map(MenuLayout::readElements).orElse(List.of());
	}

	private static List<MenuElement> readElements(JsonObject json) {
		if (!json.has("elements") || !json.get("elements").isJsonArray()) {
			return Stream.ofNullable(MenuElement.fromJson(json)).toList();
		}
		return json.getAsJsonArray("elements").asList().stream().map(MenuElement::fromJson).filter(Objects::nonNull).limit(MAX_ELEMENTS).toList();
	}

	public List<MenuElement> members(MenuElement element) {
		String group = element.group.get();
		return group.isEmpty() ? List.of(element) : elements.stream().filter(other -> other.group.get().equals(group)).toList();
	}

	public void group(List<MenuElement> members) {
		String name = freeGroup();
		members.forEach(member -> member.group.set(name));
		pruneGroups();
	}

	public void addCopies(List<MenuElement> copies) {
		Map<String, List<MenuElement>> groups = copies.stream().filter(copy -> !copy.group.get().isEmpty()).collect(Collectors.groupingBy(copy -> copy.group.get()));
		copies.forEach(copy -> copy.group.set(""));
		elements.addAll(copies);
		groups.values().forEach(this::group);
		pruneGroups();
	}

	private String freeGroup() {
		Set<String> used = elements.stream().map(element -> element.group.get()).collect(Collectors.toSet());
		int number = 1;
		while (used.contains(Integer.toString(number))) {
			number++;
		}
		return Integer.toString(number);
	}

	public void pruneGroups() {
		elements.stream().filter(element -> !element.group.get().isEmpty() && members(element).size() < 2).toList().forEach(element -> element.group.set(""));
	}

	private static boolean readable(Runnable reader) {
		try {
			reader.run();
			return true;
		} catch (IllegalArgumentException | IllegalStateException | UnsupportedOperationException exception) {
			return false;
		}
	}

	private static String encode(String prefix, JsonObject json) {
		return prefix + Base64.getUrlEncoder().withoutPadding().encodeToString(json.toString().getBytes(StandardCharsets.UTF_8));
	}

	private static Optional<JsonObject> decode(String prefix, String code) {
		String trimmed = code == null ? "" : code.strip();
		if (!trimmed.startsWith(prefix) || trimmed.length() > MAX_CODE_LENGTH) {
			return Optional.empty();
		}
		try {
			JsonElement parsed = JsonParser.parseString(new String(Base64.getUrlDecoder().decode(trimmed.substring(prefix.length())), StandardCharsets.UTF_8));
			return parsed.isJsonObject() ? Optional.of(parsed.getAsJsonObject()) : Optional.empty();
		} catch (IllegalArgumentException | JsonParseException exception) {
			return Optional.empty();
		}
	}
}
