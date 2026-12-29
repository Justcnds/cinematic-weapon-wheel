package io.github.justcnds.cinematicwheel.client.state;

import io.github.justcnds.cinematicwheel.config.WheelConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;

/**
 * Singleplayer-only smooth bullet-time slow motion ("升格") using vanilla TickRateManager.
 * Multiplayer servers are never slowed down.
 */
public final class WheelSlowMoController {
    private static final float VANILLA_TPS = 20.0f;
    private static boolean slowMoActive = false;
    private static float currentTps = VANILLA_TPS;

    private WheelSlowMoController() {}

    public static void update(Minecraft mc) {
        if (mc == null || !mc.hasSingleplayerServer()) {
            slowMoActive = false;
            currentTps = VANILLA_TPS;
            return;
        }
        MinecraftServer server = mc.getSingleplayerServer();
        if (server == null) return;

        WheelConfig cfg = WheelConfig.get();
        // Only apply true world tick-rate slow-mo when playing truly solo (even if opened to LAN,
        // once a second player joins we smoothly restore 20 TPS so friends aren't slowed down).
        boolean isSolo = server.getPlayerCount() <= 1;
        boolean wantSlow = isSolo && WheelState.isOpen() && cfg.enableSingleplayerSlowMotion;
        float targetTps = wantSlow
                ? Math.max(1.0f, VANILLA_TPS * cfg.slowMotionRate)
                : VANILLA_TPS;

        // Smooth ramp so entering/exiting bullet time feels cinematic rather than abrupt
        float lerp = wantSlow ? 0.35f : 0.45f;
        currentTps += (targetTps - currentTps) * lerp;
        if (Math.abs(targetTps - currentTps) < 0.15f) {
            currentTps = targetTps;
        }

        if (wantSlow || slowMoActive) {
            //? if >= 1.20.4 {
            server.tickRateManager().setTickRate(currentTps);
            slowMoActive = currentTps < VANILLA_TPS - 0.05f;
            if (!slowMoActive) {
                server.tickRateManager().setTickRate(VANILLA_TPS);
            }
            //?} else {
            /*slowMoActive = false;
            currentTps = VANILLA_TPS;
            *///?}
        }
    }

    public static void resetImmediately(Minecraft mc) {
        //? if >= 1.20.4 {
        if (mc != null && mc.hasSingleplayerServer() && mc.getSingleplayerServer() != null && slowMoActive) {
            mc.getSingleplayerServer().tickRateManager().setTickRate(VANILLA_TPS);
        }
        //?}
        slowMoActive = false;
        currentTps = VANILLA_TPS;
    }
}
