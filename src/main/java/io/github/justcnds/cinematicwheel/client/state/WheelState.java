package io.github.justcnds.cinematicwheel.client.state;

import io.github.justcnds.cinematicwheel.config.WheelConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Lock-free, frame-locked real-time animation controller for the 3D floating weapon wheel.
 *
 * CRITICAL: updateFrame() is called EXACTLY ONCE per rendered frame inside Camera.update()
 * (before alignWithEntity / calculateFov / entity rendering / HUD rendering). Every mixin
 * and renderer reads the frozen frameEasedProgress / frameOrbitYaw snapshot so camera
 * detachment, orbit swing, FOV, player fade, first-person hand, and HUD NEVER tear or flash.
 */
public final class WheelState {
    public record WheelEntry(int inventorySlot, String displayName, ItemStack displayStack) {
        public WheelEntry(int inventorySlot, String displayName) {
            this(inventorySlot, displayName, ItemStack.EMPTY);
        }
    }

    private static final float BASE_MAX_LOOK_YAW = 22.0f;
    private static final float BASE_MAX_LOOK_PITCH = 12.0f;

    private static boolean open = false;
    private static boolean previewMode = false;
    private static boolean previewClosingReplay = false;
    private static float previewReplayHoldSec = 0.0f;
    private static float openProgress = 0.0f;
    private static float frameEasedProgress = 0.0f;
    private static float prevFrameEasedProgress = 0.0f;
    private static float orbitProgress = 0.0f;
    private static float frameOrbitYaw = 0.0f;
    private static float hudReturnProgress = 1.0f;
    private static float handReturnProgress = 1.0f;
    private static float swayTimeSec = 0.0f;
    private static float walkSwayPhase = 0.0f;
    private static float walkSwayBlend = 0.0f;
    private static float frameSwayX = 0.0f;
    private static float frameSwayY = 0.0f;
    private static float frameSwayRoll = 0.0f;
    private static float frameSwayPitch = 0.0f;
    private static float spinIntroAngle = 0.0f;
    private static float currentWheelAngle = 0.0f;
    private static float targetWheelAngle = 0.0f;
    private static float wheelAngularVel = 0.0f;
    private static float targetLookYaw = 0.0f;
    private static float targetLookPitch = 0.0f;
    private static float currentLookYaw = 0.0f;
    private static float currentLookPitch = 0.0f;
    private static int selectedIndex = 0;
    private static long lastNanoTime = System.nanoTime();
    private static final List<WheelEntry> entries = new ArrayList<>();
    private static float[] focusWeights = new float[0];
    private static float[] axialSpinAngles = new float[0];
    private static float anchorHeightFrom = -1.0f;
    private static float anchorHeightTarget = -1.0f;
    private static float anchorHeightCurrent = -1.0f;
    private static float anchorHeightAnim = 1.0f;
    private static float closeStartProgress = 0.0f;
    private static float closeStartOrbit = 0.0f;
    private static float closeAnimT = 1.0f;

    private WheelState() {}

    public static boolean isOpen() {
        return open || (previewMode && !previewClosingReplay);
    }

    public static boolean isPreviewMode() {
        return previewMode;
    }

    public static void setPreviewMode(boolean active, List<WheelEntry> previewEntries, int initialSelected) {
        if (active) {
            boolean wasPreview = previewMode;
            previewMode = true;
            previewClosingReplay = false;
            previewReplayHoldSec = 0.0f;
            entries.clear();
            if (previewEntries != null) {
                entries.addAll(previewEntries);
            }
            selectedIndex = entries.isEmpty() ? 0 : Math.floorMod(initialSelected, entries.size());
            ensureFocusWeights(selectedIndex);
            targetWheelAngle = angleForIndex(selectedIndex, entries.size());
            currentWheelAngle = targetWheelAngle;
            wheelAngularVel = 0.0f;
            targetLookYaw = 0.0f;
            targetLookPitch = 0.0f;
            currentLookYaw = 0.0f;
            currentLookPitch = 0.0f;
            if (!wasPreview) {
                // Play the exact same real enter animation as pressing Alt
                spinIntroAngle = (float) (Math.PI * 1.15);
                openProgress = 0.0f;
                frameEasedProgress = 0.0f;
                prevFrameEasedProgress = 0.0f;
                orbitProgress = 0.0f;
                frameOrbitYaw = 0.0f;
                WheelConfig cfg = WheelConfig.get();
                if (cfg.enableWeaponSelectSpin && selectedIndex >= 0 && selectedIndex < axialSpinAngles.length) {
                    axialSpinAngles[selectedIndex] = -360.0f * cfg.weaponSelectSpinTurns;
                }
            }
            hudReturnProgress = 0.0f;
            handReturnProgress = 0.0f;
            lastNanoTime = System.nanoTime();
        } else {
            if (previewMode && frameEasedProgress > 0.0005f) {
                closeStartProgress = frameEasedProgress;
                closeStartOrbit = frameOrbitYaw;
                closeAnimT = 0.0f;
            }
            previewMode = false;
            previewClosingReplay = false;
            previewReplayHoldSec = 0.0f;
            targetLookYaw = 0.0f;
            targetLookPitch = 0.0f;
        }
    }

