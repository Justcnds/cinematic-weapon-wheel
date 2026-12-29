package io.github.justcnds.cinematicwheel.client.gui;

import io.github.justcnds.cinematicwheel.client.state.ToolScanner;
import io.github.justcnds.cinematicwheel.client.state.WheelSoundHelper;
import io.github.justcnds.cinematicwheel.client.state.WheelState;
import io.github.justcnds.cinematicwheel.config.WheelConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.IntConsumer;

/**
 * Tabbed, non-pausing in-game Live Tuner (default key: F8).
 * Anchored cleanly on the left edge with NO blurred backdrop so the player, camera framing,
 * orbit angle, DoF bokeh, HDR weapon bloom glow, lighting, and orbiting 3D weapon ring
 * remain fully visible and update live on every drag.
 * Supports 5 categories (镜头 / 轮盘 / 辉光 / 画质 / 手感) + mouse-wheel spinning during preview.
 */
public final class TunerScreen extends Screen {
    private static final int PANEL_X = 6;
    private static final int PANEL_Y = 6;
    private static final int PAD_X = 6;
    private static final int COL_GAP = 4;
    private static final int COL_W = 114;
    private static final int CONTENT_W = COL_W * 2 + COL_GAP;
    private static final int PANEL_W = CONTENT_W + PAD_X * 2;
    private static final int CTRL_H = 16;
    private static final int ROW_STEP = 18;
    private static final int TAB_H = 16;

    private static final String[] TAB_NAMES = {"镜头", "轮盘", "辉光", "画质", "手感"};

    private int activeTab = 0;
    private int currentPanelH = 200;
    private int gridOriginX;
    private int gridOriginY;
    private int gridIndex;
    private String statusText = "";
    private long statusExpireNanos = 0L;

    public TunerScreen() {
        super(Component.literal("轮盘实时调试"));
    }


    @Override
    protected void init() {
        super.init();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && !WheelState.isPreviewMode()) {
            List<WheelState.WheelEntry> items = ToolScanner.scanForActivePreset(mc.player);
            int idx = ToolScanner.findIndexForSlot(items, io.github.justcnds.cinematicwheel.client.state.EquipHelper.getSelectedSlot(mc.player.getInventory()));
            WheelState.setPreviewMode(true, items, idx);
            WheelSoundHelper.playOpen();
        }

        WheelConfig cfg = WheelConfig.get();
        int x = PANEL_X + PAD_X;
        int y = PANEL_Y + 18;

        // 5 Category Tabs
        int tabGap = 2;
        int tabW = (CONTENT_W - tabGap * (TAB_NAMES.length - 1)) / TAB_NAMES.length;
        for (int i = 0; i < TAB_NAMES.length; i++) {
            final int tabIdx = i;
            String label = (i == activeTab) ? ("[" + TAB_NAMES[i] + "]") : TAB_NAMES[i];
            Consumer<Button> activate = btn -> {
                if (activeTab != tabIdx) {
                    activeTab = tabIdx;
                    this.clearWidgets();
                    this.init();
                }
            };
            Button tabBtn = Button.builder(Component.literal(label), activate::accept).bounds(x + i * (tabW + tabGap), y, tabW, TAB_H).build();
            addRenderableWidget(tabBtn);
        }
        y += TAB_H + 5;

        gridOriginX = x;
        gridOriginY = y;
        gridIndex = 0;

        switch (activeTab) {
            case 0 -> buildCameraTab(cfg);
            case 1 -> buildWheelTab(cfg);
            case 2 -> buildGlowTab(cfg);
            case 3 -> buildVisualTab(cfg);
            case 4 -> buildFeelTab(cfg);
            default -> buildCameraTab(cfg);
        }

        int rows = (gridIndex + 1) / 2;
        y = gridOriginY + rows * ROW_STEP + 4;
        int gap = 3;
        int bw = (CONTENT_W - gap * 3) / 4;
        int lastW = CONTENT_W - (bw + gap) * 3;
        addRenderableWidget(Button.builder(Component.literal("保存"), btn -> {
            cfg.save();
            WheelSoundHelper.playEquip();
            statusText = "已保存到 cinematicwheel.json";
            statusExpireNanos = System.nanoTime() + 2_500_000_000L;
        }).bounds(x, y, bw, 16).build());

