package net.pretupid.client.module.hud;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.pretupid.client.hud.HudPosition;
import net.pretupid.client.hud.TextHudModule;
import net.pretupid.client.setting.BooleanSetting;

public final class ElytraHud extends TextHudModule {
	private final BooleanSetting showSpeed = add(new BooleanSetting("show_speed", true));
	private final BooleanSetting showPitch = add(new BooleanSetting("show_pitch", true));
	private final BooleanSetting showAltitude = add(new BooleanSetting("show_altitude", true));
	private final BooleanSetting showDurability = add(new BooleanSetting("show_durability", true));

	public ElytraHud() {
		super("elytra", "elytra", false, new HudPosition(HudPosition.Anchor.CENTER, 0, HudPosition.Anchor.CENTER, -40));
	}

	@Override
	public boolean visible(Minecraft minecraft) {
		return super.visible(minecraft) && minecraft.player.isFallFlying();
	}

	@Override
	protected String value(Minecraft minecraft, boolean preview) {
		LocalPlayer player = minecraft.player;
		List<String> parts = new ArrayList<>();
		if (showSpeed.enabled()) {
			double speed = player == null ? 32.0 : Math.sqrt(player.distanceToSqr(player.xo, player.yo, player.zo)) * 20.0;
			parts.add(String.format(Locale.ROOT, "%.0f m/s", speed));
		}
		if (showPitch.enabled()) {
			parts.add(String.format(Locale.ROOT, "%.0f°", player == null ? 4f : -player.getXRot()));
		}
		if (showAltitude.enabled()) {
			parts.add("Y " + (player == null ? 120 : player.getBlockY()));
		}
		ItemStack wings = player == null ? ItemStack.EMPTY : player.getItemBySlot(EquipmentSlot.CHEST);
		if (showDurability.enabled() && wings.isDamageableItem()) {
			parts.add(Math.round((wings.getMaxDamage() - wings.getDamageValue()) * 100f / wings.getMaxDamage()) + "%");
		}
		return String.join("  ", parts);
	}
}
