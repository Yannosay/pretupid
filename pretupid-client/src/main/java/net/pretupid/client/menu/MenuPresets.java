package net.pretupid.client.menu;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;

public final class MenuPresets {
	public record Preset(String id, JsonObject layout) {
		public Component label() {
			return Component.translatable("pretupid.menu_preset." + id);
		}
	}

	private static final String RESOURCE = "/assets/pretupid/menu/presets.json";
	private static List<Preset> presets;
	private static JsonObject standardJson;

	private MenuPresets() {
	}

	public static List<Preset> all() {
		if (presets == null) {
			presets = load();
		}
		return presets;
	}

	public static Preset standard() {
		return all().getFirst();
	}

	static JsonObject standardJson() {
		if (standardJson == null) {
			MenuLayout layout = new MenuLayout();
			layout.apply(standard().layout());
			standardJson = layout.toJsonWithoutEditButtons();
		}
		return standardJson;
	}

	static MenuElement editButton() {
		MenuLayout layout = new MenuLayout();
		layout.apply(standard().layout());
		return layout.editButtons().getFirst();
	}

	private static List<Preset> load() {
		try (InputStream stream = MenuPresets.class.getResourceAsStream(RESOURCE)) {
			if (stream == null) {
				throw new IllegalStateException("Missing " + RESOURCE);
			}
			List<Preset> result = new ArrayList<>();
			for (JsonElement element : JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonArray()) {
				JsonObject object = element.getAsJsonObject();
				result.add(new Preset(object.get("id").getAsString(), object));
			}
			return List.copyOf(result);
		} catch (IOException exception) {
			throw new IllegalStateException("Could not read " + RESOURCE, exception);
		}
	}
}
