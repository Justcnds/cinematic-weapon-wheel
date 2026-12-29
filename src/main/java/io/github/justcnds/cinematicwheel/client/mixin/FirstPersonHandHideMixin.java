package io.github.justcnds.cinematicwheel.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.justcnds.cinematicwheel.client.state.WheelState;
//? if >= 26.3 {
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import org.joml.Matrix4f;
//?} elif >= 1.21.10 {
/*import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
*///?} else {
/*import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hides the first-person hand and held item while the weapon wheel is open, and smoothly raises
 * the newly equipped weapon into view as the camera returns to first-person.
 */
//? if >= 26.3 {
@Mixin(FirstPersonHandsAndItemsRenderer.class)
//?} else {
/*@Mixin(ItemInHandRenderer.class)
*///?}
public abstract class FirstPersonHandHideMixin {
    @Unique
    private static boolean pushedRiseTransform = false;

    //? if >= 26.3 {
    @Inject(method = "submitHands" + "WithItems", at = @At("HEAD"), cancellable = true)
    private void cinematicwheel$hideOrEaseFirstPersonHand(
            float partialTicks,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            PlayerRenderState playerState,
            FirstPersonHandsAndItemsRenderState handsState,
            CallbackInfo ci
    ) {
        pushedRiseTransform = false;
        if (WheelState.isOpen()) {
            ci.cancel();
            return;
        }
        float ret = WheelState.getHandReturnProgress();
        if (ret <= 0.001f) {
            ci.cancel();
            return;
        }
        if (ret < 0.999f) {
            float ease = WheelState.getHandReturnEased();
            float inv = 1.0f - ease;
            poseStack.pushPose();
            poseStack.translate(0.0, -0.62f * inv, -0.22f * inv);
            poseStack.mulPose(new Matrix4f().rotation(Axis.XP.rotationDegrees(-26.0f * inv)));
            pushedRiseTransform = true;
        }
    }

    @Inject(method = "submitHands" + "WithItems", at = @At("RETURN"))
    private void cinematicwheel$popEaseTransform(
            float partialTicks,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            PlayerRenderState playerState,
            FirstPersonHandsAndItemsRenderState handsState,
            CallbackInfo ci
    ) {
        if (pushedRiseTransform) {
            poseStack.popPose();
            pushedRiseTransform = false;
        }
    }
    //?} elif >= 1.21.10 {
    /*@Inject(method = "renderHandsWithItems", at = @At("HEAD"), cancellable = true)
    private void cinematicwheel$hideOrEaseFirstPersonHand(
            float partialTicks,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            LocalPlayer player,
            int combinedLight,
            CallbackInfo ci
    ) {
        pushedRiseTransform = false;
        if (WheelState.isOpen()) {
            ci.cancel();
            return;
        }
        float ret = WheelState.getHandReturnProgress();
        if (ret <= 0.001f) {
            ci.cancel();
            return;
        }
        if (ret < 0.999f) {
            float ease = WheelState.getHandReturnEased();
            float inv = 1.0f - ease;
            poseStack.pushPose();
            poseStack.translate(0.0, -0.62f * inv, -0.22f * inv);
            poseStack.mulPose(Axis.XP.rotationDegrees(-26.0f * inv));
            pushedRiseTransform = true;
        }
    }

    @Inject(method = "renderHandsWithItems", at = @At("RETURN"))
    private void cinematicwheel$popEaseTransform(
            float partialTicks,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            LocalPlayer player,
            int combinedLight,
            CallbackInfo ci
    ) {
        if (pushedRiseTransform) {
            poseStack.popPose();
            pushedRiseTransform = false;
        }
    }
    *///?} else {
    /*@Inject(method = "renderHandsWithItems", at = @At("HEAD"), cancellable = true)
    private void cinematicwheel$hideOrEaseFirstPersonHand(
            float partialTicks,
            PoseStack poseStack,
            MultiBufferSource.BufferSource bufferSource,
            LocalPlayer player,
            int combinedLight,
            CallbackInfo ci
    ) {
        pushedRiseTransform = false;
        if (WheelState.isOpen()) {
            ci.cancel();
            return;
        }
        float ret = WheelState.getHandReturnProgress();
        if (ret <= 0.001f) {
            ci.cancel();
            return;
        }
        if (ret < 0.999f) {
            float ease = WheelState.getHandReturnEased();
            float inv = 1.0f - ease;
            poseStack.pushPose();
            poseStack.translate(0.0, -0.62f * inv, -0.22f * inv);
            poseStack.mulPose(Axis.XP.rotationDegrees(-26.0f * inv));
            pushedRiseTransform = true;
        }
    }

    @Inject(method = "renderHandsWithItems", at = @At("RETURN"))
    private void cinematicwheel$popEaseTransform(
            float partialTicks,
            PoseStack poseStack,
            MultiBufferSource.BufferSource bufferSource,
            LocalPlayer player,
            int combinedLight,
            CallbackInfo ci
    ) {
        if (pushedRiseTransform) {
            poseStack.popPose();
            pushedRiseTransform = false;
        }
    }
    *///?}
}
