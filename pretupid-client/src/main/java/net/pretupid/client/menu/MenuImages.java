package net.pretupid.client.menu;

import com.mojang.blaze3d.platform.NativeImage;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.pretupid.client.PretupidClient;

public final class MenuImages {
	public record Texture(Identifier id, int width, int height) {
	}

	private static final Pattern FILE_NAME = Pattern.compile("[a-z0-9_-]{1,60}\\.png");
	private static final long MAX_FILE_BYTES = 32L * 1024 * 1024;
	private static final int MAX_SOURCE_EDGE = 12_000;
	private static final int MAX_STORED_EDGE = 3840;
	private static final long SETTLE_MS = 300L;
	private static final int SIZE_STEP = 128;

	public record Size(int width, int height) {
	}

	private static final class Entry {
		private Texture texture;
		private int loadedEdge;
		private int wantedEdge;
		private long wantedSince;
		private boolean loading;
		private boolean failed;
	}

	private final Path directory;
	private final Map<String, Entry> entries = new HashMap<>();
	private final ExecutorService worker = Executors.newSingleThreadExecutor(task -> {
		Thread thread = new Thread(task, "Pretupid Menu Images");
		thread.setDaemon(true);
		return thread;
	});
	private int counter;

	public MenuImages(Path directory) {
		this.directory = directory;
	}

	public Path directory() {
		return directory;
	}

	public List<String> names() {
		if (!Files.isDirectory(directory)) {
			return List.of();
		}
		List<String> names = new ArrayList<>();
		try (DirectoryStream<Path> stream = Files.newDirectoryStream(directory, "*.png")) {
			for (Path path : stream) {
				String name = path.getFileName().toString();
				if (FILE_NAME.matcher(name).matches()) {
					names.add(name);
				}
			}
		} catch (IOException exception) {
			PretupidClient.LOGGER.warn("Could not list menu images in {}", directory, exception);
		}
		Collections.sort(names);
		return names;
	}

	public Texture get(String name, int width, int height) {
		if (!FILE_NAME.matcher(name).matches()) {
			return null;
		}
		int guiScale = Math.max(1, Minecraft.getInstance().getWindow().getGuiScale());
		int pixels = Math.max(width, height) * guiScale;
		int edge = Math.min(MAX_STORED_EDGE, (pixels + SIZE_STEP - 1) / SIZE_STEP * SIZE_STEP);
		Entry entry = entries.computeIfAbsent(name, key -> new Entry());
		long now = System.currentTimeMillis();
		if (entry.wantedEdge != edge) {
			entry.wantedEdge = edge;
			entry.wantedSince = now;
		}
		boolean stale = entry.loadedEdge != edge && (entry.texture == null || now - entry.wantedSince >= SETTLE_MS);
		if (stale && !entry.loading && !entry.failed) {
			entry.loading = true;
			worker.execute(() -> load(name, entry, edge));
		}
		return entry.texture;
	}

	public Optional<Size> storedSize(String name) {
		Path file = directory.resolve(name);
		if (!FILE_NAME.matcher(name).matches() || !Files.isRegularFile(file)) {
			return Optional.empty();
		}
		try (DataInputStream data = new DataInputStream(Files.newInputStream(file))) {
			if (data.readLong() != MenuSprites.PNG_SIGNATURE) {
				return Optional.empty();
			}
			data.readLong();
			Size size = new Size(data.readInt(), data.readInt());
			return size.width() > 0 && size.height() > 0 ? Optional.of(size) : Optional.empty();
		} catch (IOException exception) {
			PretupidClient.LOGGER.debug("Could not read the size of {}", name, exception);
			return Optional.empty();
		}
	}

	public boolean failed(String name) {
		Entry entry = entries.get(name);
		return entry != null && entry.failed;
	}

	private void load(String name, Entry entry, int edge) {
		NativeImage image = null;
		try {
			image = toNative(fit(read(directory.resolve(name)), edge));
		} catch (IOException | RuntimeException exception) {
			PretupidClient.LOGGER.warn("Could not load the menu image {}", name, exception);
		}
		NativeImage loaded = image;
		Minecraft.getInstance().execute(() -> install(name, entry, edge, loaded));
	}

