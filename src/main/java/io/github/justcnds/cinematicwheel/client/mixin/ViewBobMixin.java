package io.github.justcnds.cinematicwheel.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.justcnds.cinematicwheel.client.state.WheelState;
import net.minecraft.client.renderer.GameRenderer;
//? if >= 26.1 {
import net.minecraft.client.renderer.state.level.CameraRenderState;
//?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Suppresses Minecraft's vanilla View Bobbing while the weapon wheel is active (so the player's
 * vanilla "View Bobbing" setting never interferes), and injects our own subtle, smooth cinematic
 * handheld breathing + gentle movement sway independent of vanilla settings.
 */
@Mixin(GameRenderer.class)
public abstract class ViewBobMixin {
    @Inject(method = "bobView", at = @At("HEAD"), cancellable = true)
    //? if >= 26.1 {
    private void cinematicwheel$suppressVanillaBobView(CameraRenderState cameraState, PoseStack poseStack, CallbackInfo ci) {
    //?} else {
    /*private void cinematicwheel$suppressVanillaBobView(PoseStack poseStack, float partialTicks, CallbackInfo ci) {
    *///?}
        if (WheelState.getEasedProgress() > 0.005f) {
            ci.cancel();
        }
    }

    @Inject(method = "bobHurt", at = @At("TAIL"))
    //? if >= 26.1 {
    private void cinematicwheel$applyCustomCinematicSway(CameraRenderState cameraState, PoseStack poseStack, CallbackInfo ci) {
    //?} else {
    /*private void cinematicwheel$applyCustomCinematicSway(PoseStack poseStack, float partialTicks, CallbackInfo ci) {
    *///?}
        if (WheelState.getEasedProgress() <= 0.005f) {
            return;
        }
        // Position & pitch/yaw sway are applied in CameraShoulderMixin; apply only a gentle Z-roll here
        float roll = WheelState.getFrameSwayRoll() * 0.45f;
        if (Math.abs(roll) < 1e-4f) {
            return;
        }
        //? if >= 26.3 {
        poseStack.rotateDegrees(Axis.ZP, roll);
        //?} else {
        /*poseStack.mulPose(Axis.ZP.rotationDegrees(roll));
        *///?}
    }
}
