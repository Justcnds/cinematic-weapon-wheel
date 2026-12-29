package io.github.justcnds.cinematicwheel.client.mixin;

import com.mojang.blaze3d.audio.Channel;
import io.github.justcnds.cinematicwheel.client.state.WheelSoundHelper;
import io.github.justcnds.cinematicwheel.client.state.WheelState;
import io.github.justcnds.cinematicwheel.config.WheelConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;

/**
 * Pure client-side "sound slow-motion" (声音升格) & smooth release time-rebound:
 * - While holding Alt, smoothly lowers world sound pitch (~0.68x) and muffles volume (~0.48x),
 *   creating a tactile slow-motion focus field even on multiplayer servers (zero server packets).
 * - Background music dips gently in volume (~0.55x) without ugly cassette-warp pitch distortion.
 * - The weapon wheel's own UI cues (open / scroll / equip) are explicitly exempted so they stay
 *   razor-crisp in the foreground.
 * - Updating active channels inside updateSource(Camera) runs at render framerate so both the
 *   slow-down dive and the Alt-release time-rebound feel buttery smooth.
 */
@Mixin(SoundEngine.class)
public abstract class SoundSlowMoMixin {
    @Unique
    private static final float MIN_WORLD_PITCH_MULT = 0.68f;
    @Unique
    private static final float MIN_WORLD_VOLUME_MULT = 0.48f;
    @Unique
    private static final float MIN_MUSIC_VOLUME_MULT = 0.55f;

    @Shadow
    private boolean loaded;

    @Shadow
    @Final
    private Map<SoundInstance, ChannelAccess.ChannelHandle> instanceToChannel;

    @Shadow
    protected abstract float calculatePitch(SoundInstance soundInstance);

    @Shadow
    protected abstract float calculateVolume(SoundInstance soundInstance);

    @Unique
    private float cinematicwheel$lastAudioFactor = 0.0f;

    @Unique
    private static float cinematicwheel$getAudioFactor() {
        if (!WheelConfig.get().enableSounds) {
            return 0.0f;
        }
        if (WheelState.isPreviewMode()) {
            return 0.0f;
        }
        return WheelState.clampCompat(WheelState.getEasedProgress(), 0.0f, 1.0f);
    }

    @Unique
    private static boolean cinematicwheel$isExempt(SoundInstance sound) {
        return sound == null || WheelSoundHelper.isWheelUiSound(sound);
    }

    @Inject(method = "calculatePitch", at = @At("RETURN"), cancellable = true)
    private void cinematicwheel$scalePitch(SoundInstance sound, CallbackInfoReturnable<Float> cir) {
        if (cinematicwheel$isExempt(sound)) {
            return;
        }
        float factor = cinematicwheel$getAudioFactor();
        if (factor <= 0.001f) {
            return;
        }
        // Keep background music pitch natural; only pitch-dilate world & gameplay sounds
        if (sound.getSource() == SoundSource.MUSIC) {
            return;
        }
        float pitchMult = Mth.lerp(factor, 1.0f, MIN_WORLD_PITCH_MULT);
        cir.setReturnValue(WheelState.clampCompat(cir.getReturnValueF() * pitchMult, 0.35f, 2.0f));
    }

    @Inject(method = "calculateVolume(Lnet/minecraft/client/resources/sounds/SoundInstance;)F", at = @At("RETURN"), cancellable = true)
    private void cinematicwheel$scaleVolume(SoundInstance sound, CallbackInfoReturnable<Float> cir) {
        if (cinematicwheel$isExempt(sound)) {
            return;
        }
        float factor = cinematicwheel$getAudioFactor();
        if (factor <= 0.001f) {
            return;
        }
        float targetVol = (sound.getSource() == SoundSource.MUSIC) ? MIN_MUSIC_VOLUME_MULT : MIN_WORLD_VOLUME_MULT;
        float volMult = Mth.lerp(factor, 1.0f, targetVol);
        cir.setReturnValue(WheelState.clampCompat(cir.getReturnValueF() * volMult, 0.0f, 1.0f));
    }

    @Inject(method = "updateSource", at = @At("TAIL"))
    private void cinematicwheel$syncActiveChannels(Camera camera, CallbackInfo ci) {
        float factor = cinematicwheel$getAudioFactor();
        boolean returningToZero = (factor <= 0.001f && this.cinematicwheel$lastAudioFactor > 0.001f);
        if (!returningToZero && Math.abs(factor - this.cinematicwheel$lastAudioFactor) < 0.004f) {
            return;
        }
        this.cinematicwheel$lastAudioFactor = (factor <= 0.001f) ? 0.0f : factor;

        if (!this.loaded || this.instanceToChannel.isEmpty()) {
            return;
        }

        for (Map.Entry<SoundInstance, ChannelAccess.ChannelHandle> entry : this.instanceToChannel.entrySet()) {
            SoundInstance instance = entry.getKey();
            if (cinematicwheel$isExempt(instance) || instance.getSound() == null) {
                continue;
            }
            ChannelAccess.ChannelHandle handle = entry.getValue();
            if (handle == null || handle.isStopped()) {
                continue;
            }
            float pitch = this.calculatePitch(instance);
            float volume = this.calculateVolume(instance);
            handle.execute((Channel channel) -> {
                channel.setPitch(pitch);
                channel.setVolume(volume);
            });
        }
    }
}
