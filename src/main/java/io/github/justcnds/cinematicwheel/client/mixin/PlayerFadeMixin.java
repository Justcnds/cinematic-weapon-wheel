package io.github.justcnds.cinematicwheel.client.mixin;

//? if >= 1.21.3 {
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.justcnds.cinematicwheel.client.state.WheelState;
import io.github.justcnds.cinematicwheel.config.WheelConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
//? if >= 1.21.10 {
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
//?} else {
/*import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
*///?}
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
//? if >= 1.21.4 {
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
//?}
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 1) Smoothly fades ONLY the local player model's opacity (0% -> 100% on enter, 100% -> 0% on exit)
 *    and cleanly skips submitting when nearly merged (p < 0.08f) so returning never flashes.
 * 2) Boosts the local player's lighting to the configured light level (default 15/15) while open.
 * 3) Optionally forces BOTH arm poses to EMPTY so the player's arms never twitch or raise on switch.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class PlayerFadeMixin {
    private static boolean isLocalPlayer(LivingEntityRenderState state) {
        //? if >= 1.21.10 {
        if (!(state instanceof AvatarRenderState avatar)) return false;
        //?} else {
        /*if (!(state instanceof PlayerRenderState avatar)) return false;
        *///?}
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && avatar.id == mc.player.getId();
    }

    private static boolean isFirstPersonPerspective() {
        Minecraft mc = Minecraft.getInstance();
        return mc.options == null || mc.options.getCameraType().isFirstPerson();
    }

    private static boolean isLocalPlayerTransitioning(LivingEntityRenderState state) {
        if (!isFirstPersonPerspective()) return false;
        float p = WheelState.getEasedProgress();
        return p > 0.0005f && p < 0.995f && isLocalPlayer(state);
    }

    /**
     * Computes distance-graded alpha (20% near -> 100% far) for non-local entities above the
     * player's feet plane so nearby mobs/players never block the cinematic wheel camera.
     * Entities strictly below the player's feet plane stay 100% opaque.
     */
    private static float computeNearbyEntityAlpha(LivingEntityRenderState state) {
        float p = WheelState.getEasedProgress();
        if (p <= 0.005f || isLocalPlayer(state)) return 1.0f;
        WheelConfig cfg = WheelConfig.get();
        if (!cfg.enableNearbyFade) return 1.0f;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return 1.0f;

        // Anything strictly below the player's feet plane is unaffected
        double feetY = mc.player.getY();
        if (state.y + state.boundingBoxHeight <= feetY + 0.05) {
            return 1.0f;
        }

        double dx = state.x - mc.player.getX();
        double dy = (state.y + state.boundingBoxHeight * 0.5) - (feetY + mc.player.getBbHeight() * 0.5);
        double dz = state.z - mc.player.getZ();
        double distPlayer = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double distCam = Math.sqrt(Math.max(0.0, state.distanceToCameraSq));
        double dist = Math.min(distPlayer, distCam);

        double nearDist = 1.6;
        double farDist = Math.max(nearDist + 0.5, cfg.nearbyFadeRadius);
        if (dist >= farDist) return 1.0f;

        double t = Math.max(0.0, Math.min(1.0, (dist - nearDist) / (farDist - nearDist)));
        // Smoothstep from minAlpha (default 0.20) to 1.0
        double smooth = t * t * (3.0 - 2.0 * t);
        float targetAlpha = (float) (cfg.nearbyEntityMinAlpha + (1.0 - cfg.nearbyEntityMinAlpha) * smooth);
        return 1.0f + (targetAlpha - 1.0f) * p;
    }

    //? if >= 1.21.10 {
    @Inject(method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At("HEAD"), cancellable = true)
    private void cinematicwheel$skipOrBrightenPlayer(
            LivingEntityRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState cameraState,
            CallbackInfo ci
    ) {
        float p = WheelState.getEasedProgress();
        if (p <= 0.0005f || !isLocalPlayer(state)) return;
        if (p < 0.08f && isFirstPersonPerspective()) {
            ci.cancel();
            return;
        }
        WheelConfig cfg = WheelConfig.get();
        if (cfg.playerFullBright) {
            int lvl = Math.max(0, Math.min(15, cfg.playerLightLevel));
            state.lightCoords = (lvl << 20) | (lvl << 4);
        }
        if (cfg.lockPlayerArmPose) {
            if (state instanceof ArmedEntityRenderState armed) {
                armed.rightArmPose = HumanoidModel.ArmPose.EMPTY;
                armed.leftArmPose = HumanoidModel.ArmPose.EMPTY;
            }
            if (state instanceof HumanoidRenderState humanoid) {
                humanoid.isUsingItem = false;
                //? if >= 1.21.11 {
                humanoid.ticksUsingItem = 0.0f;
                //?} else {
                /*humanoid.ticksUsingItem = 0;
                *///?}
            }
        }
    }
    //?} else {
    /*@Inject(method = "render(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("HEAD"), cancellable = true)
    private void cinematicwheel$skipOrBrightenPlayer(
            LivingEntityRenderState state,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            CallbackInfo ci
    ) {
        float p = WheelState.getEasedProgress();
        if (p <= 0.0005f || !isLocalPlayer(state)) return;
        if (p < 0.08f && isFirstPersonPerspective()) {
            ci.cancel();
            return;
        }
        WheelConfig cfg = WheelConfig.get();
        if (cfg.lockPlayerArmPose) {
            //? if >= 1.21.4 {
            if (state instanceof ArmedEntityRenderState armed) {
                armed.rightArmPose = HumanoidModel.ArmPose.EMPTY;
                armed.leftArmPose = HumanoidModel.ArmPose.EMPTY;
            }
            if (state instanceof HumanoidRenderState humanoid) {
                humanoid.isUsingItem = false;
                humanoid.ticksUsingItem = 0;
            }
            //?} else {
            if (state instanceof PlayerRenderState player) {
                player.mainHandState.isEmpty = true;
                player.offhandState.isEmpty = true;
            }
            if (state instanceof HumanoidRenderState humanoid) {
                humanoid.isUsingItem = false;
                humanoid.ticksUsingItem = 0;
            }
            //?}
        }
    }

    @ModifyVariable(method = "render(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int cinematicwheel$brightenPlayerLight(int packedLight, LivingEntityRenderState state) {
        float p = WheelState.getEasedProgress();
        if (p <= 0.0005f || !isLocalPlayer(state)) return packedLight;
        WheelConfig cfg = WheelConfig.get();
        if (cfg.playerFullBright) {
            int lvl = Math.max(0, Math.min(15, cfg.playerLightLevel));
            return (lvl << 20) | (lvl << 4);
        }
        return packedLight;
    }
    *///?}

    @ModifyVariable(method = "getRenderType", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private boolean cinematicwheel$forceTranslucentPlayer(
            boolean isTranslucent,
            LivingEntityRenderState state
    ) {
        return isLocalPlayerTransitioning(state) || computeNearbyEntityAlpha(state) < 0.995f || isTranslucent;
    }

    @Inject(method = "getModelTint", at = @At("RETURN"), cancellable = true)
    private void cinematicwheel$fadeLocalPlayerTint(
            LivingEntityRenderState state,
            CallbackInfoReturnable<Integer> cir
    ) {
        if (isLocalPlayerTransitioning(state)) {
            float p = WheelState.getEasedProgress();
            float norm = Math.min(1.0f, Math.max(0.0f, (p - 0.08f) / 0.84f));
            int alpha = Math.min(255, Math.max(0, Math.round(norm * 255.0f)));
            int baseRgb = cir.getReturnValueI() & 0x00FFFFFF;
            cir.setReturnValue((alpha << 24) | baseRgb);
            return;
        }
        float nearbyAlpha = computeNearbyEntityAlpha(state);
        if (nearbyAlpha < 0.995f) {
            int alpha = Math.min(255, Math.max(12, Math.round(nearbyAlpha * 255.0f)));
            int baseRgb = cir.getReturnValueI() & 0x00FFFFFF;
            cir.setReturnValue((alpha << 24) | baseRgb);
        }
    }
}
//?} else {
/*import com.mojang.blaze3d.vertex.PoseStack;
import io.github.justcnds.cinematicwheel.client.state.WheelState;
import io.github.justcnds.cinematicwheel.config.WheelConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
public abstract class PlayerFadeMixin<T extends LivingEntity, M extends EntityModel<T>> {
    @Shadow protected M model;

    @Unique
    private LivingEntity cinematicwheel$currentEntity;

    private static boolean isLocalPlayer(LivingEntity entity) {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && entity == mc.player;
    }

    private static boolean isFirstPersonPerspective() {
        Minecraft mc = Minecraft.getInstance();
        return mc.options == null || mc.options.getCameraType().isFirstPerson();
    }

    private static boolean isLocalPlayerTransitioning(LivingEntity entity) {
        if (!isFirstPersonPerspective()) return false;
        float p = WheelState.getEasedProgress();
        return p > 0.0005f && p < 0.995f && isLocalPlayer(entity);
    }

    private static float computeNearbyEntityAlpha(LivingEntity entity) {
        float p = WheelState.getEasedProgress();
        if (p <= 0.005f || isLocalPlayer(entity)) return 1.0f;
        WheelConfig cfg = WheelConfig.get();
        if (!cfg.enableNearbyFade) return 1.0f;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return 1.0f;

        double feetY = mc.player.getY();
        if (entity.getY() + entity.getBbHeight() <= feetY + 0.05) {
            return 1.0f;
        }

        double dx = entity.getX() - mc.player.getX();
        double dy = (entity.getY() + entity.getBbHeight() * 0.5) - (feetY + mc.player.getBbHeight() * 0.5);
        double dz = entity.getZ() - mc.player.getZ();
        double distPlayer = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double dist = distPlayer;
        if (mc.gameRenderer != null && mc.gameRenderer.getMainCamera() != null) {
            var camPos = mc.gameRenderer.getMainCamera().getPosition();
            double cdx = entity.getX() - camPos.x;
            double cdy = (entity.getY() + entity.getBbHeight() * 0.5) - camPos.y;
            double cdz = entity.getZ() - camPos.z;
            dist = Math.min(distPlayer, Math.sqrt(cdx * cdx + cdy * cdy + cdz * cdz));
        }

        double nearDist = 1.6;
        double farDist = Math.max(nearDist + 0.5, cfg.nearbyFadeRadius);
        if (dist >= farDist) return 1.0f;

        double t = Math.max(0.0, Math.min(1.0, (dist - nearDist) / (farDist - nearDist)));
        double smooth = t * t * (3.0 - 2.0 * t);
        float targetAlpha = (float) (cfg.nearbyEntityMinAlpha + (1.0 - cfg.nearbyEntityMinAlpha) * smooth);
        return 1.0f + (targetAlpha - 1.0f) * p;
    }

    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("HEAD"), cancellable = true)
    private void cinematicwheel$skipOrBrightenPlayer(
            T entity,
            float entityYaw,
            float partialTicks,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            CallbackInfo ci
    ) {
        this.cinematicwheel$currentEntity = entity;
        float p = WheelState.getEasedProgress();
        if (p <= 0.0005f || !isLocalPlayer(entity)) return;
        if (p < 0.08f && isFirstPersonPerspective()) {
            this.cinematicwheel$currentEntity = null;
            ci.cancel();
            return;
        }
        WheelConfig cfg = WheelConfig.get();
        if (cfg.lockPlayerArmPose && this.model instanceof HumanoidModel<?> humanoid) {
            humanoid.rightArmPose = HumanoidModel.ArmPose.EMPTY;
            humanoid.leftArmPose = HumanoidModel.ArmPose.EMPTY;
        }
    }

    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("RETURN"))
    private void cinematicwheel$clearCurrentEntity(
            T entity,
            float entityYaw,
            float partialTicks,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            CallbackInfo ci
    ) {
        this.cinematicwheel$currentEntity = null;
    }

    @ModifyVariable(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int cinematicwheel$brightenPlayerLight(int packedLight, T entity) {
        float p = WheelState.getEasedProgress();
        if (p <= 0.0005f || !isLocalPlayer(entity)) return packedLight;
        WheelConfig cfg = WheelConfig.get();
        if (cfg.playerFullBright) {
            int lvl = Math.max(0, Math.min(15, cfg.playerLightLevel));
            return (lvl << 20) | (lvl << 4);
        }
        return packedLight;
    }

    @ModifyVariable(method = "getRenderType", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private boolean cinematicwheel$forceTranslucentPlayer(
            boolean isTranslucent,
            T entity
    ) {
        return isLocalPlayerTransitioning(entity) || computeNearbyEntityAlpha(entity) < 0.995f || isTranslucent;
    }

    //? if >= 1.21 {
    @ModifyArg(
            method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/model/EntityModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V"
            ),
            index = 4
    )
    private int cinematicwheel$fadeEntityColor(int color) {
        LivingEntity entity = this.cinematicwheel$currentEntity;
        if (entity == null) return color;
        if (isLocalPlayerTransitioning(entity)) {
            float p = WheelState.getEasedProgress();
            float norm = Math.min(1.0f, Math.max(0.0f, (p - 0.08f) / 0.84f));
            int alpha = Math.min(255, Math.max(0, Math.round(norm * 255.0f)));
            return (alpha << 24) | (color & 0x00FFFFFF);
        }
        float nearbyAlpha = computeNearbyEntityAlpha(entity);
        if (nearbyAlpha < 0.995f) {
            int alpha = Math.min(255, Math.max(12, Math.round(nearbyAlpha * 255.0f)));
            return (alpha << 24) | (color & 0x00FFFFFF);
        }
        return color;
    }
    //?} else {
    @ModifyArg(
            method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/model/EntityModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;IIFFFF)V"
            ),
            index = 7
    )
    private float cinematicwheel$fadeEntityAlpha(float alpha) {
        LivingEntity entity = this.cinematicwheel$currentEntity;
        if (entity == null) return alpha;
        if (isLocalPlayerTransitioning(entity)) {
            float p = WheelState.getEasedProgress();
            return Math.min(1.0f, Math.max(0.0f, (p - 0.08f) / 0.84f));
        }
        float nearbyAlpha = computeNearbyEntityAlpha(entity);
        if (nearbyAlpha < 0.995f) {
            return Math.max(0.05f, nearbyAlpha);
        }
        return alpha;
    }
    //?}
}
*///?}
