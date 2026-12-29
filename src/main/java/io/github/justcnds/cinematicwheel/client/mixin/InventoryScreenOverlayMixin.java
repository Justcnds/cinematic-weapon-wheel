package io.github.justcnds.cinematicwheel.client.mixin;

import io.github.justcnds.cinematicwheel.client.gui.InventoryWheelOverlay;
import net.minecraft.client.gui.GuiGraphicsExtractor;
//? if >= 26.4 {
import net.minecraft.client.gui.components.inventory.SlotWidget;
//?} else {
/*import net.minecraft.world.inventory.Slot;
*///?}
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
//? if >= 1.21.3 {
import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen;
//?}
//? if >= 1.21.10 {
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
//?}
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hooks AbstractContainerScreen to render and handle the Hold-Alt 4-preset wheel editor overlay.
 */
@Mixin(AbstractContainerScreen.class)
public abstract class InventoryScreenOverlayMixin {
    @Shadow protected int leftPos;
    @Shadow protected int topPos;
    @Shadow @Final protected int imageWidth;
    @Shadow @Final protected int imageHeight;

    //? if >= 26.4 {
    @Shadow
    protected abstract SlotWidget getHoveredSlot();

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void cinematicwheel$renderInventoryWheelOverlay(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        if ((Object) this instanceof AbstractRecipeBookScreen<?>) {
            return;
        }
        var hw = this.getHoveredSlot();
        InventoryWheelOverlay.captureContainerContext(
                (AbstractContainerScreen<?>) (Object) this,
                graphics,
                this.leftPos,
                this.topPos,
                this.imageWidth,
                this.imageHeight,
                hw != null ? hw.slot() : null
        );
    }
    //?} elif >= 1.21.3 {
    /*@Shadow protected Slot hoveredSlot;

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void cinematicwheel$renderInventoryWheelOverlay(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
        if ((Object) this instanceof AbstractRecipeBookScreen<?>) {
            return;
        }
        InventoryWheelOverlay.captureContainerContext(
                (AbstractContainerScreen<?>) (Object) this,
                graphics,
                this.leftPos,
                this.topPos,
                this.imageWidth,
                this.imageHeight,
                this.hoveredSlot
        );
    }
    *///?} else {
    /*@Shadow protected Slot hoveredSlot;

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void cinematicwheel$renderInventoryWheelOverlay(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
        InventoryWheelOverlay.captureContainerContext(
                (AbstractContainerScreen<?>) (Object) this,
                graphics,
                this.leftPos,
                this.topPos,
                this.imageWidth,
                this.imageHeight,
                this.hoveredSlot
        );
    }
    *///?}

    //? if >= 1.21.10 {
    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void cinematicwheel$handleInventoryWheelKey(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
        if (InventoryWheelOverlay.handleKeyPressed(event.key())) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void cinematicwheel$handleInventoryWheelClick(
            MouseButtonEvent event,
            boolean doubleClick,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (InventoryWheelOverlay.handleMouseClicked(event.x(), event.y(), event.button())) {
            cir.setReturnValue(true);
        }
    }
    //?} else {
    /*@Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void cinematicwheel$handleInventoryWheelKey(int keyCode, int scanCode, int modifiers, CallbackInfoReturnable<Boolean> cir) {
        if (InventoryWheelOverlay.handleKeyPressed(keyCode)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void cinematicwheel$handleInventoryWheelClick(
            double mouseX,
            double mouseY,
            int button,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (InventoryWheelOverlay.handleMouseClicked(mouseX, mouseY, button)) {
            cir.setReturnValue(true);
        }
    }
    *///?}

    @Inject(method = "removed", at = @At("HEAD"))
    private void cinematicwheel$resetOverlayOnClose(CallbackInfo ci) {
        InventoryWheelOverlay.reset();
    }
}
