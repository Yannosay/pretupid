package net.pretupid.client.mixin.platform;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.world.InteractionHand;
import net.pretupid.client.PretupidClient;
import net.pretupid.client.module.visual.HeldItemModule;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class HeldItemRendererMixin {
	@Inject(method = "submitArmWithItem", at = @At("HEAD"))
	private void pretupid$placeHeldItem(CallbackInfo ci, @Local(argsOnly = true) PoseStack poseStack, @Local(argsOnly = true) InteractionHand hand) {
		poseStack.pushPose();
		PretupidClient client = PretupidClient.getOrNull();
		if (client != null) {
			client.modules().get(HeldItemModule.class).transform(poseStack, hand);
		}
	}

	@Inject(method = "submitArmWithItem", at = @At("RETURN"))
	private void pretupid$restoreHeldItem(CallbackInfo ci, @Local(argsOnly = true) PoseStack poseStack) {
		poseStack.popPose();
	}
}
