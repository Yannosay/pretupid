package net.pretupid.client.module.hud;

import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.pretupid.client.hud.HudPosition;
import net.pretupid.client.hud.TextHudModule;
import net.pretupid.client.platform.Platform;
import net.pretupid.client.setting.BooleanSetting;
import net.pretupid.client.setting.KeySetting;

public final class StopwatchHud extends TextHudModule {
	private final KeySetting startKey = add(new KeySetting("start_key", KeySetting.UNBOUND));
	private final KeySetting resetKey = add(new KeySetting("reset_key", KeySetting.UNBOUND));
	private final BooleanSetting showTenths = add(new BooleanSetting("show_tenths", true));
	private long elapsed;
	private long startedAt;
	private boolean running;
	private boolean startHeld;
	private boolean resetHeld;

	public StopwatchHud() {
		super("stopwatch", "clock_32", false, new HudPosition(HudPosition.Anchor.CENTER, 0, HudPosition.Anchor.START, 40));
	}

	@Override
	public void onTick(Minecraft minecraft) {
		boolean free = Platform.screen() == null;
		boolean start = free && startKey.isBound() && Platform.isKeyDown(startKey.get());
		boolean reset = free && resetKey.isBound() && Platform.isKeyDown(resetKey.get());
		if (start && !startHeld) {
			toggleRunning();
		}
		if (reset && !resetHeld) {
			elapsed = 0L;
			startedAt = System.nanoTime();
		}
		startHeld = start;
		resetHeld = reset;
	}

	private void toggleRunning() {
		if (running) {
			elapsed = total();
		} else {
			startedAt = System.nanoTime();
		}
		running = !running;
	}

	private long total() {
		return running ? elapsed + System.nanoTime() - startedAt : elapsed;
	}

	@Override
	protected void onDisable() {
		if (running) {
			toggleRunning();
		}
	}

	@Override
	protected String value(Minecraft minecraft, boolean preview) {
		long tenths = total() / 100_000_000L;
		long seconds = tenths / 10L;
		String time = seconds >= 3600L
			? String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600L, seconds / 60L % 60L, seconds % 60L)
			: String.format(Locale.ROOT, "%d:%02d", seconds / 60L, seconds % 60L);
		return showTenths.enabled() ? time + "." + tenths % 10L : time;
	}
}
