package io.github.justcnds.cinematicwheel.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.justcnds.cinematicwheel.client.state.WheelState;
import net.minecraft.client.renderer.LevelRenderer;
//? if >= 26.2 {
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.LevelRenderState;
//?} elif >= 1.21.10 {
/*import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.state.level.LevelRenderState;
*///?} elif >= 1.21.3 {
/*import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
*///?} else {
/*import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hides the vanilla black block-selection wireframe outline while the cinematic
 * weapon wheel is open (holding Alt or in F8 preview) so it never clutters the
 * floating 3D weapons behind the player.
 */
@Mixin(LevelRenderer.class)
public abstract class BlockOutlineHideMixin {
    //? if >= 26.2 {
    @Inject(method = "submitBlockOutline", at = @At("HEAD"), cancellable = true)
    private void cinematicwheel$hideBlockOutlineWhileWheelActive(
            PoseStack poseStack,
            SubmitNodeCollector collector,
            LevelRenderState levelRenderState,
            CallbackInfo ci
    ) {
        if (WheelState.isOpen() || WheelState.getEasedProgress() > 0.01f) {
            ci.cancel();
        }
    }
    //?} elif >= 1.21.10 {
    /*@Inject(method = "renderBlockOutline", at = @At("HEAD"), cancellable = true)
    private void cinematicwheel$hideBlockOutlineWhileWheelActive(
            MultiBufferSource.BufferSource bufferSource,
            PoseStack poseStack,
            boolean translucent,
            LevelRenderState levelRenderState,
            CallbackInfo ci
    ) {
        if (WheelState.isOpen() || WheelState.getEasedProgress() > 0.01f) {
            ci.cancel();
        }
    }
    *///?} elif >= 1.21.3 {
    /*@Inject(method = "renderBlockOutline", at = @At("HEAD"), cancellable = true)
    private void cinematicwheel$hideBlockOutlineWhileWheelActive(
            Camera camera,
            MultiBufferSource.BufferSource bufferSource,
            PoseStack poseStack,
            boolean translucent,
            CallbackInfo ci
    ) {
        if (WheelState.isOpen() || WheelState.getEasedProgress() > 0.01f) {
            ci.cancel();
        }
    }
    *///?} else {
    /*@Inject(method = "renderHitOutline", at = @At("HEAD"), cancellable = true)
    private void cinematicwheel$hideBlockOutlineWhileWheelActive(
            PoseStack poseStack,
            VertexConsumer consumer,
            Entity entity,
            double camX,
            double camY,
            double camZ,
            BlockPos pos,
            BlockState state,
            CallbackInfo ci
    ) {
        if (WheelState.isOpen() || WheelState.getEasedProgress() > 0.01f) {
            ci.cancel();
        }
    }
    *///?}
}
