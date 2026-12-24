package net.pretupid.client.menu;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.NavigableSet;
import java.util.TreeSet;
import net.pretupid.client.platform.Gfx;
import net.pretupid.client.util.Colors;

final class MenuLogo {
	private static final String RESOURCE = "/assets/pretupid/menu/logos.json";
	private static final JsonObject SOURCE = read();
	static final MenuLogo PRETUPID = new MenuLogo("pretupid");
	static final MenuLogo PRETUPID_TEXT = new MenuLogo("pretupid_text");

	private final int width;
	private final int height;
	private final List<Part> parts = new ArrayList<>();

	private record Part(int left, int top, int right, int bottom, int color) {
	}

	private MenuLogo(String id) {
		JsonObject object = SOURCE.getAsJsonObject(id);
		width = object.get("width").getAsInt();
		height = object.get("height").getAsInt();
		List<Part> source = new ArrayList<>();
		NavigableSet<Integer> columns = new TreeSet<>();
		NavigableSet<Integer> rows = new TreeSet<>();
		for (JsonElement element : object.getAsJsonArray("parts")) {
			JsonArray entry = element.getAsJsonArray();
			int x = entry.get(0).getAsInt();
			int y = entry.get(1).getAsInt();
			Part part = new Part(x, y, x + entry.get(2).getAsInt(), y + entry.get(3).getAsInt(), (int) Long.parseLong(entry.get(4).getAsString().substring(1), 16));
			source.add(part);
			columns.add(part.left());
			columns.add(part.right());
			rows.add(part.top());
			rows.add(part.bottom());
		}
		for (Part part : source) {
			for (int y : rows.subSet(part.top(), part.bottom())) {
				for (int x : columns.subSet(part.left(), part.right())) {
					parts.add(new Part(x, y, columns.higher(x), rows.higher(y), part.color()));
				}
			}
		}
	}

	private static JsonObject read() {
		try (InputStream stream = MenuLogo.class.getResourceAsStream(RESOURCE)) {
			if (stream == null) {
				throw new IllegalStateException("Missing " + RESOURCE);
			}
			return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (IOException exception) {
			throw new IllegalStateException("Could not read " + RESOURCE, exception);
		}
	}

	int width() {
		return width;
	}

	int height() {
		return height;
	}

	void draw(Gfx g, MenuPainter.Bounds bounds, int tint) {
		g.pose().pushMatrix();
		g.pose().translate(bounds.x(), bounds.y());
		g.pose().scale(bounds.width() / (float) width, bounds.height() / (float) height);
		for (Part part : parts) {
			g.fill(part.left(), part.top(), part.right(), part.bottom(), Colors.multiply(part.color(), tint));
		}
		g.pose().popMatrix();
	}
}
