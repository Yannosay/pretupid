package net.pretupid.client.menu;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.util.FormattedCharSequence;
import net.pretupid.client.PretupidClient;
import net.pretupid.client.network.AuthSession;
import net.pretupid.client.news.NewsService;
import net.pretupid.client.platform.Gfx;
import net.pretupid.client.social.SocialService;
import net.pretupid.client.ui.Draw;
import net.pretupid.client.ui.Theme;
import net.pretupid.client.util.Colors;

public final class MenuPanels {
	public static final int PADDING = 6;
	public static final int BUTTON_HEIGHT = 20;
	private static final int MAX_FRIENDS = 3;
	private static final int TITLE_LINES = 2;
	private static final int SUMMARY_LINES = 2;
	private static final int PANEL_FILL = 0x90000000;
	private static final int PANEL_BORDER = 0x30FFFFFF;
	public static final int ACCOUNT_BODY = 26 + 12 + MAX_FRIENDS * 10 + 6;
	public static final int NEWS_BODY = 12 + TITLE_LINES * 10 + 4 + SUMMARY_LINES * 10 + 6;

	private MenuPanels() {
	}

	public static boolean canRejoin() {
		String address = PretupidClient.get().settings().lastServerAddress.get();
		return !address.isBlank() && ServerAddress.isValidAddress(address);
	}

	public static String rejoinName() {
		String name = PretupidClient.get().settings().lastServerName.get();
		return name.isBlank() ? PretupidClient.get().settings().lastServerAddress.get() : name;
	}

	public static Component rejoinLabel(Font font, int panelWidth) {
		return Component.translatable("pretupid.title.rejoin", Draw.ellipsize(font, rejoinName(), panelWidth - 50));
	}

	public static int accountHeight() {
		return ACCOUNT_BODY + (canRejoin() ? BUTTON_HEIGHT + PADDING : 0);
	}

	public static int newsHeight() {
		return NEWS_BODY + BUTTON_HEIGHT + PADDING;
	}

	private static void panel(Gfx graphics, int x, int y, int w, int h, int alpha) {
		Draw.rect(graphics, x, y, w, h, Colors.multiplyAlpha(PANEL_FILL, alpha / 255f));
		Draw.border(graphics, x, y, w, h, Colors.multiplyAlpha(PANEL_BORDER, alpha / 255f));
	}

	public static void account(Gfx graphics, Font font, int left, int top, int panelWidth, int alpha) {
		PretupidClient client = PretupidClient.get();
		panel(graphics, left, top, panelWidth, accountHeight(), alpha);
		int x = left + PADDING;
		int y = top + PADDING;
		String name = Minecraft.getInstance().getUser().getName();
		Draw.text(graphics, font, Draw.ellipsize(font, Component.literal(name), panelWidth - 2 * PADDING), x, y, Colors.withAlpha(0xFFFFFF, alpha));
		boolean online = client.session().status() == AuthSession.Status.ONLINE;
		int dot = online ? Theme.success() : Theme.textDim();
		Draw.rect(graphics, x, y + 13, 4, 4, Colors.withAlpha(dot, alpha));
		Component status = Component.translatable(online ? "pretupid.title.connected" : "pretupid.title.offline");
		Draw.text(graphics, font, Draw.ellipsize(font, status, panelWidth - 2 * PADDING - 8), x + 8, y + 11, Colors.withAlpha(0xA3ABB9, alpha));
		y += 26;
		List<SocialService.Friend> friends = client.social().friends().stream().filter(SocialService.Friend::online).toList();
		Component heading = Component.translatable("pretupid.title.friends_heading", friends.size());
		Draw.text(graphics, font, heading, x, y, Colors.withAlpha(0xFFFFFF, alpha));
		y += 12;
		if (friends.isEmpty()) {
			Draw.text(graphics, font, Draw.ellipsize(font, Component.translatable("pretupid.title.no_friends_online"), panelWidth - 2 * PADDING), x, y, Colors.withAlpha(0x7B8494, alpha));
			return;
		}
		for (int i = 0; i < Math.min(MAX_FRIENDS, friends.size()); i++) {
			SocialService.Friend friend = friends.get(i);
			String line = friend.server() == null || friend.server().isBlank() ? friend.name() : friend.name() + " · " + friend.server();
			Draw.rect(graphics, x, y + 3, 3, 3, Colors.withAlpha(Theme.success(), alpha));
			Draw.text(graphics, font, Draw.ellipsize(font, Component.literal(line), panelWidth - 2 * PADDING - 6), x + 6, y, Colors.withAlpha(0xD0D4DC, alpha));
			y += 10;
		}
	}

	public static void news(Gfx graphics, Font font, int left, int top, int panelWidth, int alpha) {
		NewsService news = PretupidClient.get().news();
		panel(graphics, left, top, panelWidth, newsHeight(), alpha);
		int x = left + PADDING;
		int y = top + PADDING;
		int width = panelWidth - 2 * PADDING;
		List<NewsService.Post> posts = news.posts();
		if (posts.isEmpty()) {
			Component empty = Component.translatable(news.loading() ? "pretupid.title.news_loading" : "pretupid.title.news_empty");
			Draw.text(graphics, font, Draw.ellipsize(font, empty, width), x, y, Colors.withAlpha(0xA3ABB9, alpha));
			return;
		}
		NewsService.Post post = posts.getFirst();
		int unread = news.unreadCount();
		Component label = unread > 0
			? Component.translatable("pretupid.title.news_new", unread)
			: Component.translatable("pretupid.title.news_latest");
		Draw.text(graphics, font, label, x, y, Colors.withAlpha(unread > 0 ? Theme.accent() : 0xA3ABB9, alpha));
		y += 12;
		List<FormattedCharSequence> title = font.split(Component.literal(post.title()), width);
		for (int i = 0; i < Math.min(TITLE_LINES, title.size()); i++) {
			Draw.text(graphics, font, title.get(i), x, y, Colors.withAlpha(0xFFFFFF, alpha), true);
			y += 10;
		}
		y = top + PADDING + 12 + TITLE_LINES * 10 + 4;
		List<FormattedCharSequence> summary = font.split(Component.literal(post.summary()), width);
		for (int i = 0; i < Math.min(SUMMARY_LINES, summary.size()); i++) {
			Draw.text(graphics, font, summary.get(i), x, y, Colors.withAlpha(0xA3ABB9, alpha), false);
			y += 10;
		}
	}
}
