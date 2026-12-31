package io.github.justcnds.cinematicwheel.client.mixin;

import io.github.justcnds.cinematicwheel.client.state.WheelCameraBridge;
import io.github.justcnds.cinematicwheel.client.state.WheelState;
import io.github.justcnds.cinematicwheel.config.WheelConfig;
import net.minecraft.client.Camera;
//? if >= 26.1 {
import net.minecraft.client.DeltaTracker;
//?} else {
/*import net.minecraft.world.level.BlockGetter;
*///?}
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 1) Advances WheelState EXACTLY ONCE per rendered frame at Camera.update() HEAD so every
 *    downstream mixin and renderer reads the identical frozen progress snapshot (kills the
 *    1-frame return-to-first-person flash).
 * 2) Smoothly orbits the camera around the player on open (Plan A: fast-to-slow ease-out
 *    orbit settling at cfg.cameraOrbitYaw, default 30 deg) + blends camera pitch + damped mouse sway.
 * 3) Smoothly glides the camera into the configured over-the-shoulder shot while open.
 */
@Mixin(value = Camera.class, priority = 2000)
public abstract class CameraShoulderMixin implements WheelCameraBridge {
    private static final float ACTIVE_THRESHOLD = 0.0005f;

    @Shadow
    private boolean detached;

    @Shadow
    private float xRot;

    @Shadow
    private float yRot;

    @Shadow
    private Entity entity;

    @Shadow
    private Vec3 position;

    @Shadow
    private float eyeHeight;

    @Shadow
    private float eyeHeightOld;

    @Shadow
    protected abstract void setPosition(Vec3 pos);

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    //? if >= 1.21 {
    @Shadow
    protected abstract void move(float forwards, float up, float right);

    @Shadow
    protected abstract float getMaxZoom(float desiredCameraDistance);
    //?} else {
    /*@Shadow
    protected abstract void move(double forwards, double up, double right);

    @Shadow
    protected abstract double getMaxZoom(double desiredCameraDistance);
    *///?}

    @Override
    public void cw$reapplyCamera(Vec3 pos, float yaw, float pitch) {
        this.detached = true;
        this.setPosition(pos);
        this.setRotation(yaw, pitch);
    }

    //? if >= 26.1 {
    @Inject(method = "update", at = @At("HEAD"))
    private void cinematicwheel$tickWheelFrame(DeltaTracker deltaTracker, CallbackInfo ci) {
    //?} elif >= 1.21.11 {
    /*@Inject(method = "setup", at = @At("HEAD"))
    private void cinematicwheel$tickWheelFrame(net.minecraft.world.level.Level level, Entity entity, boolean detached, boolean thirdPersonReverse, float partialTicks, CallbackInfo ci) {
    *///?} else {
    /*@Inject(method = "setup", at = @At("HEAD"))
    private void cinematicwheel$tickWheelFrame(BlockGetter level, Entity entity, boolean detached, boolean thirdPersonReverse, float partialTicks, CallbackInfo ci) {
    *///?}
        WheelState.updateFrame();
        WheelCameraBridge.State.clear();
    }

    //? if >= 1.21 {
    @Inject(method = "getMaxZoom", at = @At("HEAD"), cancellable = true)
    private void cinematicwheel$disableBlockCameraCollision(float desiredCameraDistance, CallbackInfoReturnable<Float> cir) {
        WheelConfig cfg = WheelConfig.get();
        if (cfg.cameraDistance > 0.01f && WheelState.getEasedProgress() > ACTIVE_THRESHOLD) {
            cir.setReturnValue(desiredCameraDistance);
        }
    }
    //?} else {
    /*@Inject(method = "getMaxZoom", at = @At("HEAD"), cancellable = true)
    private void cinematicwheel$disableBlockCameraCollision(double desiredCameraDistance, CallbackInfoReturnable<Double> cir) {
        WheelConfig cfg = WheelConfig.get();
        if (cfg.cameraDistance > 0.01f && WheelState.getEasedProgress() > ACTIVE_THRESHOLD) {
            cir.setReturnValue(desiredCameraDistance);
        }
    }
    *///?}

