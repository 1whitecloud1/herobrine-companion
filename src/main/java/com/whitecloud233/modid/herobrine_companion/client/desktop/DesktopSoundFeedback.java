package com.whitecloud233.modid.herobrine_companion.client.desktop;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/**
 * Restrained UI sound cues bridging the desktop pet and Minecraft's sound engine,
 * strictly gated by {@link DesktopPetOptions#soundEnabled()}.
 */
public final class DesktopSoundFeedback {
    private DesktopSoundFeedback() { }

    public static void play(DesktopPetActions.SoundCue cue) {
        if (cue == null || !DesktopPetSettings.get().soundEnabled()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getSoundManager() == null) return;
        Runnable trigger = () -> {
            if (!DesktopPetSettings.get().soundEnabled()) return;
            SoundEvent event;
            float pitch;
            float volume;
            switch (cue) {
                case CROSSING -> {
                    event = SoundEvents.ENDERMAN_TELEPORT;
                    pitch = 0.72F;
                    volume = 0.22F;
                }
                case KNOCK -> {
                    event = SoundEvents.NOTE_BLOCK_HAT.get();
                    pitch = 1.45F;
                    volume = 0.16F;
                }
                case RIFT -> {
                    event = SoundEvents.CHORUS_FRUIT_TELEPORT;
                    pitch = 0.62F;
                    volume = 0.15F;
                }
                case JOURNAL_WRITE -> {
                    event = SoundEvents.UI_TOAST_IN;
                    pitch = 1.18F;
                    volume = 0.22F;
                }
                case WORLD_ALERT -> {
                    event = SoundEvents.NOTE_BLOCK_BELL.value();
                    pitch = 0.58F;
                    volume = 0.22F;
                }
                default -> { return; }
            }
            mc.getSoundManager().play(SimpleSoundInstance.forUI(event, pitch, volume));
        };
        if (mc.isSameThread()) trigger.run();
        else mc.execute(trigger);
    }
}
