package net.pretupid.client.module.visual;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.pretupid.client.module.Category;
import net.pretupid.client.module.Module;
import net.pretupid.client.setting.NumberSetting;

public final class HeldItemModule extends Module {
	private static final float ANCHOR_X = 0.56f;
	private static final float ANCHOR_Y = -0.52f;
	private static final float ANCHOR_Z = -0.72f;

	private final NumberSetting mainScale = add(new NumberSetting("main_scale", 100, 30, 150, 5, "%"));
	private final NumberSetting offScale = add(new NumberSetting("off_scale", 100, 30, 150, 5, "%"));
	private final NumberSetting horizontal = add(new NumberSetting("horizontal", 0, -50, 50, 5, "%"));
	private final NumberSetting vertical = add(new NumberSetting("vertical", 0, -50, 50, 5, "%"));
	private final NumberSetting depth = add(new NumberSetting("depth", 0, -50, 50, 5, "%"));

	public HeldItemModule() {
		super("held_item", Category.VISUAL, "iron_sword", false);
	}

	public void transform(PoseStack poseStack, InteractionHand hand) {
		Minecraft minecraft = Minecraft.getInstance();
		if (!isEnabled() || minecraft.player == null) {
			return;
		}
		boolean mainHand = hand == InteractionHand.MAIN_HAND;
		float side = mainHand == (minecraft.player.getMainArm() == HumanoidArm.RIGHT) ? 1f : -1f;
		float scale = (mainHand ? mainScale : offScale).floatValue() / 100f;
		poseStack.translate(
			side * (ANCHOR_X + horizontal.floatValue() / 100f),
			ANCHOR_Y + vertical.floatValue() / 100f,
			ANCHOR_Z - depth.floatValue() / 100f);
		poseStack.scale(scale, scale, scale);
		poseStack.translate(-side * ANCHOR_X, -ANCHOR_Y, -ANCHOR_Z);
	}
}
