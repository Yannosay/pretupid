package net.pretupid.client.module.hud;

import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.pretupid.client.hud.HudPosition;
import net.pretupid.client.hud.TextHudModule;
import net.pretupid.client.setting.NumberSetting;
import net.pretupid.client.ui.Theme;

public final class TntTimerHud extends TextHudModule {
	private static final int SAMPLE_FUSE = 48;
	private static final int DANGER_FUSE = 20;

	private final NumberSetting range = add(new NumberSetting("range", 16, 4, 48, 2, " m"));
	private int fuse = -1;

	public TntTimerHud() {
		super("tnt_timer", "tnt_minecart", false, new HudPosition(HudPosition.Anchor.CENTER, 0, HudPosition.Anchor.CENTER, -20));
	}

	@Override
	public void onTick(Minecraft minecraft) {
		fuse = -1;
		if (minecraft.level == null || minecraft.player == null) {
			return;
		}
		double limit = range.floatValue() * range.floatValue();
		for (Entity entity : minecraft.level.entitiesForRendering()) {
			if (entity instanceof PrimedTnt tnt && tnt.getFuse() >= 0 && tnt.distanceToSqr(minecraft.player) <= limit && (fuse < 0 || tnt.getFuse() < fuse)) {
				fuse = tnt.getFuse();
			}
		}
	}

	@Override
	public boolean visible(Minecraft minecraft) {
		return super.visible(minecraft) && fuse >= 0;
	}

	@Override
	protected String value(Minecraft minecraft, boolean preview) {
		return String.format(Locale.ROOT, "%.1fs", (fuse < 0 ? SAMPLE_FUSE : fuse) / 20f);
	}

	@Override
	protected int valueColor(Minecraft minecraft, boolean preview) {
		return fuse >= 0 && fuse <= DANGER_FUSE ? Theme.danger() : super.valueColor(minecraft, preview);
	}
}