	private void install(String name, Entry entry, int edge, NativeImage image) {
		entry.loading = false;
		if (entries.get(name) != entry) {
			if (image != null) {
				image.close();
			}
			return;
		}
		if (image == null) {
			entry.failed = true;
			return;
		}
		Texture previous = entry.texture;
		Identifier id = Identifier.fromNamespaceAndPath(PretupidClient.MOD_ID, "menu_image/" + counter++);
		entry.texture = new Texture(id, image.getWidth(), image.getHeight());
		entry.loadedEdge = edge;
		Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "Pretupid menu image", image));
		if (previous != null) {
			Minecraft.getInstance().getTextureManager().release(previous.id());
		}
	}

	public void importFile(Path source, Consumer<String> done) {
		worker.execute(() -> {
			String stored = null;
			try {
				stored = store(source);
			} catch (IOException | RuntimeException exception) {
				PretupidClient.LOGGER.warn("Could not import the menu image {}", source, exception);
			}
			String result = stored;
			Minecraft.getInstance().execute(() -> done.accept(result));
		});
	}

	private String store(Path source) throws IOException {
		if (!Files.isRegularFile(source) || Files.size(source) > MAX_FILE_BYTES) {
			return null;
		}
		BufferedImage image = fit(read(source), MAX_STORED_EDGE);
		Files.createDirectories(directory);
		String base = baseName(source);
		Path target = directory.resolve(base + ".png");
		for (int i = 2; Files.exists(target); i++) {
			target = directory.resolve(base + "-" + i + ".png");
		}
		Path temp = Files.createTempFile(directory, "import", ".tmp");
		try {
			if (!ImageIO.write(image, "png", temp.toFile())) {
				return null;
			}
			Files.move(temp, target);
		} finally {
			Files.deleteIfExists(temp);
		}
		return target.getFileName().toString();
	}

	public boolean delete(String name) {
		if (!FILE_NAME.matcher(name).matches()) {
			return false;
		}
		try {
			Files.deleteIfExists(directory.resolve(name));
		} catch (IOException exception) {
			PretupidClient.LOGGER.warn("Could not delete the menu image {}", name, exception);
			return false;
		}
		Entry entry = entries.remove(name);
		if (entry != null && entry.texture != null) {
			Minecraft.getInstance().getTextureManager().release(entry.texture.id());
		}
		return true;
	}

	public void shutdown() {
		worker.shutdownNow();
	}

	private static BufferedImage read(Path path) throws IOException {
		try (ImageInputStream input = ImageIO.createImageInputStream(path.toFile())) {
			if (input == null) {
				throw new IOException("Unreadable file");
			}
			var readers = ImageIO.getImageReaders(input);
			if (!readers.hasNext()) {
				throw new IOException("Unknown image format");
			}
			ImageReader reader = readers.next();
			try {
				reader.setInput(input, true, true);
				if (reader.getWidth(0) > MAX_SOURCE_EDGE || reader.getHeight(0) > MAX_SOURCE_EDGE) {
					throw new IOException("Image is too large");
				}
				return reader.read(0);
			} finally {
				reader.dispose();
			}
		}
	}

	static BufferedImage fit(BufferedImage source, int edge) {
		int longest = Math.max(source.getWidth(), source.getHeight());
		if (longest <= edge && source.getType() == BufferedImage.TYPE_INT_ARGB) {
			return source;
		}
		double factor = Math.min(1.0, edge / (double) longest);
		int width = Math.max(1, (int) Math.round(source.getWidth() * factor));
		int height = Math.max(1, (int) Math.round(source.getHeight() * factor));
		BufferedImage current = source;
		while (current.getWidth() / 2 >= width && current.getHeight() / 2 >= height) {
			current = draw(current, current.getWidth() / 2, current.getHeight() / 2);
		}
		return draw(current, width, height);
	}

	private static BufferedImage draw(BufferedImage source, int width, int height) {
		BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = result.createGraphics();
		graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		graphics.drawImage(source, 0, 0, width, height, null);
		graphics.dispose();
		return result;
	}

	private static NativeImage toNative(BufferedImage image) {
		int width = image.getWidth();
		int height = image.getHeight();
		int[] row = new int[width];
		NativeImage result = new NativeImage(width, height, false);
		for (int y = 0; y < height; y++) {
			image.getRGB(0, y, width, 1, row, 0, width);
			for (int x = 0; x < width; x++) {
				result.setPixel(x, y, row[x]);
			}
		}
		return result;
	}

	private static String baseName(Path path) {
		String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
		int dot = name.lastIndexOf('.');
		String stem = dot > 0 ? name.substring(0, dot) : name;
		StringBuilder builder = new StringBuilder();
		for (char c : stem.toCharArray()) {
			builder.append((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '-' || c == '_' ? c : '_');
			if (builder.length() == 48) {
				break;
			}
		}
		return builder.isEmpty() ? "image" : builder.toString();
	}
}
