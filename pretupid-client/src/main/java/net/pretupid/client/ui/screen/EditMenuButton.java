package net.pretupid.client.ui.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.pretupid.client.platform.Gfx;
import net.pretupid.client.platform.PlatformButton;
import net.pretupid.client.ui.Draw;
import net.pretupid.client.ui.Icon;
import net.pretupid.client.ui.Theme;
import net.pretupid.client.util.Colors;

final class EditMenuButton extends PlatformButton {
	private static final int HEIGHT = 20;
	private static final int PADDING = 6;
	private static final int LABEL_X = 22;
	private static final Icon ICON = Icon.item("brush");

	EditMenuButton(Font font, Component label, OnPress onPress) {
		super(0, 0, LABEL_X + font.width(label) + PADDING, HEIGHT, label, onPress);
	}

	@Override
	protected void drawContents(Gfx graphics, int mouseX, int mouseY, float partialTick) {
		boolean bright = isHovered() || isFocused();
		drawDefaultSprite(graphics);
		Draw.border(graphics, getX(), getY(), getWidth(), getHeight(), Colors.multiplyAlpha(bright ? 0xFFFFFFFF : Theme.accent(), alpha));
		ICON.draw(graphics, getX() + 3, getY() + 2, ARGB.white(alpha));
		Draw.textShadow(graphics, Minecraft.getInstance().font, getMessage(), getX() + LABEL_X, getY() + 6, ARGB.white(alpha));
	}
}