    /**
     * Plays the full exit animation down to 0, holds briefly, then plays the full enter animation
     * inside F8 preview mode so wheelOpenSpeed / wheelCloseSpeed / cameraOrbitSpeed can be tuned live.
     */
    public static void replayPreviewAnimation() {
        if (!previewMode) return;
        closeStartProgress = Math.max(frameEasedProgress, 0.05f);
        closeStartOrbit = frameOrbitYaw;
        closeAnimT = 0.0f;
        previewClosingReplay = true;
        previewReplayHoldSec = 0.22f;
        targetLookYaw = 0.0f;
        targetLookPitch = 0.0f;
    }

    public static boolean isVisible() {
        return open || (previewMode && !previewClosingReplay) || frameEasedProgress > 0.002f;
    }

    public static float getOpenProgress() {
        return openProgress;
    }

    public static float getEasedProgress() {
        return frameEasedProgress;
    }

    public static float getPrevEasedProgress() {
        return prevFrameEasedProgress;
    }

    public static float getOrbitEntryYaw() {
        return frameOrbitYaw;
    }

    public static float getHudReturnProgress() {
        return hudReturnProgress;
    }

    public static float getHudReturnEased() {
        float inv = 1.0f - hudReturnProgress;
        return 1.0f - inv * inv * inv * inv;
    }

    public static float getHandReturnProgress() {
        return handReturnProgress;
    }

    public static float getHandReturnEased() {
        float inv = 1.0f - handReturnProgress;
        return 1.0f - inv * inv * inv * inv;
    }

    public static float getFrameSwayX() {
        return frameSwayX;
    }

    public static float getFrameSwayY() {
        return frameSwayY;
    }

    public static float getFrameSwayRoll() {
        return frameSwayRoll;
    }

    public static float getFrameSwayPitch() {
        return frameSwayPitch;
    }

    public static float getCameraYawOffset() {
        return currentLookYaw;
    }

    public static float getCameraPitchOffset() {
        return currentLookPitch;
    }

    public static void addLookInput(double dx, double dy) {
        WheelConfig cfg = WheelConfig.get();
        float maxYaw = BASE_MAX_LOOK_YAW * cfg.cameraLookRange;
        float maxPitch = BASE_MAX_LOOK_PITCH * cfg.cameraLookRange;
        float sens = cfg.cameraLookSensitivity;
        targetLookYaw = clamp(targetLookYaw + (float) (dx * sens), -maxYaw, maxYaw);
        targetLookPitch = clamp(targetLookPitch + (float) (dy * sens), -maxPitch, maxPitch);
    }

    public static float getFocusWeight(int index) {
        if (index < 0 || index >= focusWeights.length) {
            return (index == selectedIndex) ? 1.0f : 0.0f;
        }
        float t = clamp(focusWeights[index], 0.0f, 1.0f);
        // Smooth cubic ease-in-out so highlight/glow/light swells in and fades out gently
        return t * t * (3.0f - 2.0f * t);
    }

    public static float getSmoothedBbHeight(float fallbackHeight) {
        return anchorHeightCurrent > 0.0f ? anchorHeightCurrent : fallbackHeight;
    }

    public static float getAxialSpinDegrees(int index) {
        if (index < 0 || index >= axialSpinAngles.length) {
            return 0.0f;
        }
        return axialSpinAngles[index];
    }

    public static float getDisplayAngleRadians() {
        return currentWheelAngle + spinIntroAngle;
    }

    public static int getSelectedIndex() {
        return selectedIndex;
    }

    public static List<WheelEntry> getEntries() {
        return entries;
    }

    public static WheelEntry getSelectedEntry() {
        if (entries.isEmpty()) return null;
        int idx = Math.floorMod(selectedIndex, entries.size());
        return entries.get(idx);
    }