    //? if >= 26.1 {
    @Inject(method = "alignWithEntity", at = @At("TAIL"))
    private void cinematicwheel$applyShoulderOffset(float partialTicks, CallbackInfo ci) {
    //?} elif >= 1.21.11 {
    /*@Inject(method = "setup", at = @At("TAIL"))
    private void cinematicwheel$applyShoulderOffset(net.minecraft.world.level.Level level, Entity entity, boolean detached, boolean thirdPersonReverse, float partialTicks, CallbackInfo ci) {
    *///?} else {
    /*@Inject(method = "setup", at = @At("TAIL"))
    private void cinematicwheel$applyShoulderOffset(BlockGetter level, Entity entity, boolean detached, boolean thirdPersonReverse, float partialTicks, CallbackInfo ci) {
    *///?}
        WheelConfig cfg = WheelConfig.get();
        if (cfg.cameraDistance <= 0.01f && cfg.cameraShoulderOffset <= 0.001f) return;
        float p = WheelState.getEasedProgress();
        if (p <= ACTIVE_THRESHOLD) return;

        float swayX = WheelState.getFrameSwayX();
        float swayY = WheelState.getFrameSwayY();
        float swayPitch = WheelState.getFrameSwayPitch();
        float swayYaw = WheelState.getFrameSwayRoll() * 0.55f;

        boolean wasDetached = this.detached;
        this.detached = true;

        if (!wasDetached || this.entity == null) {
            float blendedYaw = this.yRot + WheelState.getOrbitEntryYaw() + WheelState.getCameraYawOffset() * p + swayYaw;
            float blendedPitch = Mth.lerp(p, this.xRot, cfg.targetPitch) + WheelState.getCameraPitchOffset() * p + swayPitch;
            this.setRotation(blendedYaw, WheelState.clampCompat(blendedPitch, -85.0f, 85.0f));
            float clampedBack = (float) this.getMaxZoom(cfg.cameraDistance * p);
            // Camera.move's lateral sign changes at Minecraft 1.21.
            //? if >= 1.21 {
            this.move(-clampedBack, cfg.cameraUpOffset * p + swayY, cfg.cameraShoulderOffset * p + swayX);
            //?} else {
            /*this.move(-clampedBack, cfg.cameraUpOffset * p + swayY, -(cfg.cameraShoulderOffset * p + swayX));
            *///?}
        WheelCameraBridge.State.record(this.position, this.yRot, this.xRot);
            return;
        }

        // Third-person back / front: re-anchor at player's eye position and orbit smoothly
        // from the vanilla 3rd-person camera pose into the exact same over-the-shoulder shot
        // (eliminates off-screen panning in 3rd-person back and 180-deg flip in 3rd-person front).
        double eyeX = Mth.lerp(partialTicks, this.entity.xo, this.entity.getX());
        double eyeY = Mth.lerp(partialTicks, this.entity.yo, this.entity.getY())
                + Mth.lerp(partialTicks, this.eyeHeightOld, this.eyeHeight);
        double eyeZ = Mth.lerp(partialTicks, this.entity.zo, this.entity.getZ());
        Vec3 eyePos = new Vec3(eyeX, eyeY, eyeZ);

        float vanillaDist = (float) this.position.distanceTo(eyePos);
        float vanillaYaw = this.yRot;
        float vanillaPitch = this.xRot;

        float entityYaw = this.entity.getViewYRot(partialTicks);
        float entityPitch = this.entity.getViewXRot(partialTicks);
        Minecraft mc = Minecraft.getInstance();
        boolean mirrored = mc != null
                && mc.options != null
                && mc.options.getCameraType().isMirrored();

        float blendedYaw;
        float blendedPitch;
        if (mirrored) {
            float targetYaw = entityYaw + cfg.cameraOrbitYaw;
            float yawDelta = Mth.wrapDegrees(targetYaw - vanillaYaw);
            blendedYaw = vanillaYaw + yawDelta * p + WheelState.getCameraYawOffset() * p + swayYaw;
            blendedPitch = Mth.lerp(p, vanillaPitch, cfg.targetPitch) + WheelState.getCameraPitchOffset() * p + swayPitch;
        } else {
            blendedYaw = entityYaw + WheelState.getOrbitEntryYaw() + WheelState.getCameraYawOffset() * p + swayYaw;
            blendedPitch = Mth.lerp(p, entityPitch, cfg.targetPitch) + WheelState.getCameraPitchOffset() * p + swayPitch;
        }

        this.setPosition(eyePos);
        this.setRotation(blendedYaw, WheelState.clampCompat(blendedPitch, -85.0f, 85.0f));
        float blendedDist = Mth.lerp(p, vanillaDist, cfg.cameraDistance);
        // Camera.move's lateral sign changes at Minecraft 1.21.
        //? if >= 1.21 {
        this.move(-blendedDist, cfg.cameraUpOffset * p + swayY, cfg.cameraShoulderOffset * p + swayX);
        //?} else {
        /*this.move(-blendedDist, cfg.cameraUpOffset * p + swayY, -(cfg.cameraShoulderOffset * p + swayX));
        *///?}
        WheelCameraBridge.State.record(this.position, this.yRot, this.xRot);
    }

    @Inject(method = "isDetached", at = @At("RETURN"), cancellable = true)
    private void cinematicwheel$forceDetachedWhileOpen(CallbackInfoReturnable<Boolean> cir) {
        WheelConfig cfg = WheelConfig.get();
        if (cfg.cameraDistance > 0.01f && WheelState.getEasedProgress() > ACTIVE_THRESHOLD) {
            cir.setReturnValue(true);
        }
    }
}
