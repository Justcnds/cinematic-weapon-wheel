package io.github.justcnds.cinematicwheel.client.state;

import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;

/**
 * Bridge implemented by CameraShoulderMixin so Forge/NeoForge ViewportEvent.ComputeCameraAngles
 * (EventPriority.LOWEST) can re-assert our over-the-shoulder camera pose after third-person mods
 * such as Leawind's Third Person, Shoulder Surfing, or Better Third Person.
 */
public interface WheelCameraBridge {
    void cw$reapplyCamera(Vec3 pos, float yaw, float pitch);

    final class State {
        private static boolean active = false;
        private static Vec3 lastPos = Vec3.ZERO;
        private static float lastYaw = 0.0f;
        private static float lastPitch = 0.0f;

        private State() {}

        public static void clear() {
            active = false;
        }

        public static void record(Vec3 pos, float yaw, float pitch) {
            active = true;
            lastPos = pos;
            lastYaw = yaw;
            lastPitch = pitch;
        }

        public static boolean isActive() {
            return active;
        }

        public static float getYaw() {
            return lastYaw;
        }

        public static float getPitch() {
            return lastPitch;
        }

        public static void reapply(Camera camera) {
            if (active && camera instanceof WheelCameraBridge bridge) {
                bridge.cw$reapplyCamera(lastPos, lastYaw, lastPitch);
            }
        }
    }
}
