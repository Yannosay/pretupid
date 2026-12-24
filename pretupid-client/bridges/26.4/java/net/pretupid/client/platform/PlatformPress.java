package net.pretupid.client.platform;

import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.input.KeyEvent;

public final class PlatformPress {
	private PlatformPress() {
	}

	public static void hide(AbstractWidget widget) {
		widget.setVisible(false);
	}

	public static boolean press(AbstractWidget widget) {
		if (!(widget instanceof AbstractButton button) || !button.active) {
			return false;
		}
		button.onPress(new KeyEvent(0, 0, 0, false));
		return true;
	}
}
