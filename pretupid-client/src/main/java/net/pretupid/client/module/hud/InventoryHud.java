package net.pretupid.client.module.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.pretupid.client.hud.HudModule;
import net.pretupid.client.hud.HudPosition;
import net.pretupid.client.platform.Gfx;
import net.pretupid.client.setting.BooleanSetting;
import net.pretupid.client.setting.ColorSetting;
import net.pretupid.client.ui.Draw;

public final class InventoryHud extends HudModule {
	private static final int COLUMNS = 9;
	private static final int ROWS = 3;
	private static final int CELL = 18;

	private final BooleanSetting showCounts = add(new BooleanSetting("show_counts", true));
	private final BooleanSetting hideWhenEmpty = add(new BooleanSetting("hide_empty", true));
	private final ColorSetting countColor = shared(new ColorSetting("value_color", 0xFFFFFFFF));

	public InventoryHud() {
		super("inventory", "chest_minecart", false, new HudPosition(HudPosition.Anchor.END, 4, HudPosition.Anchor.CENTER, 0));
	}

	private static ItemStack stack(Minecraft minecraft, int index) {
		return minecraft.player == null ? ItemStack.EMPTY : minecraft.player.getInventory().getItem(Inventory.getSelectionSize() + index);
	}

	private static boolean empty(Minecraft minecraft) {
		for (int i = 0; i < COLUMNS * ROWS; i++) {
			if (!stack(minecraft, i).isEmpty()) {
				return false;
			}
		}
		return true;
	}

	@Override
	public boolean visible(Minecraft minecraft) {
		return super.visible(minecraft) && !(hideWhenEmpty.enabled() && empty(minecraft));
	}

	@Override
	public int width(Font font, Minecraft minecraft, boolean preview) {
		return COLUMNS * CELL - 2 + padding() * 2;
	}

	@Override
	public int height(Font font, Minecraft minecraft, boolean preview) {
		return ROWS * CELL - 2 + padding() * 2;
	}

	@Override
	public void render(Gfx graphics, Font font, Minecraft minecraft, boolean preview) {
		drawBackground(graphics, width(font, minecraft, preview), height(font, minecraft, preview));
		boolean sample = preview && empty(minecraft);
		for (int i = 0; i < COLUMNS * ROWS; i++) {
			ItemStack stack = sample ? sample(i) : stack(minecraft, i);
			if (stack.isEmpty()) {
				continue;
			}
			int x = padding() + i % COLUMNS * CELL;
			int y = padding() + i / COLUMNS * CELL;
			graphics.item(stack, x, y);
			if (stack.isDamageableItem() && stack.isDamaged()) {
				graphics.fill(x + 2, y + 13, x + 15, y + 15, 0xFF000000);
				graphics.fill(x + 2, y + 13, x + 2 + stack.getBarWidth(), y + 14, 0xFF000000 | stack.getBarColor());
			}
			if (showCounts.enabled() && stack.getCount() > 1) {
				Component count = Component.literal(Integer.toString(stack.getCount()));
				graphics.nextStratum();
				Draw.scaled(graphics, font, count, x + 17 - font.width(count) * 0.8f, y + 10, 0.8f, countColor.resolve(), true);
			}
		}
	}

	private static ItemStack sample(int index) {
		return switch (index) {
			case 0 -> new ItemStack(Items.OAK_LOG, 48);
			case 1 -> new ItemStack(Items.COBBLESTONE, 64);
			case 10 -> new ItemStack(Items.COOKED_BEEF, 23);
			case 14 -> new ItemStack(Items.ENDER_PEARL, 12);
			default -> ItemStack.EMPTY;
		};
	}
}