    public static void openWheel(List<WheelEntry> scanned, int initialSelectedIndex) {
        entries.clear();
        entries.addAll(scanned);
        if (!open) {
            open = true;
            spinIntroAngle = (float) (Math.PI * 1.15);
            wheelAngularVel = 0.0f;
            targetLookYaw = 0.0f;
            targetLookPitch = 0.0f;
            selectedIndex = entries.isEmpty() ? 0 : Math.floorMod(initialSelectedIndex, entries.size());
            ensureFocusWeights(selectedIndex);
            WheelConfig cfg = WheelConfig.get();
            if (cfg.enableWeaponSelectSpin && selectedIndex >= 0 && selectedIndex < axialSpinAngles.length) {
                axialSpinAngles[selectedIndex] = -360.0f * cfg.weaponSelectSpinTurns;
            }
            targetWheelAngle = angleForIndex(selectedIndex, entries.size());
            currentWheelAngle = targetWheelAngle;
            hudReturnProgress = 0.0f;
            handReturnProgress = 0.0f;
            lastNanoTime = System.nanoTime();
        }
    }

    public static void closeWheel() {
        if (open) {
            closeStartProgress = frameEasedProgress;
            closeStartOrbit = frameOrbitYaw;
            closeAnimT = 0.0f;
        }
        open = false;
        targetLookYaw = 0.0f;
        targetLookPitch = 0.0f;
    }

    public static void scrollSelection(int deltaSteps) {
        if (!isOpen() || entries.isEmpty() || deltaSteps == 0) return;
        int count = entries.size();
        int prevIdx = Math.floorMod(selectedIndex, count);
        selectedIndex = Math.floorMod(selectedIndex + deltaSteps, count);
        // Accumulate unwrapped continuous angle so rapid scrolling always completes full 360-deg orbits!
        targetWheelAngle -= (float) (deltaSteps * (Math.PI * 2.0 / count));
        WheelConfig cfg = WheelConfig.get();
        if (cfg.enableWeaponSelectSpin) {
            if (axialSpinAngles.length != count) {
                axialSpinAngles = new float[count];
            }
            float spinDeg = 360.0f * cfg.weaponSelectSpinTurns;
            float dir = (deltaSteps >= 0) ? 1.0f : -1.0f;
            // New selected weapon spins IN along its shaft axis; previous weapon spins OUT!
            axialSpinAngles[selectedIndex] = -dir * spinDeg;
            if (prevIdx != selectedIndex) {
                axialSpinAngles[prevIdx] = dir * spinDeg;
            }
        }
    }

