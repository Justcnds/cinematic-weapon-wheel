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
    //? if >= 1.21.10 {
    @Inject(method = "submitEntities", at = @At("TAIL"))
    private void cw$collectWeaponWheelSubmits(
            PoseStack poseStack,
            LevelRenderState levelRenderState,
            SubmitNodeCollector submitNodeCollector,
            CallbackInfo ci
    ) {
        FloatingWeaponWorldRenderer.collectSubmits(poseStack, submitNodeCollector, levelRenderState);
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
        FloatingWeaponWorldRenderer.collectSubmits(poseStack, bufferSource, camera);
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
        FloatingWeaponWorldRenderer.collectSubmits(new PoseStack(), this.renderBuffers.bufferSource(), camera);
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
        FloatingWeaponWorldRenderer.collectSubmits(new PoseStack(), this.renderBuffers.bufferSource(), camera);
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
        FloatingWeaponWorldRenderer.collectSubmits(new PoseStack(), this.renderBuffers.bufferSource(), camera);
    }
    //?}
    *///?}
}
