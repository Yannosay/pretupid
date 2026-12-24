package net.pretupid.client.cosmetic.model;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.pretupid.client.PretupidClient;
import net.pretupid.client.cosmetic.Catalog;
import net.pretupid.client.cosmetic.CosmeticsService;

public final class CosmeticModels {
	public record Entry(CosmeticModel model, Identifier texture) {
	}

	private record Cached(Catalog.WearableEntry source, boolean textured, Entry entry, Shape shape, ShapeBaker.Baked baked) {
	}

	private record Thumbnail(Cached source, Identifier texture) {
	}

	private static final Map<String, Cached> BAKED = new HashMap<>();
	private static final Map<String, Catalog.WearableEntry> BROKEN = new HashMap<>();
	private static final Map<String, Thumbnail> THUMBNAILS = new HashMap<>();
	private static final long THUMBNAIL_PAUSE_NANOS = 8_000_000L;
	private static final int MAX_THUMBNAIL = 320;
	private static final int MAX_THUMBNAILS = 160;
	private static int generation;
	private static long thumbnailAt;

	private CosmeticModels() {
	}

	public static Entry get(Catalog.WearableKind kind, String id) {
		if (id == null) {
			return null;
		}
		CosmeticsService cosmetics = PretupidClient.get().cosmetics();
		Catalog.WearableEntry definition = cosmetics.catalog().wearable(kind, id).orElse(null);
		if (definition == null) {
			cosmetics.requestCatalogRefresh();
			return null;
		}
		String key = kind.id() + "/" + id;
		NativeImage texture = definition.texture() == null ? null : cosmetics.wearableTextures().get(definition.texture());
		Cached cached = BAKED.get(key);
		if (cached != null && cached.source() == definition && cached.textured() == (texture != null)) {
			return cached.entry();
		}
		if (BROKEN.get(key) == definition) {
			return null;
		}
		if (cached != null) {
			Minecraft.getInstance().getTextureManager().release(cached.entry().texture());
			BAKED.remove(key);
		}
		try {
			Shape.Anchor anchor = switch (kind) {
				case HAT -> Shape.Anchor.HEAD;
				case BACK -> Shape.Anchor.BODY;
				case PET -> Shape.Anchor.ROOT;
			};
			Shape shape = WearableParser.parse(definition.model(), anchor, texture != null);
			ShapeBaker.Baked baked = ShapeBaker.bake(shape, texture);
			Identifier location = Identifier.fromNamespaceAndPath(PretupidClient.MOD_ID, "cosmetic/" + key.toLowerCase(Locale.ROOT) + "_" + (++generation));
			Minecraft.getInstance().getTextureManager().register(location, new DynamicTexture(() -> "pretupid cosmetic " + key, baked.texture()));
			Entry entry = new Entry(new CosmeticModel(baked.root(), shape), location);
			BAKED.put(key, new Cached(definition, texture != null, entry, shape, baked));
			BROKEN.remove(key);
			return entry;
		} catch (RuntimeException exception) {
			BROKEN.put(key, definition);
			PretupidClient.LOGGER.warn("Wearable {} could not be built: {}", key, exception.getMessage());
			return null;
		}
	}

	public static Identifier thumbnail(Catalog.WearableKind kind, String id, int wantedSize) {
		int size = Math.clamp(wantedSize, 16, MAX_THUMBNAIL);
		String key = kind.id() + "/" + id;
		String cacheKey = key + "@" + size;
		Thumbnail current = THUMBNAILS.get(cacheKey);
		if (current != null && current.source() == BAKED.get(key)) {
			get(kind, id);
			return current.texture();
		}
		if (System.nanoTime() - thumbnailAt < THUMBNAIL_PAUSE_NANOS) {
			return current == null ? null : current.texture();
		}
		if (get(kind, id) == null) {
			return null;
		}
		if (THUMBNAILS.size() >= MAX_THUMBNAILS) {
			clearThumbnails();
			current = null;
		}
		Cached source = BAKED.get(key);
		NativeImage image = ShapeThumbnail.draw(source.shape(), source.baked(), kind == Catalog.WearableKind.BACK ? 150f : 30f, size);
		Identifier location = Identifier.fromNamespaceAndPath(PretupidClient.MOD_ID, "thumbnail/" + key.toLowerCase(Locale.ROOT) + "_" + (++generation));
		Minecraft.getInstance().getTextureManager().register(location, new DynamicTexture(() -> "pretupid thumbnail " + key, image));
		THUMBNAILS.put(cacheKey, new Thumbnail(source, location));
		if (current != null) {
			Minecraft.getInstance().getTextureManager().release(current.texture());
		}
		thumbnailAt = System.nanoTime();
		return location;
	}

	private static void clearThumbnails() {
		THUMBNAILS.values().forEach(thumbnail -> Minecraft.getInstance().getTextureManager().release(thumbnail.texture()));
		THUMBNAILS.clear();
	}

	public static void clear() {
		clearThumbnails();
		for (Cached cached : BAKED.values()) {
			Minecraft.getInstance().getTextureManager().release(cached.entry().texture());
		}
		BAKED.clear();
		BROKEN.clear();
	}
}
