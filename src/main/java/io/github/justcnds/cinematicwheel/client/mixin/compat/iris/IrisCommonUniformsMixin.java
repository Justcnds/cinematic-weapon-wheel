package io.github.justcnds.cinematicwheel.client.mixin.compat.iris;

import net.minecraft.util.Mth;
import io.github.justcnds.cinematicwheel.client.state.WheelState;
import io.github.justcnds.cinematicwheel.config.WheelConfig;
import net.irisshaders.iris.gl.uniform.UniformHolder;
import net.irisshaders.iris.gl.uniform.UniformUpdateFrequency;
import net.irisshaders.iris.shaderpack.properties.PackDirectives;
import net.irisshaders.iris.uniforms.CameraUniforms;
import net.irisshaders.iris.uniforms.CommonUniforms;
import net.irisshaders.iris.uniforms.FrameUpdateNotifier;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Soft-compat Iris uniform registration for smooth Bayer 4x4 screen-door terrain fade
 * while the cinematic weapon wheel is open. Only loaded when Iris is present.
 */
@Mixin(value = CommonUniforms.class, remap = false)
public abstract class IrisCommonUniformsMixin {
    @Unique
    private static final Vector4f CW_PLAYER_FADE_POS = new Vector4f();
    @Unique
    private static final Vector4f CW_FADE_PARAMS = new Vector4f(0.20f, 1.4f, 5.5f, 0.0f);
    @Unique
    private static double cwSmoothedFeetY = Double.NaN;
    @Unique
    private static long cwLastFeetNanos = System.nanoTime();

    @Inject(method = "generalCommonUniforms", at = @At("TAIL"), remap = false)
    private static void cinematicwheel$registerTerrainFadeUniforms(
            UniformHolder uniforms,
            FrameUpdateNotifier updateNotifier,
            PackDirectives directives,
            CallbackInfo ci
    ) {
        uniforms.uniform4f(UniformUpdateFrequency.PER_FRAME, "cwPlayerFadePos", () -> {
            WheelConfig cfg = WheelConfig.get();
            float p = WheelState.getEasedProgress();
            Minecraft mc = Minecraft.getInstance();
            if (!cfg.enableNearbyFade || p <= 0.005f || mc.player == null) {
                cwSmoothedFeetY = Double.NaN;
                cwLastFeetNanos = System.nanoTime();
                return CW_PLAYER_FADE_POS.set(0.0f, 0.0f, 0.0f, 0.0f);
            }
            Vector3d camPos = CameraUniforms.getUnshiftedCameraPosition();
            float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
            Vec3 playerPos = mc.player.getPosition(pt);
            long now = System.nanoTime();
            double dt = Math.min(0.05, Math.max(0.0, (now - cwLastFeetNanos) * 1e-9));
            cwLastFeetNanos = now;
            if (Double.isNaN(cwSmoothedFeetY) || Math.abs(playerPos.y - cwSmoothedFeetY) > 12.0) {
                cwSmoothedFeetY = playerPos.y;
            } else {
                double k = 1.0 - Math.exp(-dt * 4.2);
                cwSmoothedFeetY += (playerPos.y - cwSmoothedFeetY) * k;
            }
            return CW_PLAYER_FADE_POS.set(
                    (float) (playerPos.x - camPos.x),
                    (float) (cwSmoothedFeetY - camPos.y),
                    (float) (playerPos.z - camPos.z),
                    p
            );
        });

        uniforms.uniform4f(UniformUpdateFrequency.PER_FRAME, "cwFadeParams", () -> {
            WheelConfig cfg = WheelConfig.get();
            float minAlpha = WheelState.clampCompat(cfg.nearbyEntityMinAlpha, 0.05f, 1.0f);
            float nearDist = 1.4f;
            float farDist = Math.max(nearDist + 0.5f, cfg.nearbyFadeRadius);
            return CW_FADE_PARAMS.set(minAlpha, nearDist, farDist, 0.0f);
        });
    }
}
