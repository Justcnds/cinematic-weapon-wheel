package io.github.justcnds.cinematicwheel.client.mixin;

import io.github.justcnds.cinematicwheel.client.gui.InventoryWheelOverlay;
import io.github.justcnds.cinematicwheel.client.state.WheelSoundHelper;
import io.github.justcnds.cinematicwheel.client.state.WheelState;
import net.minecraft.client.MouseHandler;
//? if >= 1.21.10 {
import net.minecraft.client.input.MouseButtonInfo;
//?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Intercepts mouse wheel scroll while the weapon wheel is open, and intercepts
 * mouse button clicks while the Hold-Alt inventory preset editor overlay is active
 * (ahead of CreativeModeInventoryScreen / AbstractRecipeBookScreen / SlotWidget).
 */
@Mixin(MouseHandler.class)
public abstract class MouseScrollMixin {
    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void cinematicwheel$onScroll(long window, double horizontal, double vertical, CallbackInfo ci) {
        if (!WheelState.isOpen()) return;
        if (Math.abs(vertical) > 0.001) {
            int steps = vertical > 0 ? -1 : 1;
            WheelState.scrollSelection(steps);
            WheelSoundHelper.playScrollTick();
            ci.cancel();
        }
    }

    //? if >= 1.21.10 {
    @Inject(method = "onButton", at = @At("HEAD"), cancellable = true)
    private void cinematicwheel$onButton(long window, MouseButtonInfo buttonInfo, int action, CallbackInfo ci) {
        if (!InventoryWheelOverlay.isOverlayActive()) return;
        //? if >= 26.4 {
        boolean isLeft = buttonInfo.isLeftMouse();
        //?} else {
        /*boolean isLeft = buttonInfo.button() == 0;
        *///?}
        if (action == 1) { // Press
            if (InventoryWheelOverlay.handleMousePress(isLeft)) {
                ci.cancel();
            }
        } else if (action == 0) { // Release
            InventoryWheelOverlay.handleMouseRelease(isLeft);
            ci.cancel();
        }
    }
    //?} else {
    /*@Inject(method = "onPress", at = @At("HEAD"), cancellable = true)
    private void cinematicwheel$onButton(long window, int button, int action, int modifiers, CallbackInfo ci) {
        if (!InventoryWheelOverlay.isOverlayActive()) return;
        if (action == 1) { // Press
            if (InventoryWheelOverlay.handleMousePress(button == 0)) {
                ci.cancel();
            }
        } else if (action == 0) { // Release
            InventoryWheelOverlay.handleMouseRelease(button == 0);
            ci.cancel();
        }
    }
    *///?}
}
