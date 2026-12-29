package io.github.justcnds.cinematicwheel.client.mixin;

//? if >= 26.2 {
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.resources.Identifier;
//?}
import io.github.justcnds.cinematicwheel.client.state.WheelState;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Suppresses Minecraft's full-screen in-wall suffocation block overlay
 * while the cinematic weapon wheel camera is active.
 */
@Mixin(ScreenEffectRenderer.class)
public abstract class ScreenEffectMixin {
    //? if >= 26.2 {
    @Inject(method = "submitBlockSprite", at = @At("HEAD"), cancellable = true)
    private static void cinematicwheel$hideBlockOverlayWhileWheelOpen(
            Identifier texture,
            float u0,
            float u1,
            float v0,
            float v1,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            int color,
            CallbackInfo ci
    ) {
        if (WheelState.getEasedProgress() > 0.0005f) {
            ci.cancel();
        }
    }
    //?} else {
    /*@Inject(method = "renderTex", at = @At("HEAD"), cancellable = true)
    private static void cinematicwheel$hideBlockOverlayWhileWheelOpen(CallbackInfo ci) {
        if (WheelState.getEasedProgress() > 0.0005f) {
            ci.cancel();
        }
    }
    *///?}
}
