package io.github.justcnds.cinematicwheel.client.render;

import io.github.justcnds.cinematicwheel.client.state.WheelState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Clean minimal HUD overlay rendering only the bottom-center selected weapon name
 * (hidden during F8 live preview). Weapon glow now runs in BlurEffectMixin's
 * hardware-depth-tested post-Iris shader (or optional shader-native RenderTypes.eyes)
 * so it respects 3D player occlusion and follows each item's exact silhouette.
 */
public final class WheelOverlayRenderer {
    private WheelOverlayRenderer() {}

    public static void extract(GuiGraphicsExtractor graphics) {
        if (!WheelState.isVisible()) {
            FloatingWeaponWorldRenderer.clearProjectedGlows();
            return;
        }

        // Avoid overlapping text while the live tuner panel is open
        if (WheelState.isPreviewMode()) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        float p = WheelState.getEasedProgress();
        if (p <= 0.005f) return;

        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        Font font = mc.font;
        int centerX = width / 2;
        int labelY = height - 42;
        int textAlpha = Math.min(255, Math.max(4, Math.round(255.0f * p)));

        List<WheelState.WheelEntry> entries = WheelState.getEntries();
        if (entries.isEmpty()) {
            return;
        }

        WheelState.WheelEntry sel = WheelState.getSelectedEntry();
        if (sel != null) {
            graphics.centeredText(font, Component.literal(sel.displayName()),
                    centerX, labelY, (textAlpha << 24) | 0xFFFFFF);
        }
    }
}
