package io.github.justcnds.cinematicwheel.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.justcnds.cinematicwheel.client.state.WheelState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
//? if >= 1.21.4 {
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
//?} elif >= 1.21.3 {
/*import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
*///?} else {
/*import net.minecraft.world.entity.LivingEntity;
*///?}
//? if >= 1.21.10 {
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
//?} elif >= 1.21.3 {
/*import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
*///?} else {
/*import net.minecraft.client.renderer.MultiBufferSource;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hides the item held in the local player's 3rd-person hand while the weapon wheel is open,
 * so the player's hands stay clean while all weapons float in the orbiting 3D ring.
 */
@Mixin(ItemInHandLayer.class)
public abstract class ThirdPersonHeldItemHideMixin {
    //? if >= 1.21.10 {
    @Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
    private void cinematicwheel$hideLocalPlayerHeldItem(
            ArmedEntityRenderState state,
            ItemStackRenderState itemState,
            //? if >= 1.21.11 {
            ItemStack stack,
            //?}
            HumanoidArm arm,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            int packedLight,
            CallbackInfo ci
    ) {
        if (WheelState.getEasedProgress() <= 0.005f) return;
        if (!(state instanceof AvatarRenderState avatar)) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && avatar.id == mc.player.getId()) {
            ci.cancel();
        }
    }
    //?} elif >= 1.21.4 {
    /*@Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/renderer/entity/state/ArmedEntityRenderState;FF)V",
            at = @At("HEAD"), cancellable = true)
    private void cinematicwheel$hideLocalPlayerHeldItem(
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            ArmedEntityRenderState state,
            float yRot,
            float xRot,
            CallbackInfo ci
    ) {
        if (WheelState.getEasedProgress() <= 0.005f) return;
        if (!(state instanceof PlayerRenderState playerState)) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && playerState.id == mc.player.getId()) {
            ci.cancel();
        }
    }
    *///?} elif >= 1.21.3 {
    /*@Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;FF)V",
            at = @At("HEAD"), cancellable = true)
    private void cinematicwheel$hideLocalPlayerHeldItem(
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            LivingEntityRenderState state,
            float yRot,
            float xRot,
            CallbackInfo ci
    ) {
        if (WheelState.getEasedProgress() <= 0.005f) return;
        if (!(state instanceof PlayerRenderState playerState)) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && playerState.id == mc.player.getId()) {
            ci.cancel();
        }
    }
    *///?} else {
    /*@Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
            at = @At("HEAD"), cancellable = true)
    private void cinematicwheel$hideLocalPlayerHeldItem(
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            LivingEntity entity,
            float limbSwing,
            float limbSwingAmount,
            float partialTicks,
            float ageInTicks,
            float netHeadYaw,
            float headPitch,
            CallbackInfo ci
    ) {
        if (WheelState.getEasedProgress() <= 0.005f) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && entity == mc.player) {
            ci.cancel();
        }
    }
    *///?}
}
