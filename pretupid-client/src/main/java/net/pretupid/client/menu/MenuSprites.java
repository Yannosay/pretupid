package net.pretupid.client.menu;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.pretupid.client.platform.Gfx;

public final class MenuSprites {
	private static final Pattern NAME = Pattern.compile("(item|block)/[a-z0-9_]{1,64}");
	private static final Map<String, Optional<Identifier>> CACHE = new HashMap<>();

	private MenuSprites() {
	}

	public static List<String> all(String folder) {
		Set<String> animated = new HashSet<>();
		List<String> names = new ArrayList<>();
		for (Identifier id : Minecraft.getInstance().getResourceManager().listResources("textures/" + folder, path -> true).keySet()) {
			if (!id.getNamespace().equals("minecraft")) {
				continue;
			}
			String path = id.getPath().substring("textures/".length());
			if (path.endsWith(".png.mcmeta")) {
				animated.add(path.substring(0, path.length() - ".png.mcmeta".length()));
			} else if (path.endsWith(".png")) {
				names.add(path.substring(0, path.length() - ".png".length()));
			}
		}
		names.removeIf(name -> animated.contains(name) || !NAME.matcher(name).matches());
		names.sort(String::compareTo);
		return names;
	}

	public static Optional<Identifier> texture(String name) {
		return CACHE.computeIfAbsent(name, key -> {
			if (!NAME.matcher(key).matches()) {
				return Optional.empty();
			}
			Identifier id = Identifier.withDefaultNamespace("textures/" + key + ".png");
			return Minecraft.getInstance().getResourceManager().getResource(id).isPresent() ? Optional.of(id) : Optional.empty();
		});
	}

	public static void clearCache() {
		CACHE.clear();
	}

	public static boolean draw(Gfx g, String name, int x, int y, int size, int tint) {
		Optional<Identifier> texture = texture(name);
		texture.ifPresent(id -> g.blit(id, x, y, 0f, 0f, size, size, 16, 16, 16, 16, tint));
		return texture.isPresent();
	}
}
