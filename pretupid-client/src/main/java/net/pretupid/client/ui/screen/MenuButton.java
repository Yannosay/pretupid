package net.pretupid.client.ui.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.pretupid.client.menu.MenuAction;
import net.pretupid.client.menu.MenuElement;
import net.pretupid.client.menu.MenuPainter;
import net.pretupid.client.platform.Gfx;
import net.pretupid.client.platform.PlatformButton;

final class MenuButton extends PlatformButton {
	private final MenuElement element;
	private final AbstractWidget vanilla;

	MenuButton(MenuElement element, AbstractWidget vanilla, MenuPainter.Bounds bounds, OnPress onPress) {
		super(bounds.x(), bounds.y(), bounds.width(), bounds.height(), element.buttonLabel(), onPress);
		this.element = element;
		this.vanilla = vanilla;
		if (element.action.get() == MenuAction.LINK || element.action.get() == MenuAction.SERVER) {
			setTooltip(Tooltip.create(Component.literal(element.target.get())));
		}
		refresh();
	}

	void refresh() {
		active = vanilla == null ? MenuActions.available(element) : vanilla.active;
	}

	@Override
	protected void drawContents(Gfx graphics, int mouseX, int mouseY, float partialTick) {
		MenuPainter.button(graphics, Minecraft.getInstance().font, element, getX(), getY(), getWidth(), getHeight(), isHovered() || isFocused(), active, alpha);
	}
}
