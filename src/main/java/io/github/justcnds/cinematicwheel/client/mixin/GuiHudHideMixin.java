package io.github.justcnds.cinematicwheel.client.mixin;

//? if (fabric && < 1.21.8) || (!fabric && <= 1.20.4) {
/*import io.github.justcnds.cinematicwheel.client.render.WheelOverlayRenderer;
import io.github.justcnds.cinematicwheel.client.state.WheelState;
//? if >= 1.21 {
import net.minecraft.client.DeltaTracker;
//?}
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
*///?}
import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Gui.class)
public abstract class GuiHudHideMixin {
    //? if (fabric && < 1.21.8) || (!fabric && <= 1.20.4) {
    /*@Unique
    private boolean cinematicwheel$pushedHotbarSlide = false;

    //? if >= 1.21 {
    @Inject(method = "render", at = @At("TAIL"))
    private void cinematicwheel$renderWheelOverlay(GuiGraphics graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        WheelOverlayRenderer.extract(graphics);
    }

    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
    private void cinematicwheel$hideCrosshair(GuiGraphics graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        if (WheelState.isOpen() || WheelState.getHudReturnProgress() <= 0.001f) {
            ci.cancel();
        }
    }

    @Inject(method = "renderHotbarAndDecorations", at = @At("HEAD"), cancellable = true)
    private void cinematicwheel$hideOrSlideHotbarHead(GuiGraphics graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        this.cinematicwheel$pushedHotbarSlide = false;
        if (WheelState.isOpen()) {
            ci.cancel();
            return;
        }
        float ret = WheelState.getHudReturnProgress();
        if (ret <= 0.001f) {
            ci.cancel();
            return;
        }
        if (ret < 0.999f) {
            float ease = WheelState.getHudReturnEased();
            float slideY = (1.0f - ease) * 52.0f;
            graphics.pose().pushPose();
            graphics.pose().translate(0.0f, slideY, 0.0f);
            this.cinematicwheel$pushedHotbarSlide = true;
        }
    }

    @Inject(method = "renderHotbarAndDecorations", at = @At("RETURN"))
    private void cinematicwheel$hideOrSlideHotbarReturn(GuiGraphics graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        if (this.cinematicwheel$pushedHotbarSlide) {
            graphics.pose().popPose();
            this.cinematicwheel$pushedHotbarSlide = false;
        }
    }
    //?} elif >= 1.20.6 {
    @Inject(method = "render", at = @At("TAIL"))
    private void cinematicwheel$renderWheelOverlay(GuiGraphics graphics, float partialTick, CallbackInfo ci) {
        WheelOverlayRenderer.extract(graphics);
    }

    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
    private void cinematicwheel$hideCrosshair(GuiGraphics graphics, float partialTick, CallbackInfo ci) {
        if (WheelState.isOpen() || WheelState.getHudReturnProgress() <= 0.001f) {
            ci.cancel();
        }
    }

    @Inject(method = "renderHotbarAndDecorations", at = @At("HEAD"), cancellable = true)
    private void cinematicwheel$hideOrSlideHotbarHead(GuiGraphics graphics, float partialTick, CallbackInfo ci) {
        this.cinematicwheel$pushedHotbarSlide = false;
        if (WheelState.isOpen()) {
            ci.cancel();
            return;
        }
        float ret = WheelState.getHudReturnProgress();
        if (ret <= 0.001f) {
            ci.cancel();
            return;
        }
        if (ret < 0.999f) {
            float ease = WheelState.getHudReturnEased();
            float slideY = (1.0f - ease) * 52.0f;
            graphics.pose().pushPose();
            graphics.pose().translate(0.0f, slideY, 0.0f);
            this.cinematicwheel$pushedHotbarSlide = true;
        }
    }

    @Inject(method = "renderHotbarAndDecorations", at = @At("RETURN"))
    private void cinematicwheel$hideOrSlideHotbarReturn(GuiGraphics graphics, float partialTick, CallbackInfo ci) {
        if (this.cinematicwheel$pushedHotbarSlide) {
            graphics.pose().popPose();
            this.cinematicwheel$pushedHotbarSlide = false;
        }
    }
    //?} else {
    @Inject(method = "render", at = @At("TAIL"))
    private void cinematicwheel$renderWheelOverlay(GuiGraphics graphics, float partialTick, CallbackInfo ci) {
        WheelOverlayRenderer.extract(graphics);
    }

    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
    private void cinematicwheel$hideCrosshair(GuiGraphics graphics, CallbackInfo ci) {
        if (WheelState.isOpen() || WheelState.getHudReturnProgress() <= 0.001f) {
            ci.cancel();
        }
    }

    @Inject(method = "renderHotbar", at = @At("HEAD"), cancellable = true)
    private void cinematicwheel$hideOrSlideHotbarHead(float partialTick, GuiGraphics graphics, CallbackInfo ci) {
        this.cinematicwheel$pushedHotbarSlide = false;
        if (WheelState.isOpen()) {
            ci.cancel();
            return;
        }
        float ret = WheelState.getHudReturnProgress();
        if (ret <= 0.001f) {
            ci.cancel();
            return;
        }
        if (ret < 0.999f) {
            float ease = WheelState.getHudReturnEased();
            float slideY = (1.0f - ease) * 52.0f;
            graphics.pose().pushPose();
            graphics.pose().translate(0.0f, slideY, 0.0f);
            this.cinematicwheel$pushedHotbarSlide = true;
        }
    }

    @Inject(method = "renderHotbar", at = @At("RETURN"))
    private void cinematicwheel$hideOrSlideHotbarReturn(float partialTick, GuiGraphics graphics, CallbackInfo ci) {
        if (this.cinematicwheel$pushedHotbarSlide) {
            graphics.pose().popPose();
            this.cinematicwheel$pushedHotbarSlide = false;
        }
    }
    //?}
    *///?}
}
