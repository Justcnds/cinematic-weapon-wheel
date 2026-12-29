package io.github.justcnds.cinematicwheel.client.mixin;

import io.github.justcnds.cinematicwheel.client.state.WheelState;
import io.github.justcnds.cinematicwheel.config.WheelConfig;
import net.minecraft.client.Camera;
//? if < 26.1 {
/*import net.minecraft.client.renderer.GameRenderer;
*///?}
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Smoothly blends the camera FOV to the configured cinematic FOV (default 40 degrees)
 * while the weapon wheel is open, giving every player identical framing regardless of
 * their normal FOV setting.
 */
//? if >= 26.1 {
@Mixin(Camera.class)
public abstract class FovLockMixin {
    @Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
    private void cinematicwheel$blendToFixedFov(float partialTicks, CallbackInfoReturnable<Float> cir) {
        float p = WheelState.getEasedProgress();
        if (p <= 0.005f) return;

        float originalFov = cir.getReturnValueF();
        float targetFov = WheelConfig.get().targetFov;
        float blended = Mth.lerp(p, originalFov, targetFov);
        cir.setReturnValue(blended);
    }
}
//?} elif <= 1.21.1 {
/*@Mixin(GameRenderer.class)
public abstract class FovLockMixin {
    // Actual 1.20.x and 1.21.1 GameRenderer.getFov(Camera,F,Z) returns double.
    @Inject(method = "getFov(Lnet/minecraft/client/Camera;FZ)D", at = @At("RETURN"), cancellable = true)
    private void cinematicwheel$blendToFixedFov(Camera camera, float partialTicks, boolean useFovSetting, CallbackInfoReturnable<Double> cir) {
        float p = WheelState.getEasedProgress();
        if (p <= 0.005f) return;

        double originalFov = cir.getReturnValueD();
        double targetFov = WheelConfig.get().targetFov;
        double blended = Mth.lerp((double) p, originalFov, targetFov);
        cir.setReturnValue(blended);
    }
}
*///?} else {
/*@Mixin(GameRenderer.class)
public abstract class FovLockMixin {
    @Inject(method = "getFov(Lnet/minecraft/client/Camera;FZ)F", at = @At("RETURN"), cancellable = true)
    private void cinematicwheel$blendToFixedFov(Camera camera, float partialTicks, boolean useFovSetting, CallbackInfoReturnable<Float> cir) {
        float p = WheelState.getEasedProgress();
        if (p <= 0.005f) return;

        float originalFov = cir.getReturnValueF();
        float targetFov = WheelConfig.get().targetFov;
        float blended = Mth.lerp(p, originalFov, targetFov);
        cir.setReturnValue(blended);
    }
}
*///?}
