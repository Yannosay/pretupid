package net.pretupid.client.module.utility;

import java.util.List;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import net.pretupid.client.module.Category;
import net.pretupid.client.module.Module;
import net.pretupid.client.network.ServerConnector;
import net.pretupid.client.platform.Platform;
import net.pretupid.client.setting.NumberSetting;

public final class AutoReconnectModule extends Module {
	private static final Pattern FINAL_REASON = Pattern.compile("\\b(banned|ban|whitelist(ed)?|white-list(ed)?)\\b", Pattern.CASE_INSENSITIVE);
	private static final int STABLE_TICKS = 600;
	private static final int BUTTON_WIDTH = 200;

	private final NumberSetting delay = add(new NumberSetting("delay", 5, 2, 60, 1, " s"));
	private final NumberSetting attempts = add(new NumberSetting("attempts", 5, 1, 20, 1));
	private String address;
	private String name;
	private boolean armed;
	private int used;
	private int playedTicks;
	private int remaining = -1;
	private Screen screen;
	private Button button;

	public AutoReconnectModule() {
		super("auto_reconnect", Category.UTILITY, "lead", false);
	}

	public void onJoined(ServerData server) {
		armed = server != null && server.ip != null && !server.ip.isBlank();
		address = armed ? server.ip : null;
		name = armed ? server.name : null;
		playedTicks = 0;
	}

	public void onDisconnectedScreen(Screen current, List<AbstractWidget> widgets, String message) {
		if (!isEnabled() || !armed) {
			return;
		}
		if (current != screen) {
			screen = current;
			remaining = used < attempts.get().intValue() && !FINAL_REASON.matcher(message).find() ? delay.get().intValue() * 20 : -1;
		}
		button = Button.builder(label(), pressed -> press())
			.bounds((current.width - BUTTON_WIDTH) / 2, current.height - 28, BUTTON_WIDTH, 20)
			.build();
		widgets.add(button);
	}

	private Component label() {
		return remaining >= 0
			? Component.translatable("pretupid.reconnect.countdown", (remaining + 19) / 20)
			: Component.translatable("pretupid.reconnect.now");
	}

	private void press() {
		if (remaining >= 0) {
			remaining = -1;
			button.setMessage(label());
		} else {
			reconnect();
		}
	}

	private void reconnect() {
		used++;
		remaining = -1;
		screen = null;
		button = null;
		ServerConnector.connect(new JoinMultiplayerScreen(new TitleScreen()), address, name);
	}

	@Override
	public void onTick(Minecraft minecraft) {
		if (minecraft.level != null) {
			if (++playedTicks >= STABLE_TICKS) {
				used = 0;
			}
			return;
		}
		Screen current = Platform.screen();
		if (current instanceof DisconnectedScreen) {
			if (current == screen && remaining >= 0) {
				if (remaining == 0) {
					reconnect();
					return;
				}
				remaining--;
				button.setMessage(label());
			}
		} else if (!(current instanceof ConnectScreen)) {
			armed = false;
			used = 0;
			screen = null;
			button = null;
		}
	}

	@Override
	protected void onDisable() {
		armed = false;
		remaining = -1;
	}
}