    public static void updateFrame() {
        long now = System.nanoTime();
        float dt = Math.min(0.05f, Math.max(0.0001f, (now - lastNanoTime) * 1e-9f));
        lastNanoTime = now;

        prevFrameEasedProgress = frameEasedProgress;

        WheelConfig cfg = WheelConfig.get();
        if (isOpen()) {
            closeAnimT = 1.0f;
            float openSpeed = cfg.wheelOpenSpeed;
            openProgress += (1.0f - openProgress) * (1.0f - (float) Math.exp(-openSpeed * dt));
            float t = openProgress;
            frameEasedProgress = 1.0f - (1.0f - t) * (1.0f - t) * (1.0f - t);

            // Plan A cinematic orbit-in: brisk start, silky exponential ease-out glide settling at cameraOrbitYaw
            orbitProgress += (1.0f - orbitProgress) * (1.0f - (float) Math.exp(-cfg.cameraOrbitSpeed * dt));
            float o = orbitProgress;
            float easedOrbit = 1.0f - (1.0f - o) * (1.0f - o);
            frameOrbitYaw = easedOrbit * cfg.cameraOrbitYaw;
        } else {
            // Smooth cubic ease-in-out return to exact 0.000° / 0.000m first-person alignment
            // so releasing Alt NEVER snaps or leaves a 3-5° residual offset!
            float closeDur = clamp(3.8f / Math.max(1.5f, cfg.wheelCloseSpeed), 0.30f, 0.70f);
            if (closeAnimT < 1.0f && closeStartProgress > 0.0005f) {
                closeAnimT = Math.min(1.0f, closeAnimT + dt / closeDur);
                float remain = 1.0f - closeAnimT;
                float smoothRemain = remain * remain * (3.0f - 2.0f * remain);
                frameEasedProgress = closeStartProgress * smoothRemain;
                frameOrbitYaw = closeStartOrbit * smoothRemain;
                openProgress = frameEasedProgress;
                orbitProgress = (Math.abs(cfg.cameraOrbitYaw) > 0.001f)
                        ? clamp(frameOrbitYaw / cfg.cameraOrbitYaw, 0.0f, 1.0f)
                        : frameEasedProgress;
            } else {
                openProgress = 0.0f;
                orbitProgress = 0.0f;
                frameEasedProgress = 0.0f;
                frameOrbitYaw = 0.0f;
            }
            if (frameEasedProgress < 0.0005f) {
                openProgress = 0.0f;
                orbitProgress = 0.0f;
                frameEasedProgress = 0.0f;
                frameOrbitYaw = 0.0f;
                if (previewMode && previewClosingReplay) {
                    previewReplayHoldSec -= dt;
                    if (previewReplayHoldSec <= 0.0f) {
                        previewClosingReplay = false;
                        spinIntroAngle = (float) (Math.PI * 1.15);
                        if (cfg.enableWeaponSelectSpin && selectedIndex >= 0 && selectedIndex < axialSpinAngles.length) {
                            axialSpinAngles[selectedIndex] = -360.0f * cfg.weaponSelectSpinTurns;
                        }
                        WheelSoundHelper.playOpen();
                    }
                }
            }
        }

        // Post-close ease-out timers (no ease-in on open; smooth ease-out on return)
        if (isOpen()) {
            hudReturnProgress = 0.0f;
            handReturnProgress = 0.0f;
        } else {
            if (frameEasedProgress < 0.25f) {
                hudReturnProgress = Math.min(1.0f, hudReturnProgress + dt / 0.38f);
            }
            if (frameEasedProgress <= 0.005f) {
                handReturnProgress = Math.min(1.0f, handReturnProgress + dt / 0.38f);
            }
        }

        // Custom subtle cinematic camera sway (independent of vanilla View Bobbing setting)
        swayTimeSec += dt;
        float targetWalkBlend = 0.0f;
        float walkSpeedFactor = 1.0f;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player != null) {
            float rawBbH = player.getBbHeight();
            if (!isVisible() || anchorHeightCurrent <= 0.0f) {
                anchorHeightFrom = rawBbH;
                anchorHeightTarget = rawBbH;
                anchorHeightCurrent = rawBbH;
                anchorHeightAnim = 1.0f;
            } else {
                if (Math.abs(rawBbH - anchorHeightTarget) > 0.01f) {
                    anchorHeightFrom = anchorHeightCurrent;
                    anchorHeightTarget = rawBbH;
                    anchorHeightAnim = 0.0f;
                }
                if (anchorHeightAnim < 1.0f) {
                    anchorHeightAnim = Math.min(1.0f, anchorHeightAnim + dt / 0.26f);
                    float s = anchorHeightAnim * anchorHeightAnim * (3.0f - 2.0f * anchorHeightAnim);
                    anchorHeightCurrent = anchorHeightFrom + (anchorHeightTarget - anchorHeightFrom) * s;
                } else {
                    anchorHeightCurrent = anchorHeightTarget;
                }
            }
        } else {
            anchorHeightCurrent = -1.0f;
        }
        if (player != null && player.onGround()) {
            double hSpeed = player.getDeltaMovement().horizontalDistance();
            if (hSpeed > 0.02) {
                targetWalkBlend = clamp((float) (hSpeed / 0.25), 0.0f, 1.0f);
                walkSpeedFactor = clamp((float) (0.75 + hSpeed * 1.4), 0.75f, 1.25f);
            }
        }
        walkSwayBlend += (targetWalkBlend - walkSwayBlend) * (1.0f - (float) Math.exp(-6.0f * dt));
        if (walkSwayBlend > 0.01f) {
            walkSwayPhase += dt * 3.8f * walkSpeedFactor;
        }

