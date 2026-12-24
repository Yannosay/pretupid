package net.pretupid.client.platform;

import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;

public final class PlatformPress {
	private PlatformPress() {
	}

	public static void hide(AbstractWidget widget) {
		widget.visible = false;
	}

	public static boolean press(AbstractWidget widget) {
		if (!(widget instanceof AbstractButton button) || !button.active) {
			return false;
		}
		button.onPress();
		return true;
	}
}
