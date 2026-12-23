package net.pretupid.client.network;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;

public final class ServerConnector {
	private ServerConnector() {
	}

	public static void connect(Screen parent, String address, String name) {
		ServerData data = new ServerData(name == null || name.isBlank() ? address : name, address, ServerData.Type.OTHER);
		ConnectScreen.startConnecting(parent, Minecraft.getInstance(), ServerAddress.parseString(address), data, false, null);
	}
}
