package net.pretupid.client.menu;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.pretupid.client.PretupidClient;
import net.pretupid.client.social.SocialService;

public final class MenuText {
	private static final DateTimeFormatter TIME = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT);
	private static final DateTimeFormatter DATE = DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG);

	private MenuText() {
	}

	public static String fill(String text) {
		if (text.indexOf('{') < 0) {
			return text;
		}
		return text.replace("{time}", LocalTime.now().format(TIME))
			.replace("{date}", LocalDate.now().format(DATE))
			.replace("{player}", Minecraft.getInstance().getUser().getName())
			.replace("{friends}", Long.toString(PretupidClient.get().social().friends().stream().filter(SocialService.Friend::online).count()))
			.replace("{greeting}", I18n.get("pretupid.menu_text." + greeting(LocalTime.now().getHour())));
	}

	private static String greeting(int hour) {
		return hour < 5 || hour >= 18 ? "evening" : hour < 12 ? "morning" : "afternoon";
	}
}