        addRenderableWidget(Button.builder(Component.literal("重播动画"), btn -> {
            WheelState.replayPreviewAnimation();
            statusText = "正在重播退出与进入动画...";
            statusExpireNanos = System.nanoTime() + 2_000_000_000L;
        }).bounds(x + (bw + gap), y, bw, 16).build());

        addRenderableWidget(Button.builder(Component.literal("重置"), btn -> {
            cfg.resetToDefaults();
            cfg.save();
            this.clearWidgets();
            this.init();
            statusText = "已恢复默认配置";
            statusExpireNanos = System.nanoTime() + 2_000_000_000L;
        }).bounds(x + (bw + gap) * 2, y, bw, 16).build());

        addRenderableWidget(Button.builder(Component.literal("关闭"), btn -> {
            this.onClose();
        }).bounds(x + (bw + gap) * 3, y, lastW, 16).build());

        currentPanelH = (y - PANEL_Y) + 16 + 14;
    }

    private int cellX() {
        return gridOriginX + (gridIndex % 2) * (COL_W + COL_GAP);
    }

    private int cellY() {
        return gridOriginY + (gridIndex / 2) * ROW_STEP;
    }

    private void addCell(net.minecraft.client.gui.components.AbstractWidget widget) {
        addRenderableWidget(widget);
        gridIndex++;
    }

    private void buildCameraTab(WheelConfig cfg) {
        addCell(slider(cellX(), cellY(), "绕转角", cfg.cameraOrbitYaw, -90.0, 90.0,
                v -> cfg.cameraOrbitYaw = (float) v));
        addCell(slider(cellX(), cellY(), "绕转缓动", cfg.cameraOrbitSpeed, 1.0, 12.0,
                v -> cfg.cameraOrbitSpeed = (float) v));
        addCell(slider(cellX(), cellY(), "镜头右偏", cfg.cameraShoulderOffset, 0.0, 2.5,
                v -> cfg.cameraShoulderOffset = (float) v));
        addCell(slider(cellX(), cellY(), "镜头距离", cfg.cameraDistance, 0.6, 5.0,
                v -> cfg.cameraDistance = (float) v));
        addCell(slider(cellX(), cellY(), "镜头上下", cfg.cameraUpOffset, -1.2, 1.2,
                v -> cfg.cameraUpOffset = (float) v));
        addCell(slider(cellX(), cellY(), "镜头俯角", cfg.targetPitch, -30.0, 60.0,
                v -> cfg.targetPitch = (float) v));
        addCell(slider(cellX(), cellY(), "视角FOV", cfg.targetFov, 20.0, 110.0,
                v -> cfg.targetFov = (float) v));
        addCell(slider(cellX(), cellY(), "微晃幅度", cfg.cameraLookRange, 0.0, 2.0,
                v -> cfg.cameraLookRange = (float) v));
        addCell(slider(cellX(), cellY(), "微晃灵敏", cfg.cameraLookSensitivity, 0.0, 0.15,
                v -> cfg.cameraLookSensitivity = (float) v));
        addCell(slider(cellX(), cellY(), "镜头微摇", cfg.cameraSwayStrength, 0.0, 2.0,
                v -> cfg.cameraSwayStrength = (float) v));
    }

    private void buildWheelTab(WheelConfig cfg) {
        addCell(toggle(cellX(), cellY(), "前区聚拢", () -> cfg.enableFrontCluster,
                b -> cfg.enableFrontCluster = b));
        addCell(intSlider(cellX(), cellY(), "可见数量", cfg.wheelVisibleCount, 2, 8,
                v -> cfg.wheelVisibleCount = v));
        addCell(slider(cellX(), cellY(), "可见张角", cfg.wheelFrontArcDeg, 35.0, 220.0,
                v -> cfg.wheelFrontArcDeg = (float) v));
        addCell(slider(cellX(), cellY(), "轮盘半径", cfg.weaponOrbitRadius, 0.35, 3.0,
                v -> cfg.weaponOrbitRadius = (float) v));
        addCell(slider(cellX(), cellY(), "轮盘高度", cfg.weaponAnchorHeight, 0.1, 1.3,
                v -> cfg.weaponAnchorHeight = (float) v));
        addCell(slider(cellX(), cellY(), "选中大小", cfg.weaponSelectedScale, 0.15, 2.0,
                v -> cfg.weaponSelectedScale = (float) v));
        addCell(slider(cellX(), cellY(), "未选大小", cfg.weaponUnselectedScale, 0.12, 1.5,
                v -> cfg.weaponUnselectedScale = (float) v));
        addCell(slider(cellX(), cellY(), "椭圆纵比", cfg.weaponVerticalScale, -1.0, 1.5,
                v -> cfg.weaponVerticalScale = (float) v));
        addCell(slider(cellX(), cellY(), "纵深倾角", cfg.weaponDepthScale, -1.5, 1.5,
                v -> cfg.weaponDepthScale = (float) v));
        addCell(slider(cellX(), cellY(), "选中前伸", cfg.weaponSelectedDepthOffset, -1.5, 1.5,
                v -> cfg.weaponSelectedDepthOffset = (float) v));
        addCell(slider(cellX(), cellY(), "选中抬升", cfg.weaponSelectedLift, -0.2, 0.4,
                v -> cfg.weaponSelectedLift = (float) v));
        addCell(slider(cellX(), cellY(), "选中歪斜", cfg.weaponSelectedTiltZ, -60.0, 60.0,
                v -> cfg.weaponSelectedTiltZ = (float) v));
        addCell(slider(cellX(), cellY(), "悬浮幅度", cfg.weaponHoverAmplitude, 0.0, 0.25,
                v -> cfg.weaponHoverAmplitude = (float) v));
        addCell(slider(cellX(), cellY(), "选中脉冲", cfg.weaponPulseAmplitude, 0.0, 0.15,
                v -> cfg.weaponPulseAmplitude = (float) v));
        addCell(Button.builder(Component.literal("背包风格: " + InventoryWheelOverlay.getThemeName(cfg.inventoryWheelTheme)), btn -> {
            cfg.inventoryWheelTheme = (cfg.inventoryWheelTheme + 1) % InventoryWheelOverlay.THEME_COUNT;
            btn.setMessage(Component.literal("背包风格: " + InventoryWheelOverlay.getThemeName(cfg.inventoryWheelTheme)));
            WheelSoundHelper.playScrollTick();
            statusText = "背包轮盘风格: " + InventoryWheelOverlay.getThemeName(cfg.inventoryWheelTheme);
            statusExpireNanos = System.nanoTime() + 2_000_000_000L;
        }).bounds(cellX(), cellY(), COL_W, CTRL_H).build());
        addCell(Button.builder(Component.literal("边框样式: " + InventoryWheelOverlay.getBorderStyleName(cfg.inventoryBorderStyle)), btn -> {
            cfg.inventoryBorderStyle = (cfg.inventoryBorderStyle + 1) % InventoryWheelOverlay.BORDER_STYLE_COUNT;
            btn.setMessage(Component.literal("边框样式: " + InventoryWheelOverlay.getBorderStyleName(cfg.inventoryBorderStyle)));
            WheelSoundHelper.playScrollTick();
            statusText = "高亮边框工艺: " + InventoryWheelOverlay.getBorderStyleName(cfg.inventoryBorderStyle);
            statusExpireNanos = System.nanoTime() + 2_000_000_000L;
        }).bounds(cellX(), cellY(), COL_W, CTRL_H).build());
    }

    private void buildGlowTab(WheelConfig cfg) {
        addCell(toggle(cellX(), cellY(), "武器辉光", () -> cfg.enableWeaponGlow,
                b -> cfg.enableWeaponGlow = b));
        addCell(toggle(cellX(), cellY(), "光影原生辉光", () -> cfg.useShaderNativeGlow,
                b -> cfg.useShaderNativeGlow = b));
        addCell(toggle(cellX(), cellY(), "选中星芒", () -> cfg.enableSelectedCoreFlare,
                b -> cfg.enableSelectedCoreFlare = b));
        addCell(slider(cellX(), cellY(), "选中亮度", cfg.weaponSelectedGlow, 0.0, 2.0,
                v -> cfg.weaponSelectedGlow = (float) v));
        addCell(slider(cellX(), cellY(), "未选亮度", cfg.weaponUnselectedGlow, 0.0, 1.5,
                v -> cfg.weaponUnselectedGlow = (float) v));
        addCell(slider(cellX(), cellY(), "选中范围", cfg.weaponSelectedGlowSize, 0.25, 3.0,
                v -> cfg.weaponSelectedGlowSize = (float) v));
        addCell(slider(cellX(), cellY(), "未选范围", cfg.weaponUnselectedGlowSize, 0.15, 2.0,
                v -> cfg.weaponUnselectedGlowSize = (float) v));
        addCell(hueSlider(cellX(), cellY(), cfg));
        addCell(slider(cellX(), cellY(), "色彩饱和", cfg.weaponGlowSaturation, 0.0, 1.0,
                v -> cfg.weaponGlowSaturation = (float) v));
    }

    private void buildVisualTab(WheelConfig cfg) {
        addCell(toggle(cellX(), cellY(), "景深压暗", () -> cfg.enableFocusPostEffect,
                b -> cfg.enableFocusPostEffect = b));
        addCell(dimSlider(cellX(), cellY(), cfg));
        addCell(dofSlider(cellX(), cellY(), cfg));
        addCell(toggle(cellX(), cellY(), "附魔粒子", () -> cfg.enableWheelParticles,
                b -> cfg.enableWheelParticles = b));
        addCell(toggle(cellX(), cellY(), "动态模糊", () -> cfg.enableMotionBlur,
                b -> cfg.enableMotionBlur = b));
        addCell(motionBlurSlider(cellX(), cellY(), cfg));
        addCell(toggle(cellX(), cellY(), "人物提亮", () -> cfg.playerFullBright,
                b -> cfg.playerFullBright = b));
        addCell(intSlider(cellX(), cellY(), "人物亮度", cfg.playerLightLevel, 0, 15,
                v -> cfg.playerLightLevel = v));
        addCell(intSlider(cellX(), cellY(), "选中亮度", cfg.weaponSelectedLight, 0, 15,
                v -> cfg.weaponSelectedLight = v));
        addCell(intSlider(cellX(), cellY(), "未选亮度", cfg.weaponUnselectedLight, 0, 15,
                v -> cfg.weaponUnselectedLight = v));
        addCell(toggle(cellX(), cellY(), "实体渐隐", () -> cfg.enableNearbyFade,
                b -> cfg.enableNearbyFade = b));
        addCell(slider(cellX(), cellY(), "近处透明", cfg.nearbyEntityMinAlpha, 0.05, 1.0,
                v -> cfg.nearbyEntityMinAlpha = (float) v));
        addCell(slider(cellX(), cellY(), "渐隐半径", cfg.nearbyFadeRadius, 2.5, 12.0,
                v -> cfg.nearbyFadeRadius = (float) v));
        addCell(toggle(cellX(), cellY(), "锁手臂动作", () -> cfg.lockPlayerArmPose,
                b -> cfg.lockPlayerArmPose = b));
    }

    private void buildFeelTab(WheelConfig cfg) {
        addCell(toggle(cellX(), cellY(), "子弹时间", () -> cfg.enableSingleplayerSlowMotion,
                b -> cfg.enableSingleplayerSlowMotion = b));
        addCell(slider(cellX(), cellY(), "慢动倍率", cfg.slowMotionRate, 0.05, 1.0,
                v -> cfg.slowMotionRate = (float) v));
        addCell(slider(cellX(), cellY(), "展开速度", cfg.wheelOpenSpeed, 2.0, 16.0,
                v -> cfg.wheelOpenSpeed = (float) v));
        addCell(slider(cellX(), cellY(), "关闭速度", cfg.wheelCloseSpeed, 3.0, 20.0,
                v -> cfg.wheelCloseSpeed = (float) v));
        addCell(slider(cellX(), cellY(), "旋转弹性", cfg.wheelSpinStiffness, 50.0, 300.0,
                v -> cfg.wheelSpinStiffness = (float) v));
        addCell(slider(cellX(), cellY(), "旋转阻尼", cfg.wheelSpinDamping, 8.0, 35.0,
                v -> cfg.wheelSpinDamping = (float) v));
        addCell(toggle(cellX(), cellY(), "柄轴自旋", () -> cfg.enableWeaponSelectSpin,
                b -> cfg.enableWeaponSelectSpin = b));
        addCell(slider(cellX(), cellY(), "自旋圈数", cfg.weaponSelectSpinTurns, 0.25, 2.0,
                v -> cfg.weaponSelectSpinTurns = (float) v));
        addCell(toggle(cellX(), cellY(), "轮盘音效", () -> cfg.enableSounds,
                b -> cfg.enableSounds = b));
        addCell(toggle(cellX(), cellY(), "联机广播", () -> cfg.broadcastWheelPose,
                b -> cfg.broadcastWheelPose = b));
        addCell(toggle(cellX(), cellY(), "显示他人轮盘", () -> cfg.showOtherPlayersWheel,
                b -> cfg.showOtherPlayersWheel = b));
    }

    private Button toggle(int x, int y, String label, BooleanSupplier getter, Consumer<Boolean> setter) {
        Consumer<Button> activate = btn -> {
            boolean next = !getter.getAsBoolean();
            setter.accept(next);
            btn.setMessage(toggleLabel(label, next));
        };
        Button button=Button.builder(toggleLabel(label,getter.getAsBoolean()),activate::accept).bounds(x,y,COL_W,CTRL_H).build();
        return button;
    }

    private static Component toggleLabel(String label, boolean on) {
        return Component.literal(label + ": " + (on ? "开" : "关"));
    }

    private static final class SimpleSlider extends AbstractSliderButton {
        private final java.util.function.DoubleFunction<Component> labelFn;
        private final DoubleConsumer applyFn;

        SimpleSlider(int x, int y, int width, int height, double initialNorm,
                     java.util.function.DoubleFunction<Component> labelFn, DoubleConsumer applyFn) {
            super(x, y, width, height, Component.empty(), initialNorm);
            this.labelFn = labelFn;
            this.applyFn = applyFn;
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            this.setMessage(labelFn.apply(this.value));
        }

        @Override
        protected void applyValue() {
            applyFn.accept(this.value);
        }
    }

    private AbstractSliderButton slider(int x, int y, String label, double current,
                                        double min, double max, DoubleConsumer setter) {
        double norm = Math.max(0.0, Math.min(1.0, (current - min) / (max - min)));
        return new SimpleSlider(x, y, COL_W, CTRL_H, norm,
                v -> {
                    double val = min + v * (max - min);
                    String fmt = (max - min >= 20.0) ? "%.0f" : ((max - min <= 0.3) ? "%.3f" : "%.2f");
                    return Component.literal(label + ": " + String.format(Locale.ROOT, fmt, val));
                },
                v -> setter.accept(min + v * (max - min)));
    }

    private AbstractSliderButton intSlider(int x, int y, String label, int current,
                                           int min, int max, IntConsumer setter) {
        double norm = Math.max(0.0, Math.min(1.0, (double) (current - min) / (max - min)));
        return new SimpleSlider(x, y, COL_W, CTRL_H, norm,
                v -> Component.literal(label + ": " + (int) Math.round(min + v * (max - min))),
                v -> setter.accept((int) Math.round(min + v * (max - min))));
    }

    private AbstractSliderButton hueSlider(int x, int y, WheelConfig cfg) {
        double norm = Math.max(0.0, Math.min(1.0, cfg.weaponGlowHue / 360.0));
        return new SimpleSlider(x, y, COL_W, CTRL_H, norm,
                v -> {
                    int deg = (int) Math.round(v * 360.0);
                    return Component.literal("色调:" + hueName(deg) + deg + "°");
                },
                v -> cfg.weaponGlowHue = (float) (v * 360.0));
    }

    private static String hueName(int deg) {
        int d = ((deg % 360) + 360) % 360;
        if (d < 18 || d >= 342) return "烈焰红";
        if (d < 52) return "暖金";
        if (d < 85) return "柠黄";
        if (d < 155) return "翡翠绿";
        if (d < 200) return "冰青";
        if (d < 250) return "星海蓝";
        if (d < 295) return "紫晶";
        return "樱粉";
    }

    private AbstractSliderButton motionBlurSlider(int x, int y, WheelConfig cfg) {
        double norm = Math.max(0.0, Math.min(1.0, cfg.motionBlurStrength / 1.5));
        return new SimpleSlider(x, y, COL_W, CTRL_H, norm,
                v -> Component.literal("模糊强度: " + Math.round((float) (v * 1.5) * 100) + "%"),
                v -> cfg.motionBlurStrength = (float) (v * 1.5));
    }

    private AbstractSliderButton dimSlider(int x, int y, WheelConfig cfg) {
        double norm = Math.max(0.0, Math.min(1.0, cfg.backgroundDimStrength));
        return new SimpleSlider(x, y, COL_W, CTRL_H, norm,
                v -> Component.literal("背景压暗: " + Math.round((float) v * 100) + "%"),
                v -> cfg.backgroundDimStrength = (float) v);
    }

    private AbstractSliderButton dofSlider(int x, int y, WheelConfig cfg) {
        double norm = Math.max(0.0, Math.min(1.0, cfg.dofStrength));
        return new SimpleSlider(x, y, COL_W, CTRL_H, norm,
                v -> {
                    float fv = (float) v;
                    String tier = (fv <= 0.12f) ? "关" : (fv < 0.42f ? "轻" : (fv < 0.75f ? "中" : "强"));
                    return Component.literal("景深:" + tier + " " + Math.round(fv * 100) + "%");
                },
                v -> cfg.dofStrength = (float) v);
    }

    //? if >= 1.20.2 {
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (verticalAmount != 0.0) {
            WheelState.scrollSelection(verticalAmount > 0.0 ? -1 : 1);
            WheelSoundHelper.playScrollTick();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }
    //?} else {
    /*@Override
    public boolean mouseScrolled(double mouseX, double mouseY, double verticalAmount) {
        if (verticalAmount != 0.0) {
            WheelState.scrollSelection(verticalAmount > 0.0 ? -1 : 1);
            WheelSoundHelper.playScrollTick();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, verticalAmount);
    }
    *///?}

    //? if >= 26.4 {
    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        // Deliberately empty: no blurred or dimmed full-screen backdrop so the live 3D scene stays crisp!
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        graphics.fill(PANEL_X, PANEL_Y, PANEL_X + PANEL_W, PANEL_Y + currentPanelH, 0xB810141E);
        int presetNum = WheelConfig.get().activeWheelPreset + 1;
        graphics.centeredText(this.font, Component.literal("轮盘调试 (F8) · 预设" + presetNum + " · 1~4切换"),
                PANEL_X + PANEL_W / 2, PANEL_Y + 6, 0xFFFFFFFF);
        if (!statusText.isEmpty() && System.nanoTime() < statusExpireNanos) {
            graphics.centeredText(this.font, Component.literal(statusText),
                    PANEL_X + PANEL_W / 2, PANEL_Y + currentPanelH - 12, 0xFF9EE6B2);
        }
        super.extractRenderState(graphics);
    }
    //?} elif >= 1.20.2 {
    /*@Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        // Deliberately empty: no blurred or dimmed full-screen backdrop so the live 3D scene stays crisp!
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        graphics.fill(PANEL_X, PANEL_Y, PANEL_X + PANEL_W, PANEL_Y + currentPanelH, 0xB810141E);
        int presetNum = WheelConfig.get().activeWheelPreset + 1;
        graphics.centeredText(this.font, Component.literal("轮盘调试 (F8) · 预设" + presetNum + " · 1~4切换"),
                PANEL_X + PANEL_W / 2, PANEL_Y + 6, 0xFFFFFFFF);
        if (!statusText.isEmpty() && System.nanoTime() < statusExpireNanos) {
            graphics.centeredText(this.font, Component.literal(statusText),
                    PANEL_X + PANEL_W / 2, PANEL_Y + currentPanelH - 12, 0xFF9EE6B2);
        }
        super.extractRenderState(graphics, mouseX, mouseY, a);
    }
    *///?} else {
    /*@Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        // Deliberately empty: no blurred or dimmed full-screen backdrop so the live 3D scene stays crisp!
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        graphics.fill(PANEL_X, PANEL_Y, PANEL_X + PANEL_W, PANEL_Y + currentPanelH, 0xB810141E);
        int presetNum = WheelConfig.get().activeWheelPreset + 1;
        graphics.centeredText(this.font, Component.literal("轮盘调试 (F8) · 预设" + presetNum + " · 1~4切换"),
                PANEL_X + PANEL_W / 2, PANEL_Y + 6, 0xFFFFFFFF);
        if (!statusText.isEmpty() && System.nanoTime() < statusExpireNanos) {
            graphics.centeredText(this.font, Component.literal(statusText),
                    PANEL_X + PANEL_W / 2, PANEL_Y + currentPanelH - 12, 0xFF9EE6B2);
        }
        super.extractRenderState(graphics, mouseX, mouseY, a);
    }
    *///?}

    @Override
    public void removed() {
        WheelState.setPreviewMode(false, null, 0);
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
