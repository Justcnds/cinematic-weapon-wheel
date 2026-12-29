package io.github.justcnds.cinematicwheel.client.mixin;

import io.github.justcnds.cinematicwheel.client.state.WheelState;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * While the weapon wheel is open, locks the player's head/body completely still and routes
 * raw mouse movement into a silky-smooth, heavily damped, low-sensitivity camera parallax
 * offset inside WheelState.
 */
@Mixin(MouseHandler.class)
public abstract class MouseLookMixin {
    @Shadow
    private double accumulatedDX;

    @Shadow
    private double accumulatedDY;

    @Inject(method = "turnPlayer", at = @At("HEAD"), cancellable = true)
    //? if >= 1.20.1 && <= 1.20.4 {
    /*private void cinematicwheel$lockHeadAndSmoothLook(CallbackInfo ci) {
    *///?} else {
    private void cinematicwheel$lockHeadAndSmoothLook(double dt, CallbackInfo ci) {
    //?}
        if (WheelState.isOpen() && !WheelState.isPreviewMode()) {
            double dx = this.accumulatedDX;
            double dy = this.accumulatedDY;
            this.accumulatedDX = 0.0;
            this.accumulatedDY = 0.0;
            if (dx != 0.0 || dy != 0.0) {
                WheelState.addLookInput(dx, dy);
            }
            ci.cancel();
        }
    }
}
