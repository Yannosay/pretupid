package net.pretupid.client.module.utility;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.sounds.SoundEvents;
import net.pretupid.client.PretupidClient;
import net.pretupid.client.module.Category;
import net.pretupid.client.module.Module;
import net.pretupid.client.setting.BooleanSetting;
import net.pretupid.client.setting.TextSetting;

public final class MentionAlertModule extends Module {
	private static final long OWN_MESSAGE_MS = 5000L;
	private static final long SOUND_INTERVAL_MS = 1000L;
	private static final int MAX_BODY = 90;

	private final TextSetting words = add(new TextSetting("words", "", 120));
	private final BooleanSetting sound = add(new BooleanSetting("sound", true));
	private final BooleanSetting notification = add(new BooleanSetting("notification", true));
	private String patternSource;
	private Pattern pattern;
	private String ownMessage = "";
	private long ownMessageAt;
	private long lastSound;

	public MentionAlertModule() {
		super("mention_alert", Category.UTILITY, "bell", false);
	}

	public void onSent(String message) {
		ownMessage = message.strip();
		ownMessageAt = System.currentTimeMillis();
	}

	public void onReceived(Component message) {
		Minecraft minecraft = Minecraft.getInstance();
		if (!isEnabled() || minecraft.player == null || isSystemMessage(message)) {
			return;
		}
		String text = message.getString();
		long now = System.currentTimeMillis();
		if (!ownMessage.isEmpty() && now - ownMessageAt < OWN_MESSAGE_MS && text.contains(ownMessage)) {
			return;
		}
		if (!pattern(minecraft.getUser().getName()).matcher(text).find()) {
			return;
		}
		if (sound.enabled() && now - lastSound >= SOUND_INTERVAL_MS) {
			lastSound = now;
			minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.8f, 0.6f));
		}
		if (notification.enabled()) {
			String body = text.length() > MAX_BODY ? text.substring(0, MAX_BODY) + "..." : text;
			PretupidClient.get().notifications().info(Component.translatable("pretupid.notification.mention"), Component.literal(body), icon());
		}
	}

	private static boolean isSystemMessage(Component message) {
		if (!(message.getContents() instanceof TranslatableContents contents)) {
			return false;
		}
		String key = contents.getKey();
		return !key.startsWith("chat.type.") || key.startsWith("chat.type.advancement") || key.equals("chat.type.admin");
	}

	private Pattern pattern(String playerName) {
		String source = playerName + "," + words.get();
		if (!source.equals(patternSource)) {
			patternSource = source;
			List<String> parts = new ArrayList<>();
			for (String word : source.split(",")) {
				String cleaned = word.strip().toLowerCase(Locale.ROOT);
				if (!cleaned.isEmpty()) {
					parts.add(Pattern.quote(cleaned));
				}
			}
			pattern = Pattern.compile("(?<![\\p{L}\\p{N}_])(" + String.join("|", parts) + ")(?![\\p{L}\\p{N}_])", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
		}
		return pattern;
	}
}
