package io.github.justcnds.cinematicwheel.client.state;

import io.github.justcnds.cinematicwheel.config.WheelConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvents;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Subtle vanilla-friendly audio cues for wheel open, sector scroll tick, and equip.
 * Tracks its own SoundInstance objects so SoundSlowMoMixin keeps wheel UI cues crisp
 * while world sounds pitch-down and muffle around the player.
 */
public final class WheelSoundHelper {
    private static final Set<SoundInstance> WHEEL_UI_SOUNDS =
            Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));

    private WheelSoundHelper() {}

    public static boolean isWheelUiSound(SoundInstance sound) {
        return sound != null && WHEEL_UI_SOUNDS.contains(sound);
    }

    private static void playExempt(SimpleSoundInstance instance) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getSoundManager() != null) {
            WHEEL_UI_SOUNDS.add(instance);
            mc.getSoundManager().play(instance);
        }
    }

    public static void playOpen() {
        if (!WheelConfig.get().enableSounds) return;
        //? if >= 26.4 || <= 1.20.4 {
        playExempt(SimpleSoundInstance.forUI(SoundEvents.ARMOR_EQUIP_GENERIC, 1.35f, 0.35f));
        //?} else {
        /*playExempt(SimpleSoundInstance.forUI(SoundEvents.ARMOR_EQUIP_GENERIC.value(), 1.35f, 0.35f));
        *///?}
    }

    public static void playScrollTick() {
        if (!WheelConfig.get().enableSounds) return;
        //? if >= 26.4 {
        playExempt(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.65f, 0.22f));
        //?} else {
        /*playExempt(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.65f, 0.22f));
        *///?}
    }

    public static void playEquip() {
        if (!WheelConfig.get().enableSounds) return;
        //? if >= 26.4 || <= 1.20.4 {
        playExempt(SimpleSoundInstance.forUI(SoundEvents.ARMOR_EQUIP_IRON, 1.15f, 0.42f));
        //?} else {
        /*playExempt(SimpleSoundInstance.forUI(SoundEvents.ARMOR_EQUIP_IRON.value(), 1.15f, 0.42f));
        *///?}
    }
}
