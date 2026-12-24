package net.pretupid.client.ui.screen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.pretupid.client.menu.MenuElement;
import net.pretupid.client.menu.MenuLayout;
import net.pretupid.client.menu.MenuPainter;

final class FreeCorner {
	private static final int MARGIN = 6;
	private static final int BOTTOM = 14;
	private static final int GAP = 4;

	private FreeCorner() {
	}

	static void settle(MenuLayout layout, Font font, int width, int height) {
		layout.takeUnplaced().ifPresent(element -> place(element, layout, font, width, height));
	}

	static void place(MenuElement element, MenuLayout layout, Font font, int width, int height) {
		List<MenuPainter.Bounds> taken = new ArrayList<>();
		for (MenuElement other : layout.elements()) {
			MenuPainter.Bounds area = MenuPainter.bounds(other, font, width, height, TitleMenu.iconCount()).envelope(other.turn());
			boolean backdrop = other.type() == MenuElement.Type.BOX || area.width() > width / 2 && area.height() > height / 2;
			if (other != element && !backdrop) {
				taken.add(area);
			}
		}
		MenuPainter.Bounds bounds = MenuPainter.bounds(element, font, width, height, TitleMenu.iconCount());
		MenuPainter.Bounds area = bounds.envelope(element.turn());
		int[] spot = find(area.width(), area.height(), width, height, taken);
		MenuPainter.place(element, spot[0] + bounds.x() - area.x(), spot[1] + bounds.y() - area.y(), bounds, width, height);
	}

	static int[] find(int w, int h, int width, int height, List<MenuPainter.Bounds> taken) {
		int right = width - MARGIN - w;
		int bottom = height - BOTTOM - h;
		for (int[] corner : new int[][] {{MARGIN, MARGIN}, {right, MARGIN}, {right, bottom}, {MARGIN, bottom}}) {
			if (taken.stream().noneMatch(area -> clashes(area, corner[0], corner[1], w, h))) {
				return corner;
			}
		}
		int y = MARGIN;
		for (MenuPainter.Bounds area : taken.stream().sorted(Comparator.comparingInt(MenuPainter.Bounds::y)).toList()) {
			if (clashes(area, MARGIN, y, w, h)) {
				y = area.bottom() + GAP;
			}
		}
		return new int[] {MARGIN, Math.min(y, Math.max(0, height - h))};
	}

	static boolean clashes(MenuPainter.Bounds area, int x, int y, int w, int h) {
		return area.x() < x + w && area.right() > x && area.y() < y + h && area.bottom() > y;
	}
}
