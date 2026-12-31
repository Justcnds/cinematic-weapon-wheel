package io.github.justcnds.cinematicwheel.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.justcnds.cinematicwheel.client.render.FloatingWeaponWorldRenderer;
import net.minecraft.client.renderer.LevelRenderer;
//? if >= 1.21.10 {
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.LevelRenderState;
//?} elif >= 1.21.3 {
/*import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import java.util.List;
*///?} else {
/*import net.minecraft.client.Camera;
//? if >= 1.21 {
import net.minecraft.client.DeltaTracker;
//?}
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderBuffers;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public class LevelRenderSubmitMixin {
    // The world projection CPU matrix is still an input after 1.21.8 moved
    // RenderSystem projection storage into a GPU buffer. Always use actual rendered FOV.
    //? if >= 1.21.3 && < 26.1 {
    /*@Inject(method = "renderLevel", at = @At("HEAD"), require = 1)
    private void cw$captureActualWorldMatrices(
            com.mojang.blaze3d.resource.GraphicsResourceAllocator allocator,
            net.minecraft.client.DeltaTracker deltaTracker,
            boolean renderBlockOutline,
            net.minecraft.client.Camera camera,
            //? if < 1.21.8 {
            net.minecraft.client.renderer.GameRenderer gameRenderer,
            //? if < 1.21.4 {
            net.minecraft.client.renderer.LightTexture lightTexture,
            //?}
            //?}
            org.joml.Matrix4f viewMatrix,
            org.joml.Matrix4f projectionMatrix,
            //? if >= 1.21.10 {
            org.joml.Matrix4f cullingProjection,
            //?}
            //? if >= 1.21.8 {
            com.mojang.blaze3d.buffers.GpuBufferSlice fogBuffer,
            org.joml.Vector4f fogColor,
            boolean renderSky,
            //?}
            CallbackInfo ci
    ) {
        FloatingWeaponWorldRenderer.captureWorldMatrices(viewMatrix, projectionMatrix);
    }
    *///?}

    //? if >= 1.21.10 {
    @Inject(method = "submitEntities", at = @At("TAIL"))
    private void cw$collectWeaponWheelSubmits(
            PoseStack poseStack,
            LevelRenderState levelRenderState,
            SubmitNodeCollector submitNodeCollector,
            CallbackInfo ci
    ) {
        //? if >= 26.1 {
        FloatingWeaponWorldRenderer.collectSubmits(poseStack, submitNodeCollector, levelRenderState);
        //?} else {
        /*try {
            FloatingWeaponWorldRenderer.collectSubmits(poseStack, submitNodeCollector, levelRenderState);
        } finally {
            FloatingWeaponWorldRenderer.clearWorldMatrices();
        }
        *///?}
    }
    //?} elif >= 1.21.3 {
    /*@Inject(method = "renderEntities", at = @At("TAIL"))
    private void cw$collectWeaponWheelSubmits(
            PoseStack poseStack,
            MultiBufferSource.BufferSource bufferSource,
            Camera camera,
            DeltaTracker deltaTracker,
            List<Entity> entities,
            CallbackInfo ci
    ) {
        try {
            FloatingWeaponWorldRenderer.collectSubmits(poseStack, bufferSource, camera);
        } finally {
            FloatingWeaponWorldRenderer.clearWorldMatrices();
        }
    }
    *///?} else {
    /*@Shadow @Final private RenderBuffers renderBuffers;

    @Inject(
            method = "renderLevel",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;endLastBatch()V",
                    ordinal = 0
            )
    )
    //? if >= 1.21 {
    private void cw$collectWeaponWheelSubmits(
            DeltaTracker deltaTracker,
            boolean renderBlockOutline,
            Camera camera,
            GameRenderer gameRenderer,
            LightTexture lightTexture,
            Matrix4f frustumMatrix,
            Matrix4f projectionMatrix,
            CallbackInfo ci
    ) {
        // 1.20.6+ LevelRenderer applies the world view in global modelview.
        // Identity local pose avoids applying the camera rotation twice.
        FloatingWeaponWorldRenderer.captureWorldMatrices(frustumMatrix, projectionMatrix);
        try {
            FloatingWeaponWorldRenderer.collectSubmits(new PoseStack(), this.renderBuffers.bufferSource(), camera);
        } finally {
            FloatingWeaponWorldRenderer.clearWorldMatrices();
        }
    }
    //?} elif >= 1.20.6 {
    private void cw$collectWeaponWheelSubmits(
            float partialTick,
            long finishNanoTime,
            boolean renderBlockOutline,
            Camera camera,
            GameRenderer gameRenderer,
            LightTexture lightTexture,
            Matrix4f frustumMatrix,
            Matrix4f projectionMatrix,
            CallbackInfo ci
    ) {
        // 1.20.6+ LevelRenderer applies the world view in global modelview.
        // Identity local pose avoids applying the camera rotation twice.
        FloatingWeaponWorldRenderer.captureWorldMatrices(frustumMatrix, projectionMatrix);
        try {
            FloatingWeaponWorldRenderer.collectSubmits(new PoseStack(), this.renderBuffers.bufferSource(), camera);
        } finally {
            FloatingWeaponWorldRenderer.clearWorldMatrices();
        }
    }
    //?} else {
    private void cw$collectWeaponWheelSubmits(
            PoseStack poseStack,
            float partialTick,
            long finishNanoTime,
            boolean renderBlockOutline,
            Camera camera,
            GameRenderer gameRenderer,
            LightTexture lightTexture,
            Matrix4f projectionMatrix,
            CallbackInfo ci
    ) {
        // Through 1.20.4 the incoming pose contains the world view.
        FloatingWeaponWorldRenderer.captureWorldMatrices(poseStack.last().pose(), projectionMatrix);
        poseStack.pushPose();
        try {
            FloatingWeaponWorldRenderer.collectSubmits(poseStack, this.renderBuffers.bufferSource(), camera);
        } finally {
            poseStack.popPose();
            FloatingWeaponWorldRenderer.clearWorldMatrices();
        }
    }
    //?}
    *///?}
}
