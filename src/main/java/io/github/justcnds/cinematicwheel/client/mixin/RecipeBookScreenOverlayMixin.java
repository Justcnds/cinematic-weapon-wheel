package io.github.justcnds.cinematicwheel.client.mixin;

import io.github.justcnds.cinematicwheel.client.gui.InventoryWheelOverlay;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
//? if >= 1.21.3 {
import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen;
//?}
//? if >= 1.21.10 {
import net.minecraft.client.input.KeyEvent;
//?}
import net.minecraft.world.inventory.RecipeBookMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hooks AbstractRecipeBookScreen (Survival/Adventure InventoryScreen, CraftingScreen, FurnaceScreen, etc.)
 * because it overrides extractRenderState and keyPressed instead of delegating to AbstractContainerScreen.
 */
//? if >= 1.21.3 {
@Mixin(AbstractRecipeBookScreen.class)
public abstract class RecipeBookScreenOverlayMixin extends AbstractContainerScreen<RecipeBookMenu> {
    protected RecipeBookScreenOverlayMixin() {
        super(null, null, null);
    }
//?} else {
/*public abstract class RecipeBookScreenOverlayMixin {
*///?}

    //? if >= 26.4 {
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void cinematicwheel$renderOverlayOnRecipeBookScreen(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        var hw = this.getHoveredSlot();
        InventoryWheelOverlay.render(
                this,
                graphics,
                this.leftPos,
                this.topPos,
                this.imageWidth,
                this.imageHeight,
                hw != null ? hw.slot() : null,
                graphics.mouseX(),
                graphics.mouseY()
        );
    }
    //?} elif >= 1.21.3 {
    /*@Inject(method = "extractRenderState", at = @At("TAIL"))
    private void cinematicwheel$renderOverlayOnRecipeBookScreen(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
        InventoryWheelOverlay.render(
                this,
                graphics,
                this.leftPos,
                this.topPos,
                this.imageWidth,
                this.imageHeight,
                this.hoveredSlot,
                mouseX,
                mouseY
        );
    }
    *///?}

    //? if >= 1.21.10 {
    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void cinematicwheel$handlePresetKeyOnRecipeBookScreen(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
        if (InventoryWheelOverlay.handleKeyPressed(event.key())) {
            cir.setReturnValue(true);
        }
    }
    //?} elif >= 1.21.3 {
    /*@Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void cinematicwheel$handlePresetKeyOnRecipeBookScreen(int keyCode, int scanCode, int modifiers, CallbackInfoReturnable<Boolean> cir) {
        if (InventoryWheelOverlay.handleKeyPressed(keyCode)) {
            cir.setReturnValue(true);
        }
    }
    *///?}
}
