package net.pretupid.client.ui.screen;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.SoundOptionsScreen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.client.gui.screens.options.controls.ControlsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.pretupid.client.PretupidClient;
import net.pretupid.client.menu.MenuAction;
import net.pretupid.client.menu.MenuElement;
import net.pretupid.client.menu.MenuPanels;
import net.pretupid.client.network.ServerConnector;
import net.pretupid.client.platform.Platform;
import net.pretupid.client.platform.PlatformPress;
import net.pretupid.client.util.PlatformOpener;

final class MenuActions {
	private static final long LAST_WORLD_MS = 2000L;
	private static Optional<String> lastWorld = Optional.empty();
	private static long lastWorldAt;

	private MenuActions() {
	}

	static boolean available(MenuElement element) {
		return switch (element.action.get()) {
			case REALMS, OPTIONS -> false;
			case REJOIN -> MenuPanels.canRejoin();
			case SERVER -> !element.target.get().isBlank() && ServerAddress.isValidAddress(element.target.get().strip());
			case WORLD -> worldExists(element.target.get());
			case LAST_WORLD -> lastWorld().isPresent();
			case LINK -> link(element.target.get()).isPresent();
			default -> true;
		};
	}

	static Path savesDirectory() {
		return Minecraft.getInstance().gameDirectory.toPath().resolve("saves");
	}

	private static boolean worldExists(String folder) {
		if (folder.isBlank() || folder.contains("/") || folder.contains("\\") || folder.contains(":") || folder.startsWith(".")) {
			return false;
		}
		return Files.isRegularFile(savesDirectory().resolve(folder).resolve("level.dat"));
	}

	private static Optional<String> lastWorld() {
		long now = System.currentTimeMillis();
		if (now - lastWorldAt > LAST_WORLD_MS) {
			lastWorldAt = now;
			lastWorld = findLastWorld();
		}
		return lastWorld;
	}

	private static Optional<String> findLastWorld() {
		if (!Files.isDirectory(savesDirectory())) {
			return Optional.empty();
		}
		try (Stream<Path> folders = Files.list(savesDirectory())) {
			return folders.map(folder -> folder.resolve("level.dat").toFile()).filter(File::isFile)
				.max(Comparator.comparingLong(File::lastModified)).map(file -> file.getParentFile().getName());
		} catch (IOException | UncheckedIOException exception) {
			PretupidClient.LOGGER.debug("Could not read the worlds", exception);
			return Optional.empty();
		}
	}

	static Optional<URI> link(String text) {
		String value = text.strip();
		if (value.isEmpty() || value.contains(" ")) {
			return Optional.empty();
		}
		try {
			URI uri = URI.create(value.contains("://") ? value : "https://" + value);
			String scheme = uri.getScheme().toLowerCase(Locale.ROOT);
			boolean web = scheme.equals("https") || scheme.equals("http");
			return web && uri.getHost() != null && uri.getHost().contains(".") ? Optional.of(uri) : Optional.empty();
		} catch (IllegalArgumentException exception) {
			return Optional.empty();
		}
	}

	static void run(Screen screen, MenuElement element, AbstractWidget vanilla) {
		Minecraft minecraft = Minecraft.getInstance();
		MenuAction action = element.action.get();
		if (vanilla != null) {
			PlatformPress.press(vanilla);
			return;
		}
		String target = element.target.get().strip();
		switch (action) {
			case SINGLEPLAYER -> Platform.setScreen(new SelectWorldScreen(screen));
			case MULTIPLAYER -> Platform.setScreen(new JoinMultiplayerScreen(screen));
			case QUIT -> minecraft.stop();
			case MODS -> openTab(screen, ClientMenuScreen.Tab.MODS);
			case REJOIN -> ServerConnector.connect(screen, PretupidClient.get().settings().lastServerAddress.get(), MenuPanels.rejoinName());
			case SERVER -> ServerConnector.connect(screen, target, element.buttonLabel().getString());
			case WORLD -> minecraft.createWorldOpenFlows().openWorld(element.target.get(), () -> Platform.setScreen(screen));
			case LAST_WORLD -> lastWorld().ifPresent(folder -> minecraft.createWorldOpenFlows().openWorld(folder, () -> Platform.setScreen(screen)));
			case LINK -> link(target).ifPresent(uri -> ConfirmLinkScreen.confirmLinkNow(screen, uri, false));
			case PRETUPID -> Platform.setScreen(new ClientMenuScreen(screen));
			case COSMETICS -> openTab(screen, ClientMenuScreen.Tab.COSMETICS);
			case SKINS -> openTab(screen, ClientMenuScreen.Tab.SKINS);
			case FRIENDS -> openTab(screen, ClientMenuScreen.Tab.FRIENDS);
			case NEWS -> openTab(screen, ClientMenuScreen.Tab.NEWS);
			case EDITOR -> Platform.setScreen(new MenuEditorScreen(screen));
			case SCREENSHOTS -> PlatformOpener.openFolder(minecraft.gameDirectory.toPath().resolve("screenshots"));
			case GAME_FOLDER -> PlatformOpener.openFolder(minecraft.gameDirectory.toPath());
			case VIDEO -> Platform.setScreen(new VideoSettingsScreen(screen, minecraft, minecraft.options));
			case SOUNDS -> Platform.setScreen(new SoundOptionsScreen(screen, minecraft.options));
			case CONTROLS -> Platform.setScreen(new ControlsScreen(screen, minecraft.options));
			case LANGUAGE -> Platform.setScreen(new LanguageSelectScreen(screen, minecraft.options, minecraft.getLanguageManager()));
			case ACCESSIBILITY -> Platform.setScreen(new AccessibilityOptionsScreen(screen, minecraft.options));
			case MODULES -> openTab(screen, ClientMenuScreen.Tab.MODULES);
			case HUD -> Platform.setScreen(new HudEditorScreen(screen));
			case MUSIC -> Platform.setScreen(new MusicScreen(screen));
			default -> {
			}
		}
	}

	private static void openTab(Screen parent, ClientMenuScreen.Tab tab) {
		ClientMenuScreen menu = new ClientMenuScreen(parent);
		menu.select(tab);
		Platform.setScreen(menu);
	}
}
