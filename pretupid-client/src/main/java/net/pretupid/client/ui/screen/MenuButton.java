package net.pretupid.client.ui.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.pretupid.client.PretupidClient;
import net.pretupid.client.menu.MenuAction;
import net.pretupid.client.menu.MenuElement;
import net.pretupid.client.menu.MenuPainter;
import net.pretupid.client.platform.Gfx;
import net.pretupid.client.platform.PlatformButton;
import net.pretupid.client.ui.Draw;

final class MenuButton extends PlatformButton {
	private final MenuElement element;
	private final AbstractWidget vanilla;
	private final int offsetX;
	private final int offsetY;
	private final int innerWidth;
	private final int innerHeight;

	MenuButton(MenuElement element, AbstractWidget vanilla, MenuPainter.Bounds bounds, OnPress onPress) {
		this(element, vanilla, bounds, bounds.envelope(element.turn()), onPress);
	}

	private MenuButton(MenuElement element, AbstractWidget vanilla, MenuPainter.Bounds bounds, MenuPainter.Bounds area, OnPress onPress) {
		super(area.x(), area.y(), area.width(), area.height(), label(element), onPress);
		this.offsetX = bounds.x() - area.x();
		this.offsetY = bounds.y() - area.y();
		this.innerWidth = bounds.width();
		this.innerHeight = bounds.height();
		this.element = element;
		this.vanilla = vanilla;
		if (element.action.get() == MenuAction.LINK || element.action.get() == MenuAction.SERVER) {
			setTooltip(Tooltip.create(Component.literal(element.target.get())));
		}
		refresh();
	}

	private static Component label(MenuElement element) {
		return element.type() == MenuElement.Type.BUTTON ? element.buttonLabel() : element.action.get().label();
	}

	void refresh() {
		active = vanilla == null ? MenuActions.available(element) : vanilla.active;
	}

	private MenuPainter.Bounds inner() {
		return new MenuPainter.Bounds(getX() + offsetX, getY() + offsetY, innerWidth, innerHeight);
	}

	@Override
	public boolean isMouseOver(double mouseX, double mouseY) {
		return super.isMouseOver(mouseX, mouseY) && inner().contains(mouseX, mouseY, element.turn());
	}

	@Override
	protected void drawContents(Gfx graphics, int mouseX, int mouseY, float partialTick) {
		MenuPainter.Bounds inner = inner();
		if (element.type() != MenuElement.Type.BUTTON) {
			if (isFocused()) {
				graphics.pose().pushMatrix();
				MenuPainter.turn(graphics, element.turn(), inner.centerX(), inner.centerY());
				Draw.border(graphics, inner.x() - 1, inner.y() - 1, inner.width() + 2, inner.height() + 2, 0xFFFFFFFF);
				graphics.pose().popMatrix();
			}
			return;
		}
		boolean animated = PretupidClient.get().settings().animations.enabled();
		element.updateHover(active && isHovered() && inner.contains(mouseX + 0.5, mouseY + 0.5, element.turn()), animated);
		MenuPainter.button(graphics, Minecraft.getInstance().font, element, inner, isFocused(), active, alpha, animated);
	}
}
