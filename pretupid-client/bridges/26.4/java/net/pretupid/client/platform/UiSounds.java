package net.pretupid.client.platform;

import static net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI;

import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;

public final class UiSounds {
	private static final float DEFAULT_VOLUME = 0.25f;

	private UiSounds() {
	}

	public static SimpleSoundInstance of(SoundEvent sound, float pitch, float volume) {
		return forUI(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound), pitch, volume);
	}

	public static SimpleSoundInstance of(Holder<SoundEvent> sound, float pitch, float volume) {
		return forUI(sound, pitch, volume);
	}

	public static SimpleSoundInstance of(Holder<SoundEvent> sound, float pitch) {
		return forUI(sound, pitch, DEFAULT_VOLUME);
	}
}
