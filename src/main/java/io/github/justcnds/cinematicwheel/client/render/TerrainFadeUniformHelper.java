package io.github.justcnds.cinematicwheel.client.render;

import net.minecraft.util.Mth;
import io.github.justcnds.cinematicwheel.client.state.WheelState;
import io.github.justcnds.cinematicwheel.config.WheelConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector4f;

/**
 * Shared per-frame uniform calculator for smooth screen-door terrain fade
 * across Vanilla, Sodium (shaders off), and Iris (shaders on).
 */
public final class TerrainFadeUniformHelper {
    private static double smoothedFeetY = Double.NaN;
    private static long lastFeetNanos = System.nanoTime();
    private static Vec3 lastCameraPos = Vec3.ZERO;

    private TerrainFadeUniformHelper() {}

    public static void computeFromMainCamera(Vector4f outFadePos, Vector4f outFadeParams) {
        compute(lastCameraPos, outFadePos, outFadeParams);
    }

    public static void compute(Vec3 camPos, Vector4f outFadePos, Vector4f outFadeParams) {
        if (camPos != null) {
            lastCameraPos = camPos;
        }
        WheelConfig cfg = WheelConfig.get();
        float minAlpha = WheelState.clampCompat(cfg.nearbyEntityMinAlpha, 0.05f, 1.0f);
        float nearDist = 1.4f;
        float farDist = Math.max(nearDist + 0.5f, cfg.nearbyFadeRadius);
        outFadeParams.set(minAlpha, nearDist, farDist, 0.0f);

        float p = WheelState.getEasedProgress();
        Minecraft mc = Minecraft.getInstance();
        if (!cfg.enableNearbyFade || p <= 0.005f || mc == null || mc.player == null || camPos == null) {
            smoothedFeetY = Double.NaN;
            lastFeetNanos = System.nanoTime();
            outFadePos.set(0.0f, 0.0f, 0.0f, 0.0f);
            return;
        }

        float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        Vec3 playerPos = mc.player.getPosition(pt);
        long now = System.nanoTime();
        double dt = Math.min(0.05, Math.max(0.0, (now - lastFeetNanos) * 1e-9));
        lastFeetNanos = now;
        if (Double.isNaN(smoothedFeetY) || Math.abs(playerPos.y - smoothedFeetY) > 12.0) {
            smoothedFeetY = playerPos.y;
        } else {
            double k = 1.0 - Math.exp(-dt * 4.2);
            smoothedFeetY += (playerPos.y - smoothedFeetY) * k;
        }

        outFadePos.set(
                (float) (playerPos.x - camPos.x),
                (float) (smoothedFeetY - camPos.y),
                (float) (playerPos.z - camPos.z),
                p
        );
    }
}
