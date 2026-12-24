package net.pretupid.client.platform;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2fStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class Gfx {
	public enum Cursor {
		ARROW,
		POINTING_HAND,
		IBEAM,
		RESIZE_EW,
		RESIZE_NS,
		RESIZE_ALL
	}

	private static final float ENTITY_ROTATION_SCALE = 0.025f;

	private final GuiGraphicsExtractor graphics;

	private Gfx(GuiGraphicsExtractor graphics) {
		this.graphics = graphics;
	}

	public static Gfx of(GuiGraphicsExtractor graphics) {
		return new Gfx(graphics);
	}

	public GuiGraphicsExtractor raw() {
		return graphics;
	}

	public Matrix3x2fStack pose() {
		return graphics.pose();
	}

	public int guiWidth() {
		return graphics.guiWidth();
	}

	public int guiHeight() {
		return graphics.guiHeight();
	}

	public void fill(int x1, int y1, int x2, int y2, int color) {
		graphics.fill(x1, y1, x2, y2, color);
	}

	public void fillGradient(int x1, int y1, int x2, int y2, int top, int bottom) {
		graphics.fillGradient(x1, y1, x2, y2, top, bottom);
	}

	public void text(Font font, String text, int x, int y, int color, boolean shadow) {
		graphics.text(font, text, x, y, color, shadow);
	}

	public void text(Font font, Component text, int x, int y, int color, boolean shadow) {
		graphics.text(font, text, x, y, color, shadow);
	}

	public void text(Font font, FormattedCharSequence text, int x, int y, int color, boolean shadow) {
		graphics.text(font, text, x, y, color, shadow);
	}

	public void blit(Identifier texture, int x, int y, float u, float v, int width, int height, int textureWidth, int textureHeight) {
		graphics.blit(GuiPipeline.TEXTURED, texture, x, y, u, v, width, height, textureWidth, textureHeight);
	}

	public void blit(Identifier texture, int x, int y, float u, float v, int width, int height, int textureWidth, int textureHeight, int color) {
		graphics.blit(GuiPipeline.TEXTURED, texture, x, y, u, v, width, height, textureWidth, textureHeight, color);
	}

	public void blit(Identifier texture, int x, int y, float u, float v, int width, int height, int regionWidth, int regionHeight, int textureWidth, int textureHeight) {
		graphics.blit(GuiPipeline.TEXTURED, texture, x, y, u, v, width, height, regionWidth, regionHeight, textureWidth, textureHeight);
	}

	public void blit(Identifier texture, int x, int y, float u, float v, int width, int height, int regionWidth, int regionHeight, int textureWidth, int textureHeight, int color) {
		graphics.blit(GuiPipeline.TEXTURED, texture, x, y, u, v, width, height, regionWidth, regionHeight, textureWidth, textureHeight, color);
	}

	public void blit(Identifier texture, int x1, int y1, int x2, int y2, float u1, float u2, float v1, float v2) {
		graphics.blit(texture, x1, y1, x2, y2, u1, u2, v1, v2);
	}

	public void blitSprite(Identifier sprite, int x, int y, int width, int height, int color) {
		graphics.blitSprite(GuiPipeline.TEXTURED, sprite, x, y, width, height, color);
	}

	public void item(ItemStack stack, int x, int y) {
		graphics.item(stack, x, y);
	}

	public void entity(LivingEntity entity, int x1, int y1, int x2, int y2, int size, float yOffset, float mouseX, float mouseY) {
		EntityRenderState state = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(entity).createRenderState(entity, 1f);
		state.shadowPieces.clear();
		state.outlineColor = 0;
		if (state instanceof LivingEntityRenderState living) {
			living.boundingBoxWidth /= living.scale;
			living.boundingBoxHeight /= living.scale;
			living.eyeHeight /= living.scale;
			living.scale = 1f;
		}
		float translateY = state.boundingBoxHeight / 2f + yOffset;
		float centerX = (x1 + x2) / 2f;
		float centerY = (y1 + y2) / 2f + (translateY - state.eyeHeight) * size;
		float turn = (float) Math.atan((centerX - mouseX) * ENTITY_ROTATION_SCALE);
		float tilt = (float) Math.atan((centerY - mouseY) * ENTITY_ROTATION_SCALE);
		Quaternionf pitch = new Quaternionf().rotateX((float) Math.toRadians(tilt * 20f));
		Quaternionf rotation = new Quaternionf().rotateZ((float) Math.PI).mul(pitch);
		if (state instanceof LivingEntityRenderState living) {
			living.bodyRot = 180f + turn * 20f;
			living.yRot = turn * 20f;
			living.xRot = living.pose == Pose.FALL_FLYING ? 0f : -tilt * 20f;
		}
		graphics.entity(state, size, new Vector3f(0f, translateY, 0f), rotation, pitch, x1, y1, x2, y2);
	}

	public void enableScissor(int x1, int y1, int x2, int y2) {
		graphics.enableScissor(x1, y1, x2, y2);
	}

	public void disableScissor() {
		graphics.disableScissor();
	}

	public void nextStratum() {
		graphics.nextStratum();
	}

	public void cursor(Cursor cursor) {
		graphics.requestCursor(switch (cursor) {
			case ARROW -> CursorTypes.ARROW;
			case POINTING_HAND -> CursorTypes.POINTING_HAND;
			case IBEAM -> CursorTypes.IBEAM;
			case RESIZE_EW -> CursorTypes.RESIZE_EW;
			case RESIZE_NS -> CursorTypes.RESIZE_NS;
			case RESIZE_ALL -> CursorTypes.RESIZE_ALL;
		});
	}

	public void mobEffect(Holder<MobEffect> effect, int x, int y, int width, int height, int color) {
		blitSprite(Platform.mobEffectSprite(effect), x, y, width, height, color);
	}
}
