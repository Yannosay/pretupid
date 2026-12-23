package net.pretupid.client.module.hud;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.pretupid.client.hud.HudModule;
import net.pretupid.client.hud.HudPosition;
import net.pretupid.client.platform.Gfx;
import net.pretupid.client.setting.ColorSetting;

public final class CooldownHud extends HudModule {
	private static final int ROW = 18;
	private static final int MAX_ROWS = 6;
	private static final String WIDEST = "00.0s";

	private static final class Cooldown {
		private final ItemStack stack;
		private float startPercent;
		private int startTick;
		private float percent;
		private float seconds = -1f;

		private Cooldown(ItemStack stack, float percent, int tick) {
			this.stack = stack;
			restart(percent, tick);
		}

		private void restart(float percent, int tick) {
			this.startPercent = percent;
			this.startTick = tick;
			this.percent = percent;
		}

		private void update(float current, int tick) {
			if (current > percent) {
				restart(current, tick);
				return;
			}
			percent = current;
			float progressed = startPercent - current;
			if (progressed > 0f && tick > startTick) {
				seconds = (tick - startTick) / progressed * current / 20f;
			}
		}
	}

	private final ColorSetting textColor = shared(new ColorSetting("value_color", 0xFFFFFFFF));
	private final Map<Item, Cooldown> cooldowns = new LinkedHashMap<>();
	private int ticks;

	public CooldownHud() {
		super("cooldowns", "chorus_fruit", false, new HudPosition(HudPosition.Anchor.CENTER, -60, HudPosition.Anchor.CENTER, 0));
	}

	@Override
	public void onTick(Minecraft minecraft) {
		LocalPlayer player = minecraft.player;
		if (player == null) {
			cooldowns.clear();
			return;
		}
		ticks++;
		Inventory inventory = player.getInventory();
		Map<Item, ItemStack> active = new LinkedHashMap<>();
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack stack = inventory.getItem(i);
			if (!stack.isEmpty() && player.getCooldowns().isOnCooldown(stack)) {
				active.putIfAbsent(stack.getItem(), stack);
			}
		}
		cooldowns.keySet().retainAll(active.keySet());
		active.forEach((item, stack) -> {
			float percent = player.getCooldowns().getCooldownPercent(stack, 0f);
			Cooldown known = cooldowns.get(item);
			if (known == null) {
				cooldowns.put(item, new Cooldown(stack.copyWithCount(1), percent, ticks));
			} else {
				known.update(percent, ticks);
			}
		});
	}

	@Override
	protected void onDisable() {
		cooldowns.clear();
	}

	private List<Cooldown> shown(boolean preview) {
		if (cooldowns.isEmpty() && preview) {
			Cooldown sample = new Cooldown(new ItemStack(Items.ENDER_PEARL), 0.6f, 0);
			sample.seconds = 0.6f;
			return List.of(sample);
		}
		List<Cooldown> list = new ArrayList<>(cooldowns.values());
		return list.size() > MAX_ROWS ? list.subList(0, MAX_ROWS) : list;
	}

	private static String text(Cooldown cooldown) {
		return cooldown.seconds < 0f ? Math.round(cooldown.percent * 100f) + "%" : String.format(Locale.ROOT, "%.1fs", cooldown.seconds);
	}

	@Override
	public boolean visible(Minecraft minecraft) {
		return super.visible(minecraft) && !cooldowns.isEmpty();
	}

	@Override
	public int width(Font font, Minecraft minecraft, boolean preview) {
		return 20 + font.width(WIDEST) + padding() * 2;
	}

	@Override
	public int height(Font font, Minecraft minecraft, boolean preview) {
		return Math.max(1, shown(preview).size()) * ROW - 2 + padding() * 2;
	}

	@Override
	public void render(Gfx graphics, Font font, Minecraft minecraft, boolean preview) {
		drawBackground(graphics, width(font, minecraft, preview), height(font, minecraft, preview));
		int y = padding();
		for (Cooldown cooldown : shown(preview)) {
			graphics.item(cooldown.stack, padding(), y);
			graphics.text(font, text(cooldown), padding() + 20, y + 4, textColor.resolve(), textShadow.enabled());
			y += ROW;
		}
	}
}