        float swayAmp = frameEasedProgress * cfg.cameraSwayStrength;
        if (swayAmp > 0.001f) {
            // Keep the gentle standing breathing drift; add only an ultra-subtle walking cadence
            float breatheX = (float) Math.sin(swayTimeSec * 1.35) * 0.022f;
            float breatheY = (float) Math.sin(swayTimeSec * 0.95 + 0.7) * 0.026f;
            float breatheRoll = (float) Math.sin(swayTimeSec * 1.10 + 1.4) * 0.65f;
            float breathePitch = (float) Math.cos(swayTimeSec * 0.88) * 0.45f;

            float walkX = (float) Math.sin(walkSwayPhase) * 0.012f * walkSwayBlend;
            float walkY = ((float) Math.abs(Math.cos(walkSwayPhase)) - 0.5f) * 0.012f * walkSwayBlend;
            float walkRoll = (float) Math.sin(walkSwayPhase) * 0.28f * walkSwayBlend;
            float walkPitch = (float) Math.cos(walkSwayPhase * 2.0) * 0.16f * walkSwayBlend;

            frameSwayX = (breatheX + walkX) * swayAmp;
            frameSwayY = (breatheY + walkY) * swayAmp;
            frameSwayRoll = (breatheRoll + walkRoll) * swayAmp;
            frameSwayPitch = (breathePitch + walkPitch) * swayAmp;
        } else {
            frameSwayX = 0.0f;
            frameSwayY = 0.0f;
            frameSwayRoll = 0.0f;
            frameSwayPitch = 0.0f;
        }

        spinIntroAngle *= (float) Math.exp(-5.8f * dt);
        if (Math.abs(spinIntroAngle) < 0.001f) {
            spinIntroAngle = 0.0f;
        }

        // Unwrapped spring-damper so fast scrolling NEVER cancels or reverses full-circle orbits
        float diff = targetWheelAngle - currentWheelAngle;
        float accel = diff * cfg.wheelSpinStiffness - wheelAngularVel * cfg.wheelSpinDamping;
        wheelAngularVel += accel * dt;
        currentWheelAngle += wheelAngularVel * dt;
        // Re-center modulo 2*PI only once fully settled to preserve float precision
        if (Math.abs(targetWheelAngle - currentWheelAngle) < 0.001f && Math.abs(wheelAngularVel) < 0.002f) {
            float twoPi = (float) (Math.PI * 2.0);
            float shift = (float) (Math.floor(targetWheelAngle / twoPi) * twoPi);
            if (Math.abs(shift) > 0.001f) {
                targetWheelAngle -= shift;
                currentWheelAngle -= shift;
            }
        }

        // Heavily damped smooth camera parallax sway (head stays locked still!)
        float lookLerp = 1.0f - (float) Math.exp(-6.5f * dt);
        currentLookYaw += (targetLookYaw - currentLookYaw) * lookLerp;
        currentLookPitch += (targetLookPitch - currentLookPitch) * lookLerp;
        if (Math.abs(targetLookYaw - currentLookYaw) < 0.005f) currentLookYaw = targetLookYaw;
        if (Math.abs(targetLookPitch - currentLookPitch) < 0.005f) currentLookPitch = targetLookPitch;

        int count = entries.size();
        if (focusWeights.length != count) {
            ensureFocusWeights(selectedIndex);
        }
        if (axialSpinAngles.length != count) {
            axialSpinAngles = new float[count];
        }
        float spinDecay = (float) Math.exp(-6.2f * dt);
        float focusStep = dt / 0.20f; // 0.20s snappy ease-in-out transition between selected and unselected
        for (int i = 0; i < count; i++) {
            float targetFocus = (i == selectedIndex) ? 1.0f : 0.0f;
            float cur = focusWeights[i];
            if (cur < targetFocus) {
                focusWeights[i] = Math.min(targetFocus, cur + focusStep);
            } else if (cur > targetFocus) {
                focusWeights[i] = Math.max(targetFocus, cur - focusStep);
            }
            axialSpinAngles[i] *= spinDecay;
            if (Math.abs(axialSpinAngles[i]) < 0.15f) {
                axialSpinAngles[i] = 0.0f;
            }
        }
    }

    public static void updateRealTime() {
        // Frozen per frame; driven exclusively by updateFrame() in Camera.update().
    }

    private static void ensureFocusWeights(int activeIdx) {
        int count = entries.size();
        focusWeights = new float[count];
        axialSpinAngles = new float[count];
        for (int i = 0; i < count; i++) {
            focusWeights[i] = (i == activeIdx) ? 1.0f : 0.0f;
        }
    }

    /** Exact historical Minecraft float clamp semantics, independent of patch-specific Mth APIs. */
    public static float clampCompat(float v, float min, float max) {
        return v < min ? min : Math.min(v, max);
    }

    private static float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }

    private static float angleForIndex(int idx, int count) {
        if (count <= 0) return 0.0f;
        return (float) (-idx * (Math.PI * 2.0 / count));
    }

    private static float wrapAngle(float a) {
        double twoPi = Math.PI * 2.0;
        double r = a % twoPi;
        if (r > Math.PI) r -= twoPi;
        if (r < -Math.PI) r += twoPi;
        return (float) r;
    }
}
