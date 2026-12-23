package net.pretupid.client.platform;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;

public final class DynamicTexture {
	private static final Map<Identifier, DynamicTexture> REGISTERED = new HashMap<>();

	private final NativeImage pixels;
	private final TextureResources resources;

	public DynamicTexture(Supplier<String> label, NativeImage pixels) {
		this.pixels = pixels;
		this.resources = TextureResources.from2dImage(label, pixels);
	}

	public static void register(Identifier id, DynamicTexture texture) {
		Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(texture.resources));
		DynamicTexture previous = REGISTERED.put(id, texture);
		if (previous != null && previous != texture) {
			previous.close();
		}
	}

	public static void release(Identifier id) {
		TextureManager textures = Minecraft.getInstance().getTextureManager();
		textures.release(id);
		DynamicTexture texture = REGISTERED.remove(id);
		if (texture != null) {
			texture.close();
		}
	}

	public void upload() {
		if (!resources.texture().isClosed()) {
			pixels.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), resources.texture());
		}
	}

	private void close() {
		resources.close();
		pixels.close();
	}
}
