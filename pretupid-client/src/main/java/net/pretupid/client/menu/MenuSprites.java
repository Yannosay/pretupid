package net.pretupid.client.menu;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.pretupid.client.PretupidClient;
import net.pretupid.client.platform.Gfx;

public final class MenuSprites {
	public static final List<String> FOLDERS = List.of("item", "block", "painting", "mob_effect", "gui/sprites/hud", "particle", "map/decorations");
	private static final Pattern NAME = Pattern.compile("(" + String.join("|", FOLDERS) + ")/[a-z0-9_/]{1,64}");
	private static final long PNG_SIGNATURE = 0x89504E470D0A1A0AL;
	private static final int MAX_TEXTURE = 8192;
	private static final int TICK_MS = 50;
	private static final Map<String, Optional<Sprite>> CACHE = new HashMap<>();

	private MenuSprites() {
	}

	public record Sprite(Identifier id, int width, int height, int frames, int frameMs) {
		int sheetHeight() {
			return height * frames;
		}

		int frame() {
			return frames == 1 ? 0 : (int) (System.currentTimeMillis() / frameMs % frames);
		}
	}

	public static List<String> all(String folder) {
		List<String> names = new ArrayList<>();
		for (Identifier id : Minecraft.getInstance().getResourceManager().listResources("textures/" + folder, path -> path.getPath().endsWith(".png")).keySet()) {
			String path = id.getPath();
			String name = path.substring("textures/".length(), path.length() - ".png".length());
			if (id.getNamespace().equals("minecraft") && NAME.matcher(name).matches()) {
				names.add(name);
			}
		}
		names.sort(String::compareTo);
		return names;
	}

	public static String title(String name) {
		return name.substring(name.lastIndexOf('/') + 1).replace('_', ' ');
	}

	public static Optional<Sprite> texture(String name) {
		return CACHE.computeIfAbsent(name, key -> {
			if (!NAME.matcher(key).matches()) {
				return Optional.empty();
			}
			Identifier id = Identifier.withDefaultNamespace("textures/" + key + ".png");
			return Minecraft.getInstance().getResourceManager().getResource(id).flatMap(resource -> read(id, resource));
		});
	}

	private static Optional<Sprite> read(Identifier id, Resource resource) {
		int width;
		int height;
		try (InputStream stream = resource.open(); DataInputStream data = new DataInputStream(stream)) {
			if (data.readLong() != PNG_SIGNATURE) {
				return Optional.empty();
			}
			data.readLong();
			width = data.readInt();
			height = data.readInt();
		} catch (IOException exception) {
			PretupidClient.LOGGER.debug("Could not read {}", id, exception);
			return Optional.empty();
		}
		if (width < 1 || height < 1 || width > MAX_TEXTURE || height > MAX_TEXTURE) {
			return Optional.empty();
		}
		JsonObject animation = animation(id);
		if (animation == null) {
			return Optional.of(new Sprite(id, width, height, 1, TICK_MS));
		}
		int frameWidth = Math.clamp(number(animation, "width", Math.min(width, height)), 1, width);
		int frameHeight = Math.clamp(number(animation, "height", animation.has("width") ? height : frameWidth), 1, height);
		if (frameWidth != width) {
			return Optional.empty();
		}
		int ticks = Math.clamp(number(animation, "frametime", 1), 1, 1200);
		return Optional.of(new Sprite(id, width, frameHeight, height / frameHeight, ticks * TICK_MS));
	}

	private static JsonObject animation(Identifier id) {
		Optional<Resource> meta = Minecraft.getInstance().getResourceManager().getResource(Identifier.withDefaultNamespace(id.getPath() + ".mcmeta"));
		if (meta.isEmpty()) {
			return null;
		}
		try (Reader reader = meta.get().openAsReader()) {
			JsonElement root = JsonParser.parseReader(reader);
			JsonElement animation = root.isJsonObject() ? root.getAsJsonObject().get("animation") : null;
			return animation != null && animation.isJsonObject() ? animation.getAsJsonObject() : null;
		} catch (IOException | JsonParseException exception) {
			PretupidClient.LOGGER.debug("Could not read the animation of {}", id, exception);
			return null;
		}
	}

	private static int number(JsonObject object, String key, int fallback) {
		JsonElement value = object.get(key);
		return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber() ? value.getAsInt() : fallback;
	}

	public static void clearCache() {
		CACHE.clear();
	}

	public static boolean draw(Gfx g, String name, int x, int y, int size, int tint) {
		Optional<Sprite> texture = texture(name);
		texture.ifPresent(sprite -> {
			int longest = Math.max(sprite.width(), sprite.height());
			int width = Math.max(1, Math.round(size * sprite.width() / (float) longest));
			int height = Math.max(1, Math.round(size * sprite.height() / (float) longest));
			draw(g, sprite, x + (size - width) / 2, y + (size - height) / 2, width, height, tint);
		});
		return texture.isPresent();
	}

	public static void draw(Gfx g, Sprite sprite, int x, int y, int width, int height, int tint) {
		g.blit(sprite.id(), x, y, 0f, sprite.frame() * sprite.height(), width, height, sprite.width(), sprite.height(), sprite.width(), sprite.sheetHeight(), tint);
	}
}
