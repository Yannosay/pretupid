package net.pretupid.client.platform;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public abstract class PlatformScreen extends Screen {
	protected PlatformScreen(Component title) {
		super(title);
	}

	@Override
	public final void extractRenderState(GuiGraphicsExtractor graphics) {
		renderScreen(Gfx.of(graphics), graphics.mouseX(), graphics.mouseY(), graphics.partialTicks());
	}

	@Override
	public final void extractBackground(GuiGraphicsExtractor graphics) {
		renderScreenBackground(Gfx.of(graphics), graphics.mouseX(), graphics.mouseY(), graphics.partialTicks());
	}

	protected abstract void renderScreen(Gfx graphics, int mouseX, int mouseY, float partialTick);

	protected void renderScreenBackground(Gfx graphics, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(graphics.raw());
	}

	protected void drawPanorama(Gfx graphics, float partialTick) {
		extractPanorama(graphics.raw());
	}

	protected void drawBlurredBackground(Gfx graphics) {
		extractBlurredBackground(graphics.raw());
	}
}
