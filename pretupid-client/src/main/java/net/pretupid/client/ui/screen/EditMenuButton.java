package net.pretupid.client.ui.screen;

import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.pretupid.client.platform.Gfx;
import net.pretupid.client.platform.PlatformButton;
import net.pretupid.client.ui.Icon;

final class EditMenuButton extends PlatformButton {
	private static final int SIZE = 20;
	private static final Icon ICON = Icon.item("brush");

	EditMenuButton(Component label, OnPress onPress) {
		super(0, 0, SIZE, SIZE, label, onPress);
		setTooltip(Tooltip.create(label));
	}

	@Override
	protected void drawContents(Gfx graphics, int mouseX, int mouseY, float partialTick) {
		drawDefaultSprite(graphics);
		ICON.draw(graphics, getX() + 2, getY() + 2, ARGB.white(alpha));
	}
}
