package io.github.justcnds.cinematicwheel.client.gui;

import net.minecraft.util.Mth;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
//? if >= 26.4 {
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
//?} else {
/*import net.minecraft.client.renderer.texture.DynamicTexture;
*///?}
//? if < 1.21.8 {
/*import net.minecraft.client.renderer.RenderType;
*///?}
import io.github.justcnds.cinematicwheel.client.state.ToolScanner;
import io.github.justcnds.cinematicwheel.client.state.WheelSoundHelper;
import io.github.justcnds.cinematicwheel.config.WheelConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Interactive Hold-Alt inventory preset editor (Item-ID based):
 * - Hover any player inventory item + hold Alt:
 *   1) Smoothly dims the rest of the inventory screen;
 *   2) Highlights ALL inventory slots belonging to the currently hovered preset (1..4) brightly above the dim scrim;
 *   3) Highlights the focused slot with a sleek 1px rotating liquid-light sweep (no corner brackets);
 *   4) Pops 4 minimalist preset buttons (1, 2, 3, 4) above the slot (hover to preview & highlight, click or press 1..4 to toggle);
 *   5) Pops a clean, zero-text minimalist segmented radial wheel to the right;
 *   6) Releases cleanly the moment Alt is released.
 */
public final class InventoryWheelOverlay {
    private static final Logger LOG = LoggerFactory.getLogger("cinematicwheel-ui");
    private static final int BTN_W = 18;
    private static final int BTN_H = 17;
    private static final int BTN_GAP = 4;
    private static final int BAR_W = WheelConfig.PRESET_COUNT * BTN_W + (WheelConfig.PRESET_COUNT - 1) * BTN_GAP;

    public static final int THEME_COUNT = 6;
    public static final int BORDER_STYLE_COUNT = 3;

    private record UiTheme(
            String name,
            int wheelBgR, int wheelBgG, int wheelBgB,
            int wheelEdgeR, int wheelEdgeG, int wheelEdgeB,
            int accentR, int accentG, int accentB,
            int accentHiR, int accentHiG, int accentHiB,
            int secFillR, int secFillG, int secFillB,
            int slotBgRgb,
            int sweepR, int sweepG, int sweepB,
            int btnActiveTop, int btnActiveBot, int btnActiveText
    ) {}

    private static final UiTheme[] THEMES = {
            // 0: 白色 (默认)
            new UiTheme("白色",
                    16, 18, 22,  34, 38, 46,
                    236, 240, 246,  255, 255, 255,
                    54, 58, 66,
                    0x24272E,
                    255, 255, 255,
                    0xF0F4F6FA, 0xE6CFD6E2, 0xFF141820),
            // 1: 黄色
            new UiTheme("黄色",
                    13, 16, 24,  28, 34, 48,
                    242, 204, 114,  255, 242, 198,
                    58, 46, 22,
                    0x2D2310,
                    255, 224, 138,
                    0xF0DFB04C, 0xE6B58124, 0xFF1A1408),
            // 1: 蓝色
            new UiTheme("蓝色",
                    11, 20, 32,  24, 46, 68,
                    126, 232, 255,  224, 248, 255,
                    22, 54, 72,
                    0x122638,
                    155, 238, 255,
                    0xEC62CCE8, 0xE22D8EB8, 0xFF0A1824),
            // 2: 紫色
            new UiTheme("紫色",
                    16, 12, 26,  38, 24, 58,
                    255, 96, 214,  124, 244, 255,
                    66, 22, 58,
                    0x2A122C,
                    124, 244, 255,
                    0xEED84AA8, 0xE48E2488, 0xFFFFFFFF),
            // 3: 绿色
            new UiTheme("绿色",
                    10, 22, 18,  22, 48, 40,
                    88, 228, 168,  238, 224, 152,
                    20, 56, 42,
                    0x102A20,
                    118, 242, 186,
                    0xEC46B888, 0xE2247E5A, 0xFF0A1C14),
            // 4: 红色
            new UiTheme("红色",
                    22, 12, 16,  48, 22, 28,
                    255, 92, 108,  255, 198, 168,
                    72, 22, 28,
                    0x301218,
                    255, 128, 138,
                    0xEED94456, 0xE4962030, 0xFFFFFFFF)
    };

    private static final String[] BORDER_STYLE_NAMES = {"简约细边", "双层边", "呼吸流光"};

    public static String getThemeName(int idx) {
        return THEMES[clampRange(idx, 0, THEMES.length - 1)].name();
    }

    public static String getBorderStyleName(int idx) {
        return BORDER_STYLE_NAMES[clampRange(idx, 0, BORDER_STYLE_NAMES.length - 1)];
    }

    private static UiTheme activeTheme(WheelConfig cfg) {
        return THEMES[clampRange(cfg.inventoryWheelTheme, 0, THEMES.length - 1)];
    }

    // Minimalist radial wheel geometry (no rectangular box, zero text)
    private static final int WHEEL_OUTER_R = 52;
    private static final int WHEEL_INNER_R = 18;
    private static final int WHEEL_ICON_R = 35;
    private static final float HOVER_SWITCH_DELAY_SEC = 0.40f;

    private enum DragOrigin {
        NONE,
        INVENTORY,
        WHEEL
    }

    private static Slot hoveredPlayerSlot = null;
    private static String hoveredPlayerItemId = "";
    private static int previewPreset = 0;
    private static int hoveredBtn = -1;
    private static int hoveredWheelSector = -1;
    private static int hoveredAnyWheelSector = -1;
    private static final List<String> lastWheelItemIds = new ArrayList<>();

    private static DragOrigin dragOrigin = DragOrigin.NONE;
    private static Slot dragSourceSlot = null;
    private static int dragSourceSector = -1;
    private static int dragSourcePreset = -1;
    private static String dragSourceItemId = "";
    private static ItemStack dragSourceStack = ItemStack.EMPTY;
    private static int dragStartX = 0;
    private static int dragStartY = 0;
    private static boolean draggingActive = false;

    private static int hoverSwitchBtn = -1;
    private static float hoverSwitchTimer = 0.0f;

    private static float openAnim = 0.0f;
    private static float wheelSwitchAnim = 1.0f;
    private static float borderPhase = 0.0f;
    private static long lastNanos = System.nanoTime();
    private static long presetRevealStartNanos = System.nanoTime();

    // Item slam-fly projectile & wheel impact recoil state
    private static final class FlySlam {
        final ItemStack stack;
        final String itemId;
        final int presetIdx;
        final int targetSector;
        final float startX;
        final float startY;
        float progress = 0.0f;

        FlySlam(ItemStack stack, String itemId, int presetIdx, int targetSector, float startX, float startY) {
            this.stack = stack;
            this.itemId = itemId;
            this.presetIdx = presetIdx;
            this.targetSector = targetSector;
            this.startX = startX;
            this.startY = startY;
        }
    }

    private static final List<FlySlam> activeSlams = new ArrayList<>();
    private static int clampRange(int v,int lo,int hi){return Math.max(lo,Math.min(hi,v));}
    private static float clampRange(float v,float lo,float hi){return Math.max(lo,Math.min(hi,v));}
    private static double clampRange(double v,double lo,double hi){return Math.max(lo,Math.min(hi,v));}
    private static float wheelImpactTimer = 1.0f;
    private static float wheelImpactDirX = 1.0f;
    private static float wheelImpactDirY = 0.0f;
    private static int wheelImpactSector = -1;

    // Per-item staggered golden highlight reveal timestamps & click origin
    private static final Map<String, Long> itemHighlightStartNanos = new HashMap<>();
    private static final Map<String, int[]> itemHighlightOrigin = new HashMap<>();
    private static int lastLeftPos = 0;
    private static int lastTopPos = 0;

    // Cached interactive hitboxes & mouse coordinates in GUI space
    private static final int[] btnX = new int[WheelConfig.PRESET_COUNT];
    private static final int[] btnY = new int[WheelConfig.PRESET_COUNT];
    private static int wheelCenterX = 0;
    private static int wheelCenterY = 0;
    private static int lastMouseX = -1000;
    private static int lastMouseY = -1000;
    private static boolean overlayActiveThisFrame = false;
    private static boolean wasAltHeld = false;
    private static final boolean[] wasPresetKeyDown = new boolean[WheelConfig.PRESET_COUNT];
    private static long lastToggleNanos = 0L;
    private static long altLastDownNanos = 0L;
    private static final long ALT_RELEASE_GRACE_NANOS = 90_000_000L; // 90ms debounce against 1-frame Windows Alt flicker

    // Off-screen cached radial wheel texture (reduces ~10,000 fill() calls/frame to 1 blit())
    private static final int WHEEL_BOUND = WHEEL_OUTER_R + 8;
    private static final int WHEEL_TEX_SIZE = WHEEL_BOUND * 2 + 1;
    //? if >= 26.4 {
    private static TextureResources wheelTexCache = null;
    private static NativeImage wheelTexPixels = null;
    //?} else {
    /*private static DynamicTexture wheelTexCache = null;
    *///?}
    private static Identifier wheelTexId = null;
    private static long lastWheelCacheKey = Long.MIN_VALUE;

    private static AbstractContainerScreen<?> cachedScreen = null;
    private static int cachedLeftPos = 0;
    private static int cachedTopPos = 0;
    private static int cachedImageWidth = 0;
    private static int cachedImageHeight = 0;
    private static Slot cachedHoveredSlot = null;
    private static boolean contextCapturedThisFrame = false;

    private InventoryWheelOverlay() {}

    public static void reset() {
        hoveredPlayerSlot = null;
        hoveredPlayerItemId = "";
        hoveredBtn = -1;
        hoveredWheelSector = -1;
        hoveredAnyWheelSector = -1;
        lastWheelItemIds.clear();
        clearDragState();
        openAnim = 0.0f;
        wheelSwitchAnim = 1.0f;
        activeSlams.clear();
        wheelImpactTimer = 1.0f;
        wheelImpactSector = -1;
        itemHighlightStartNanos.clear();
        itemHighlightOrigin.clear();
        overlayActiveThisFrame = false;
        wasAltHeld = false;
        altLastDownNanos = 0L;
        cachedScreen = null;
        cachedHoveredSlot = null;
        contextCapturedThisFrame = false;
        for (int i = 0; i < wasPresetKeyDown.length; i++) {
            wasPresetKeyDown[i] = false;
        }
    }

    private static void clearDragState() {
        dragOrigin = DragOrigin.NONE;
        dragSourceSlot = null;
        dragSourceSector = -1;
        dragSourcePreset = -1;
        dragSourceItemId = "";
        dragSourceStack = ItemStack.EMPTY;
        draggingActive = false;
        hoverSwitchBtn = -1;
        hoverSwitchTimer = 0.0f;
    }

    public static boolean isOverlayActive() {
        if (!overlayActiveThisFrame) return false;
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && io.github.justcnds.cinematicwheel.client.CinematicWheelClient.getScreen(mc) instanceof AbstractContainerScreen<?> && isAltHeld(mc);
    }

    public static boolean isAltHeld(Minecraft mc) {
        if (mc == null) return false;
        return io.github.justcnds.cinematicwheel.client.CinematicWheelClient.isKeyDown(mc, InputConstants.KEY_LALT)
                || io.github.justcnds.cinematicwheel.client.CinematicWheelClient.isKeyDown(mc, InputConstants.KEY_RALT);
    }


    private static boolean isPlayerSlot(Slot slot) {
        if (slot == null) return false;
        if (!(slot.container instanceof Inventory)) return false;
        int idx = slot.getContainerSlot();
        return (idx >= 0 && idx < 45);
    }

    private static String resolvePlayerItemId(Slot slot) {
        if (!isPlayerSlot(slot)) return "";
        ItemStack st = slot.getItem();
        if (st.isEmpty()) return "";
        return ToolScanner.getItemId(st);
    }

    public static void captureContainerContext(
            AbstractContainerScreen<?> screen,
            GuiGraphicsExtractor graphics,
            int leftPos,
            int topPos,
            int imageWidth,
            int imageHeight,
            Slot hoveredSlot
    ) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            reset();
            return;
        }
        WheelConfig cfg = WheelConfig.get();
        cfg.ensurePresets();

        if (openAnim < 0.35f && screen.getMenu() != null) {
            for (Slot s : screen.getMenu().slots) {
                String id = resolvePlayerItemId(s);
                if (!id.isEmpty() && cfg.isItemInAnyPreset(id)) {
                    int sx = leftPos + s.x;
                    int sy = topPos + s.y;
                    graphics.fill(sx + 1, sy + 1, sx + 3, sy + 3, 0xD0E8F4FF);
                }
            }
        }

        cachedScreen = screen;
        cachedLeftPos = leftPos;
        cachedTopPos = topPos;
        cachedImageWidth = imageWidth;
        cachedImageHeight = imageHeight;
        cachedHoveredSlot = hoveredSlot;
        contextCapturedThisFrame = true;
    }

    public static void renderTopmost(Screen screen, GuiGraphicsExtractor graphics, int mx, int my) {
        if (!(screen instanceof AbstractContainerScreen<?> containerScreen)) return;
        if (!contextCapturedThisFrame || cachedScreen != containerScreen) return;
        contextCapturedThisFrame = false;
        renderOverlayCore(containerScreen, graphics, cachedLeftPos, cachedTopPos, cachedImageWidth, cachedImageHeight, cachedHoveredSlot, mx, my);
    }

    public static void render(
            AbstractContainerScreen<?> screen,
            GuiGraphicsExtractor graphics,
            int leftPos,
            int topPos,
            int imageWidth,
            int imageHeight,
            Slot hoveredSlot,
            int mx,
            int my
    ) {
        captureContainerContext(screen, graphics, leftPos, topPos, imageWidth, imageHeight, hoveredSlot);
        renderTopmost(screen, graphics, mx, my);
    }

    private static void renderOverlayCore(
            AbstractContainerScreen<?> screen,
            GuiGraphicsExtractor graphics,
            int leftPos,
            int topPos,
            int imageWidth,
            int imageHeight,
            Slot hoveredSlot,
            int mx,
            int my
    ) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            reset();
            return;
        }

        long now = System.nanoTime();
        float dt = Math.min(0.05f, Math.max(0.0001f, (now - lastNanos) * 1e-9f));
        lastNanos = now;
        borderPhase = (borderPhase + dt * 0.85f) % 1.0f;

        WheelConfig cfg = WheelConfig.get();
        cfg.ensurePresets();


        boolean rawAltHeld = isAltHeld(mc);
        if (rawAltHeld) {
            altLastDownNanos = now;
        }
        boolean altHeld = rawAltHeld || (wasAltHeld && (now - altLastDownNanos) < ALT_RELEASE_GRACE_NANOS);
        lastMouseX = mx;
        lastMouseY = my;
        lastLeftPos = leftPos;
        lastTopPos = topPos;
        if (hoveredSlot == null && screen.getMenu() != null) {
            for (Slot s : screen.getMenu().slots) {
                if (!s.isActive()) continue;
                int sx = leftPos + s.x;
                int sy = topPos + s.y;
                if (mx >= sx - 1 && mx < sx + 17 && my >= sy - 1 && my < sy + 17) {
                    hoveredSlot = s;
                    break;
                }
            }
        }
        if (!altHeld) {
            for (int i = 0; i < WheelConfig.PRESET_COUNT; i++) {
                wasPresetKeyDown[i] = io.github.justcnds.cinematicwheel.client.CinematicWheelClient.isKeyDown(mc, InputConstants.KEY_1 + i);
            }
            hoveredPlayerSlot = null;
            hoveredPlayerItemId = "";
        } else if (!wasAltHeld) {
            previewPreset = cfg.activeWheelPreset;
            wheelSwitchAnim = 1.0f;
            if (openAnim < 0.15f) {
                presetRevealStartNanos = now;
                itemHighlightStartNanos.clear();
                itemHighlightOrigin.clear();
            }
        }
        wasAltHeld = altHeld;

        if (altHeld) {
            if (dragOrigin != DragOrigin.NONE && !draggingActive) {
                int ddx = mx - dragStartX;
                int ddy = my - dragStartY;
                if (ddx * ddx + ddy * ddy >= 25) {
                    draggingActive = true;
                }
            }
            boolean mouseInUi = isPointInButtons(mx, my) || isPointInWheel(mx, my);
            if (!mouseInUi && !draggingActive) {
                String resolvedId = resolvePlayerItemId(hoveredSlot);
                if (!resolvedId.isEmpty()) {
                    hoveredPlayerSlot = hoveredSlot;
                    hoveredPlayerItemId = resolvedId;
                } else {
                    hoveredPlayerSlot = null;
                    hoveredPlayerItemId = "";
                }
            } else {
                hoveredPlayerSlot = null;
                hoveredPlayerItemId = "";
            }
        }

        boolean shouldShow = altHeld;
        if (shouldShow) {
            openAnim = Math.min(1.0f, openAnim + dt / 0.34f);
            if (wheelSwitchAnim < 1.0f) {
                wheelSwitchAnim = Math.min(1.0f, wheelSwitchAnim + dt / 0.28f);
            }
        } else {
            clearDragState();
            openAnim = Math.max(0.0f, openAnim - dt / 0.24f);
            if (openAnim <= 0.005f) {
                hoveredPlayerSlot = null;
                hoveredPlayerItemId = "";
                hoveredBtn = -1;
                hoveredWheelSector = -1;
                hoveredAnyWheelSector = -1;
                lastWheelItemIds.clear();
                activeSlams.clear();
                wheelImpactTimer = 1.0f;
                wheelImpactSector = -1;
                overlayActiveThisFrame = false;
                return;
            }
        }

        // Advance wheel impact recoil spring
        if (wheelImpactTimer < 1.0f) {
            wheelImpactTimer = Math.min(1.0f, wheelImpactTimer + dt / 0.34f);
            if (wheelImpactTimer >= 1.0f) {
                wheelImpactSector = -1;
            }
        }

        overlayActiveThisFrame = altHeld;
        float inv = 1.0f - openAnim;
        float ease = 1.0f - inv * inv * inv; // cubic ease-out

        int guiW = graphics.guiWidth();
        int guiH = graphics.guiHeight();

        // Anchor the right-side radial wheel + 1..4 preset buttons stably to the right of the inventory
        int slideOffset = Math.round((1.0f - ease) * -10.0f);
        int preferredCenterX = leftPos + imageWidth + 16 + WHEEL_OUTER_R;
        int baseWheelCenterX = Math.min(guiW - WHEEL_OUTER_R - 8, preferredCenterX) + slideOffset;
        int minWheelY = WHEEL_OUTER_R + 8;
        int maxWheelY = guiH - WHEEL_OUTER_R - BTN_H - 18;
        int targetWheelY = topPos + imageHeight / 2 - 8;
        int baseWheelCenterY = Math.max(minWheelY, Math.min(Math.max(minWheelY, maxWheelY), targetWheelY));

        // Damped spring recoil offset when a slammed item hits the wheel
        float impactRecoil = 0.0f;
        if (wheelImpactTimer < 1.0f) {
            float it = wheelImpactTimer;
            impactRecoil = (float) (Math.sin(it * Math.PI * 2.5) * Math.exp(-it * 5.8)) * 6.5f;
        }
        wheelCenterX = baseWheelCenterX + Math.round(wheelImpactDirX * impactRecoil);
        wheelCenterY = baseWheelCenterY + Math.round(wheelImpactDirY * impactRecoil);

        // Pre-compute 4 preset button positions directly BELOW the right-side radial wheel
        int barStartX = Math.max(4, Math.min(guiW - BAR_W - 4, baseWheelCenterX - BAR_W / 2));
        int barStartY = Math.min(guiH - BTN_H - 6, baseWheelCenterY + WHEEL_OUTER_R + 10);
        hoveredBtn = -1;
        for (int i = 0; i < WheelConfig.PRESET_COUNT; i++) {
            int bx = barStartX + i * (BTN_W + BTN_GAP);
            int by = barStartY;
            btnX[i] = bx;
            btnY[i] = by;
            if (altHeld && mx >= bx - 2 && mx <= bx + BTN_W + 2 && my >= by - 2 && my <= by + BTN_H + 2) {
                hoveredBtn = i;
            }
        }

        // Spring-loaded hover-switch: while dragging an item over a different preset button 1..4,
        // holding for 0.40s automatically switches the wheel to that preset so you can drop into it!
        if (altHeld && draggingActive && hoveredBtn >= 0 && hoveredBtn != previewPreset) {
            if (hoverSwitchBtn == hoveredBtn) {
                hoverSwitchTimer += dt;
                if (hoverSwitchTimer >= HOVER_SWITCH_DELAY_SEC) {
                    switchActivePreset(cfg, hoveredBtn);
                    hoverSwitchBtn = -1;
                    hoverSwitchTimer = 0.0f;
                }
            } else {
                hoverSwitchBtn = hoveredBtn;
                hoverSwitchTimer = 0.0f;
            }
        } else {
            hoverSwitchBtn = -1;
            hoverSwitchTimer = 0.0f;
        }

        // 1) Smoothly dim the rest of the inventory screen
        int dimAlpha = Math.round(168.0f * ease);
        if (dimAlpha > 2) {
            graphics.fill(0, 0, guiW, guiH, dimAlpha << 24);
        }

        // 2) Highlight ALL player inventory items belonging to the currently active wheel preset (1..4)
        //    with a crisp one-by-one staggered cascade reveal using the active theme & border style!
        UiTheme theme = activeTheme(cfg);
        int borderStyle = clampRange(cfg.inventoryBorderStyle, 0, BORDER_STYLE_COUNT - 1);
        List<String> previewItems = cfg.getPresetItems(previewPreset);
        if (screen.getMenu() != null && !previewItems.isEmpty()) {
            Map<String, List<Slot>> groupedSlots = new HashMap<>();
            List<Slot> defaultOrdered = new ArrayList<>();
            for (Slot s : screen.getMenu().slots) {
                if (s == hoveredPlayerSlot) continue;
                String sId = resolvePlayerItemId(s);
                if (!sId.isEmpty() && previewItems.contains(sId)) {
                    if (itemHighlightStartNanos.containsKey(sId)) {
                        groupedSlots.computeIfAbsent(sId, k -> new ArrayList<>()).add(s);
                    } else {
                        defaultOrdered.add(s);
                    }
                }
            }

            // 2a) Existing preset items cascade in one-by-one when opening Alt or switching presets
            float presetElapsed = (now - presetRevealStartNanos) * 1e-9f;
            int defCount = defaultOrdered.size();
            float defStep = defCount > 1 ? Math.min(0.032f, 0.34f / (defCount - 1)) : 0.0f;
            for (int idx = 0; idx < defCount; idx++) {
                Slot s = defaultOrdered.get(idx);
                float raw = clampRange((presetElapsed - idx * defStep) / 0.14f, 0.0f, 1.0f);
                float sInv = 1.0f - raw;
                float sEase = (1.0f - sInv * sInv * sInv) * ease;
                if (sEase <= 0.01f) continue;
                drawStyledInventorySlotHighlight(graphics, leftPos + s.x, topPos + s.y, s.getItem(), theme, borderStyle, sEase, borderPhase + idx * 0.07f);
            }

            // 2b) Newly added item IDs cascade outward one-by-one from the clicked slot!
            for (Map.Entry<String, List<Slot>> entry : groupedSlots.entrySet()) {
                String id = entry.getKey();
                List<Slot> slots = entry.getValue();
                int[] origin = itemHighlightOrigin.get(id);
                if (origin != null) {
                    int ox = origin[0];
                    int oy = origin[1];
                    slots.sort(Comparator.comparingInt(sl -> {
                        int ddx = (leftPos + sl.x) - ox;
                        int ddy = (topPos + sl.y) - oy;
                        return ddx * ddx + ddy * ddy;
                    }));
                }
                long startNs = itemHighlightStartNanos.getOrDefault(id, presetRevealStartNanos);
                float elapsed = (now - startNs) * 1e-9f;
                int cnt = slots.size();
                float step = cnt > 1 ? Math.min(0.042f, 0.42f / (cnt - 1)) : 0.0f;
                for (int idx = 0; idx < cnt; idx++) {
                    Slot s = slots.get(idx);
                    float raw = clampRange((elapsed - idx * step) / 0.13f, 0.0f, 1.0f);
                    float sInv = 1.0f - raw;
                    float sEase = (1.0f - sInv * sInv * sInv) * ease;
                    if (sEase <= 0.01f) continue;
                    drawStyledInventorySlotHighlight(graphics, leftPos + s.x, topPos + s.y, s.getItem(), theme, borderStyle, sEase, borderPhase + idx * 0.07f);
                }
            }
        }

        // 3) Re-draw the hovered inventory slot brightly on top + sleek 1px rotating liquid-light sweep
        Slot activeInvSlot = (draggingActive && dragOrigin == DragOrigin.INVENTORY) ? dragSourceSlot : hoveredPlayerSlot;
        String activeInvId = (draggingActive && dragOrigin == DragOrigin.INVENTORY) ? dragSourceItemId : hoveredPlayerItemId;
        if (activeInvSlot != null && !activeInvId.isEmpty()) {
            int slotX = leftPos + activeInvSlot.x;
            int slotY = topPos + activeInvSlot.y;
            boolean inPreview = previewItems.contains(activeInvId);
            int slotBg = inPreview ? (0xE6000000 | theme.slotBgRgb()) : 0xE6161B26;
            graphics.fill(slotX - 1, slotY - 1, slotX + 17, slotY + 17, applyAlpha(slotBg, ease));
            ItemStack st = activeInvSlot.getItem();
            if (!st.isEmpty()) {
                graphics.item(st, slotX, slotY);
            }
            drawRotatingSweepBorder(graphics, slotX - 2, slotY - 2, 20, 20, borderPhase, ease, theme);
        }

        // 4) Draw sleek glass pill dock + 4 refined preset buttons (1, 2, 3, 4) below the wheel
        if (ease > 0.04f) {
            int dockX0 = barStartX - 4;
            int dockY0 = barStartY - 3 + Math.round((1.0f - ease) * 6.0f);
            int dockW = BAR_W + 8;
            int dockH = BTN_H + 6;
            drawChamferedBox(graphics, dockX0, dockY0, dockW, dockH,
                    argb(0.58f * ease, theme.wheelBgR(), theme.wheelBgG(), theme.wheelBgB()),
                    argb(0.32f * ease, theme.accentR(), theme.accentG(), theme.accentB()));
        }
        Font font = mc.font;
        for (int i = 0; i < WheelConfig.PRESET_COUNT; i++) {
            float bStart = i * 0.14f;
            float bRaw = clampRange((openAnim - bStart) / 0.50f, 0.0f, 1.0f);
            float bInv = 1.0f - bRaw;
            float bEase = 1.0f - bInv * bInv * bInv;
            if (bEase <= 0.01f) continue;

            int bx = btnX[i];
            int by = btnY[i];
            boolean hovered = (hoveredBtn == i);
            boolean isActivePreset = (previewPreset == i);
            boolean isSpringLoading = (hoverSwitchBtn == i && hoverSwitchTimer > 0.001f);

            int yDrop = Math.round((1.0f - bEase) * 8.0f);
            int drawY = (hovered ? by - 1 : by) + yDrop;
            if (isActivePreset) {
                // Beveled metallic active button with top specular sheen
                drawChamferedGradientBox(graphics, bx, drawY, BTN_W, BTN_H,
                        applyAlpha(theme.btnActiveTop(), bEase),
                        applyAlpha(theme.btnActiveBot(), bEase),
                        argb(0.95f * bEase, theme.accentHiR(), theme.accentHiG(), theme.accentHiB()));
                graphics.fill(bx + 2, drawY + 1, bx + BTN_W - 2, drawY + 2, argb(0.42f * bEase, 255, 255, 255));
                graphics.centeredText(font, String.valueOf(i + 1), bx + BTN_W / 2, drawY + 4, applyAlpha(theme.btnActiveText(), bEase));
            } else if (isSpringLoading) {
                drawChamferedBox(graphics, bx, drawY, BTN_W, BTN_H,
                        argb(0.90f * bEase, theme.secFillR(), theme.secFillG(), theme.secFillB()),
                        argb(0.95f * bEase, theme.accentHiR(), theme.accentHiG(), theme.accentHiB()));
                float pct = clampRange(hoverSwitchTimer / HOVER_SWITCH_DELAY_SEC, 0.0f, 1.0f);
                int fillW = Math.max(1, Math.round((BTN_W - 4) * pct));
                graphics.fill(bx + 2, drawY + BTN_H - 3, bx + 2 + fillW, drawY + BTN_H - 1,
                        argb(0.98f * bEase, theme.accentHiR(), theme.accentHiG(), theme.accentHiB()));
                graphics.centeredText(font, String.valueOf(i + 1), bx + BTN_W / 2, drawY + 4, applyAlpha(0xFFFFFFFF, bEase));
            } else if (hovered) {
                drawChamferedBox(graphics, bx, drawY, BTN_W, BTN_H,
                        argb(0.90f * bEase, theme.wheelEdgeR() + 12, theme.wheelEdgeG() + 14, theme.wheelEdgeB() + 18),
                        argb(0.88f * bEase, theme.accentR(), theme.accentG(), theme.accentB()));
                graphics.fill(bx + 2, drawY + 1, bx + BTN_W - 2, drawY + 2, argb(0.24f * bEase, 255, 255, 255));
                graphics.centeredText(font, String.valueOf(i + 1), bx + BTN_W / 2, drawY + 4, applyAlpha(0xFFFFFFFF, bEase));
            } else {
                drawChamferedBox(graphics, bx, drawY, BTN_W, BTN_H,
                        argb(0.82f * bEase, theme.wheelBgR() + 4, theme.wheelBgG() + 5, theme.wheelBgB() + 7),
                        argb(0.36f * bEase, theme.accentR(), theme.accentG(), theme.accentB()));
                graphics.fill(bx + 2, drawY + 1, bx + BTN_W - 2, drawY + 2, argb(0.10f * bEase, 255, 255, 255));
                graphics.centeredText(font, String.valueOf(i + 1), bx + BTN_W / 2, drawY + 4, applyAlpha(0xFFC8D2E4, bEase));
            }
        }

        // 4.5) Allow pressing 1..4 keys directly while holding Alt to switch active wheel preset
        for (int i = 0; i < WheelConfig.PRESET_COUNT; i++) {
            boolean keyDown = io.github.justcnds.cinematicwheel.client.CinematicWheelClient.isKeyDown(mc, InputConstants.KEY_1 + i);
            if (altHeld && keyDown && !wasPresetKeyDown[i]) {
                handlePresetKey(cfg, i);
            }
            wasPresetKeyDown[i] = keyDown;
        }

        // 5) Draw sleek, refined radial weapon wheel to the right using active UI theme
        float combinedWheelAnim = Math.min(openAnim, wheelSwitchAnim);
        drawMinimalRadialWheel(
                graphics, mc, cfg, theme,
                wheelCenterX, wheelCenterY,
                mx, my, altHeld,
                previewPreset, activeInvId, combinedWheelAnim
        );

        // 6) Advance & draw flying item slam projectiles slamming into their target wheel sector
        if (!activeSlams.isEmpty()) {
            double sectorStep = (Math.PI * 2.0) / WheelConfig.MAX_SLOTS_PER_PRESET;
            Iterator<FlySlam> it = activeSlams.iterator();
            while (it.hasNext()) {
                FlySlam slam = it.next();
                slam.progress += dt / 0.19f;
                double ang = -Math.PI * 0.5 + sectorStep * slam.targetSector;
                float endX = baseWheelCenterX + (float) (Math.cos(ang) * WHEEL_ICON_R);
                float endY = baseWheelCenterY + (float) (Math.sin(ang) * WHEEL_ICON_R);

                if (slam.progress >= 1.0f) {
                    // Slam impact! Trigger directional wheel recoil + sector flash
                    float dx = endX - slam.startX;
                    float dy = endY - slam.startY;
                    float len = (float) Math.sqrt(dx * dx + dy * dy);
                    if (len > 1.0f) {
                        wheelImpactDirX = dx / len;
                        wheelImpactDirY = dy / len;
                    } else {
                        wheelImpactDirX = 1.0f;
                        wheelImpactDirY = 0.0f;
                    }
                    wheelImpactTimer = 0.0f;
                    wheelImpactSector = (slam.presetIdx == previewPreset) ? slam.targetSector : -1;
                    WheelSoundHelper.playScrollTick();
                    it.remove();
                    continue;
                }

                // Accelerating slam curve (ease-in cubic with crisp arc loft)
                float t = slam.progress;
                float moveT = t * t * (0.35f + 0.65f * t);
                float arcLift = (float) Math.sin(t * Math.PI) * -20.0f;
                float curX = slam.startX + (endX - slam.startX) * moveT;
                float curY = slam.startY + (endY - slam.startY) * moveT + arcLift;

                // Subtle motion streak behind the slamming item
                float prevT = Math.max(0.0f, t - 0.12f);
                float prevMove = prevT * prevT * (0.35f + 0.65f * prevT);
                float prevX = slam.startX + (endX - slam.startX) * prevMove;
                float prevY = slam.startY + (endY - slam.startY) * prevMove + (float) Math.sin(prevT * Math.PI) * -20.0f;
                int trailCol = argb(0.45f * (1.0f - t * 0.3f), theme.accentR(), theme.accentG(), theme.accentB());
                graphics.fill(Math.round(prevX) - 5, Math.round(prevY) - 5, Math.round(prevX) + 5, Math.round(prevY) + 5, trailCol);

                graphics.item(slam.stack, Math.round(curX) - 8, Math.round(curY) - 8);
            }
        }
    }

    private static void switchActivePreset(WheelConfig cfg, int presetIdx) {
        if (presetIdx < 0 || presetIdx >= WheelConfig.PRESET_COUNT) return;
        if (previewPreset == presetIdx && cfg.activeWheelPreset == presetIdx) return;
        previewPreset = presetIdx;
        cfg.activeWheelPreset = presetIdx;
        cfg.savePresets();
        wheelSwitchAnim = 0.0f;
        presetRevealStartNanos = System.nanoTime();
        itemHighlightStartNanos.clear();
        itemHighlightOrigin.clear();
        WheelSoundHelper.playScrollTick();
        LOG.info("[CW-UI] Switched inventory wheel -> preset {}", presetIdx + 1);
    }

    private static void handlePresetKey(WheelConfig cfg, int presetIdx) {
        if (presetIdx < 0 || presetIdx >= WheelConfig.PRESET_COUNT) return;
        long now = System.nanoTime();
        if (now - lastToggleNanos < 140_000_000L) return;
        lastToggleNanos = now;
        switchActivePreset(cfg, presetIdx);
    }

    private static void triggerTogglePresetItem(WheelConfig cfg, int presetIdx, String itemId, Slot sourceSlot, ItemStack sourceStack) {
        if (itemId == null || itemId.isEmpty() || presetIdx < 0 || presetIdx >= WheelConfig.PRESET_COUNT) return;
        long now = System.nanoTime();
        if (now - lastToggleNanos < 120_000_000L) return;
        lastToggleNanos = now;
        boolean added = cfg.toggleItemInPreset(presetIdx, itemId);
        if (added) {
            int targetSec = cfg.getPresetItems(presetIdx).indexOf(itemId);
            int sx = (sourceSlot != null) ? (lastLeftPos + sourceSlot.x + 8) : lastMouseX;
            int sy = (sourceSlot != null) ? (lastTopPos + sourceSlot.y + 8) : lastMouseY;
            if (targetSec >= 0 && sourceStack != null && !sourceStack.isEmpty()) {
                activeSlams.add(new FlySlam(sourceStack.copy(), itemId, presetIdx, targetSec, sx, sy));
            }
            itemHighlightStartNanos.put(itemId, now);
            itemHighlightOrigin.put(itemId, new int[] { sx - 8, sy - 8 });
        } else {
            itemHighlightStartNanos.remove(itemId);
            itemHighlightOrigin.remove(itemId);
            WheelSoundHelper.playScrollTick();
        }
        LOG.info("[CW-UI] {} item {} -> preset {}", added ? "Added" : "Removed", itemId, presetIdx + 1);
    }

    /**
     * Intercepts 1..4 keys in AbstractContainerScreen / AbstractRecipeBookScreen while Hold-Alt
     * overlay is active so switching a preset never triggers vanilla hotbar-slot swapping.
     */
    public static boolean handleKeyPressed(int keyCode) {
        if (!isOverlayActive()) return false;
        int presetIdx = keyCode - InputConstants.KEY_1;
        if (presetIdx >= 0 && presetIdx < WheelConfig.PRESET_COUNT) {
            wasPresetKeyDown[presetIdx] = true;
            handlePresetKey(WheelConfig.get(), presetIdx);
            return true;
        }
        return false;
    }

    /**
     * Called directly from MouseHandler.onButton (HEAD) so clicks and drags work reliably in
     * Survival Inventory, Creative Inventory, and all container screens.
     */
    public static boolean handleMousePress(boolean isLeftMouse) {
        if (!isOverlayActive()) return false;
        if (!isLeftMouse) return true;

        // 1) Click preset button 1..4 below the wheel -> switch active wheel preset
        if (hoveredBtn >= 0 && hoveredBtn < WheelConfig.PRESET_COUNT) {
            switchActivePreset(WheelConfig.get(), hoveredBtn);
            return true;
        }

        // 2) Press on an occupied wheel sector -> start wheel drag (or click-to-remove on release)
        if (hoveredWheelSector >= 0 && hoveredWheelSector < lastWheelItemIds.size()) {
            dragOrigin = DragOrigin.WHEEL;
            dragSourceSlot = null;
            dragSourceSector = hoveredWheelSector;
            dragSourcePreset = previewPreset;
            dragSourceItemId = lastWheelItemIds.get(hoveredWheelSector);
            Minecraft mc = Minecraft.getInstance();
            dragSourceStack = (mc.player != null)
                    ? resolveStackForItemId(mc.player.getInventory(), dragSourceItemId)
                    : ItemStack.EMPTY;
            dragStartX = lastMouseX;
            dragStartY = lastMouseY;
            draggingActive = false;
            return true;
        }

        // 3) Press on an inventory item slot -> start inventory drag (or quick-click add/toggle on release)
        if (hoveredPlayerSlot != null && !hoveredPlayerItemId.isEmpty()) {
            dragOrigin = DragOrigin.INVENTORY;
            dragSourceSlot = hoveredPlayerSlot;
            dragSourceSector = -1;
            dragSourcePreset = previewPreset;
            dragSourceItemId = hoveredPlayerItemId;
            dragSourceStack = hoveredPlayerSlot.getItem().copy();
            dragStartX = lastMouseX;
            dragStartY = lastMouseY;
            draggingActive = false;
            return true;
        }

        return true;
    }

    public static void handleMouseRelease(boolean isLeftMouse) {
        if (!isLeftMouse || dragOrigin == DragOrigin.NONE) return;
        DragOrigin origin = dragOrigin;
        Slot srcSlot = dragSourceSlot;
        int srcSector = dragSourceSector;
        int srcPreset = dragSourcePreset;
        String srcId = dragSourceItemId;
        ItemStack srcStack = dragSourceStack;
        boolean wasDragging = draggingActive;
        clearDragState();

        if (!isOverlayActive() || srcId.isEmpty()) return;
        WheelConfig cfg = WheelConfig.get();

        if (origin == DragOrigin.INVENTORY) {
            if (!wasDragging) {
                // Quick click on an inventory item -> slam it into the active wheel preset!
                triggerTogglePresetItem(cfg, previewPreset, srcId, srcSlot, srcStack);
            } else if (hoveredBtn >= 0 && hoveredBtn < WheelConfig.PRESET_COUNT) {
                // Dropped directly onto preset button 1..4 -> add to that preset & switch to it
                if (cfg.addItemToPresetAt(hoveredBtn, srcId, -1)) {
                    WheelSoundHelper.playScrollTick();
                    LOG.info("[CW-UI] Dropped inventory item {} onto preset {} button", srcId, hoveredBtn + 1);
                }
                switchActivePreset(cfg, hoveredBtn);
            } else if (isPointInWheel(lastMouseX, lastMouseY)) {
                // Dropped onto the right-side radial wheel -> insert at hovered sector (or append)
                int targetIdx = (hoveredAnyWheelSector >= 0 && hoveredAnyWheelSector < lastWheelItemIds.size())
                        ? hoveredAnyWheelSector
                        : -1;
                if (cfg.addItemToPresetAt(previewPreset, srcId, targetIdx)) {
                    int landedSec = cfg.getPresetItems(previewPreset).indexOf(srcId);
                    wheelImpactDirX = 1.0f;
                    wheelImpactDirY = 0.0f;
                    wheelImpactTimer = 0.0f;
                    wheelImpactSector = landedSec;
                    itemHighlightStartNanos.put(srcId, System.nanoTime());
                    int ox = (srcSlot != null) ? (lastLeftPos + srcSlot.x) : lastMouseX;
                    int oy = (srcSlot != null) ? (lastTopPos + srcSlot.y) : lastMouseY;
                    itemHighlightOrigin.put(srcId, new int[] { ox, oy });
                    WheelSoundHelper.playScrollTick();
                    LOG.info("[CW-UI] Dragged inventory item {} -> preset {} (slot {})", srcId, previewPreset + 1, targetIdx);
                }
            }
            return;
        }

        if (origin == DragOrigin.WHEEL) {
            if (wasDragging || (hoveredWheelSector >= 0 && hoveredWheelSector != srcSector)) {
                if (hoveredBtn >= 0 && hoveredBtn < WheelConfig.PRESET_COUNT && hoveredBtn != srcPreset) {
                    if (cfg.moveItemBetweenPresets(srcPreset, hoveredBtn, srcId, -1)) {
                        WheelSoundHelper.playScrollTick();
                        LOG.info("[CW-UI] Moved wheel item {} from preset {} -> {}", srcId, srcPreset + 1, hoveredBtn + 1);
                    }
                    switchActivePreset(cfg, hoveredBtn);
                } else if (previewPreset != srcPreset && isPointInWheel(lastMouseX, lastMouseY)) {
                    int targetIdx = (hoveredAnyWheelSector >= 0 && hoveredAnyWheelSector < lastWheelItemIds.size())
                            ? hoveredAnyWheelSector
                            : -1;
                    if (cfg.moveItemBetweenPresets(srcPreset, previewPreset, srcId, targetIdx)) {
                        WheelSoundHelper.playScrollTick();
                        LOG.info("[CW-UI] Moved wheel item {} from preset {} -> {} (slot {})", srcId, srcPreset + 1, previewPreset + 1, targetIdx);
                    }
                } else if (hoveredWheelSector >= 0 && hoveredWheelSector < lastWheelItemIds.size() && hoveredWheelSector != srcSector) {
                    String dstId = lastWheelItemIds.get(hoveredWheelSector);
                    if (cfg.swapPresetItems(previewPreset, srcId, dstId)) {
                        WheelSoundHelper.playScrollTick();
                        LOG.info("[CW-UI] Swapped wheel items {} <-> {} in preset {}", srcId, dstId, previewPreset + 1);
                    }
                }
            } else if (hoveredWheelSector == srcSector && previewPreset == srcPreset) {
                tryRemoveHoveredWheelItem();
            }
        }
    }

    public static boolean handleMouseClicked(double mx, double my, int button) {
        if (!isOverlayActive()) return false;
        return true;
    }

    private static boolean tryRemoveHoveredWheelItem() {
        if (hoveredWheelSector < 0 || hoveredWheelSector >= lastWheelItemIds.size()) return false;
        long now = System.nanoTime();
        if (now - lastToggleNanos < 140_000_000L) return true;
        lastToggleNanos = now;
        String targetId = lastWheelItemIds.get(hoveredWheelSector);
        WheelConfig cfg = WheelConfig.get();
        if (cfg.isItemInPreset(previewPreset, targetId)) {
            cfg.toggleItemInPreset(previewPreset, targetId);
            WheelSoundHelper.playScrollTick();
            LOG.info("[CW-UI] Removed item {} from preset {} via radial wheel click", targetId, previewPreset + 1);
            return true;
        }
        return false;
    }

    private static boolean isPointInButtons(int mx, int my) {
        if (btnX[0] == 0 && btnY[0] == 0) return false;
        int minX = btnX[0] - 5;
        int maxX = btnX[WheelConfig.PRESET_COUNT - 1] + BTN_W + 5;
        int minY = btnY[0] - 5;
        int maxY = btnY[0] + BTN_H + 15;
        return mx >= minX && mx <= maxX && my >= minY && my <= maxY;
    }

    private static boolean isPointInWheel(int mx, int my) {
        int dx = mx - wheelCenterX;
        int dy = my - wheelCenterY;
        int r = WHEEL_OUTER_R + 8;
        return dx * dx + dy * dy <= r * r;
    }

    private static ItemStack resolveStackForItemId(Inventory inv, String itemId) {
        if (itemId == null || itemId.isBlank()) return ItemStack.EMPTY;
        int size = Math.min(inv.getContainerSize(), 36);
        for (int slot = 0; slot < size; slot++) {
            ItemStack st = inv.getItem(slot);
            if (!st.isEmpty() && itemId.equals(ToolScanner.getItemId(st))) {
                return st;
            }
        }
        // Fallback: item is bound to preset but currently stored in a chest / not in inventory
        String baseId = ToolScanner.extractBaseItemId(itemId);
        Identifier id = Identifier.tryParse(baseId);
        if (id != null) {
            Item item = BuiltInRegistries.ITEM.getValue(id);
            if (item != null && item != Items.AIR) {
                return new ItemStack(item);
            }
        }
        return ItemStack.EMPTY;
    }

    /**
     * Draws a clean, zero-text minimalist segmented radial wheel (GTA / tactical style)
     * with smooth circular scanlines, thin radial sector dividers, active/ghost wedge highlights,
     * and crisp item icons — no rectangular box and no text.
     */
    private static void drawMinimalRadialWheel(
            GuiGraphicsExtractor graphics,
            Minecraft mc,
            WheelConfig cfg,
            UiTheme theme,
            int cx,
            int cy,
            int mx,
            int my,
            boolean altHeld,
            int presetIdx,
            String focusedItemId,
            float wheelAnim
    ) {
        List<String> presetIds = cfg.getPresetItems(presetIdx);
        Inventory inv = mc.player.getInventory();
        List<ItemStack> displayStacks = new ArrayList<>();
        lastWheelItemIds.clear();
        int focusedSector = -1;

        for (String itemId : presetIds) {
            ItemStack st = resolveStackForItemId(inv, itemId);
            if (!st.isEmpty()) {
                if (itemId.equals(focusedItemId)) {
                    focusedSector = displayStacks.size();
                }
                displayStacks.add(st);
                lastWheelItemIds.add(itemId);
            }
        }

        int totalItems = displayStacks.size();
        int sectorCount = WheelConfig.MAX_SLOTS_PER_PRESET;

        // Per-sector staggered appear (clockwise 0->7) & disappear (counter-clockwise 7->0)
        float[] secEase = new float[sectorCount];
        float[] secOuterR = new float[sectorCount];
        float[] secInnerR = new float[sectorCount];
        float impactFlash = (wheelImpactTimer < 1.0f) ? (1.0f - wheelImpactTimer) : 0.0f;
        float impactPop = (wheelImpactTimer < 1.0f)
                ? (float) (Math.sin(wheelImpactTimer * Math.PI * 2.0) * Math.exp(-wheelImpactTimer * 5.0)) * 4.0f
                : 0.0f;
        for (int s = 0; s < sectorCount; s++) {
            float start = (sectorCount > 1) ? ((float) s / (float) (sectorCount - 1)) * 0.56f : 0.0f;
            float raw = clampRange((wheelAnim - start) / 0.44f, 0.0f, 1.0f);
            float sInv = 1.0f - raw;
            float se = 1.0f - sInv * sInv * sInv;
            secEase[s] = se;
            float sScale = 0.72f + 0.28f * se;
            float extraR = (s == wheelImpactSector) ? impactPop : 0.0f;
            secOuterR[s] = WHEEL_OUTER_R * sScale + extraR;
            secInnerR[s] = WHEEL_INNER_R * sScale;
        }
        int bound = WHEEL_OUTER_R + 8;

        double sectorStep = (Math.PI * 2.0) / sectorCount;
        double startOffset = -Math.PI * 0.5 - sectorStep * 0.5;

        hoveredWheelSector = -1;
        hoveredAnyWheelSector = -1;
        boolean pointerInWheel = false;
        if (altHeld) {
            double mdx = mx - cx;
            double mdy = my - cy;
            double mdist = Math.sqrt(mdx * mdx + mdy * mdy);
            pointerInWheel = mdist <= WHEEL_OUTER_R + 6.0;
            if (mdist >= WHEEL_INNER_R - 4.0 && mdist <= WHEEL_OUTER_R + 4.0) {
                double mang = Math.atan2(mdy, mdx) - startOffset;
                mang = mang % (Math.PI * 2.0);
                if (mang < 0.0) mang += Math.PI * 2.0;
                int sec = (int) Math.floor(mang / sectorStep);
                if (sec >= 0 && sec < sectorCount && secEase[sec] > 0.35f) {
                    hoveredAnyWheelSector = sec;
                    if (sec < displayStacks.size()) {
                        hoveredWheelSector = sec;
                    }
                }
            }
        }

        if (dragOrigin == DragOrigin.WHEEL && dragSourceSector >= 0
                && hoveredWheelSector >= 0 && hoveredWheelSector != dragSourceSector) {
            draggingActive = true;
        }

        boolean isWheelDragSamePreset = draggingActive && dragOrigin == DragOrigin.WHEEL && dragSourcePreset == presetIdx;
        boolean isIncomingDrop = draggingActive && pointerInWheel && !isWheelDragSamePreset;
        int incomingTargetSec = -1;
        if (isIncomingDrop) {
            if (hoveredAnyWheelSector >= 0 && hoveredAnyWheelSector < displayStacks.size()) {
                incomingTargetSec = hoveredAnyWheelSector;
            } else if (displayStacks.size() < sectorCount) {
                incomingTargetSec = displayStacks.size();
            } else if (hoveredAnyWheelSector >= 0) {
                incomingTargetSec = hoveredAnyWheelSector;
            }
        }

        // Render refined anti-aliased annular wheel with double-bevel rim, radial glass sheen & center medallion
        float hubEase = clampRange(wheelAnim * 1.4f, 0.0f, 1.0f);
        float hubR = (WHEEL_INNER_R - 4.0f) * (0.65f + 0.35f * hubEase);
        if (wheelTexCache == null) {
            //? if >= 26.4 {
            var device = RenderSystem.getDevice();
            var gpuTex = device.createTexture(() -> "cinematicwheel_radial", 5, GpuFormat.RGBA8_UNORM, WHEEL_TEX_SIZE, WHEEL_TEX_SIZE, 1, 1);
            var sampler = RenderSystem.getSamplerCache().getRepeat(FilterMode.NEAREST);
            var view = device.createTextureView(gpuTex);
            wheelTexCache = new TextureResources(gpuTex, view, sampler);
            wheelTexPixels = new NativeImage(WHEEL_TEX_SIZE, WHEEL_TEX_SIZE, true);
            wheelTexId = Identifier.fromNamespaceAndPath("cinematicwheel", "dynamic/radial_wheel");
            mc.getTextureManager().registerProvider(wheelTexId, new ExternalTextureProvider(wheelTexCache));
            //?} elif >= 1.21.5 {
            /*wheelTexCache = new DynamicTexture(() -> "cinematicwheel_radial", WHEEL_TEX_SIZE, WHEEL_TEX_SIZE, true);
            wheelTexId = Identifier.fromNamespaceAndPath("cinematicwheel", "dynamic/radial_wheel");
            mc.getTextureManager().register(wheelTexId, wheelTexCache);
            *///?} else {
            /*wheelTexCache = new DynamicTexture(WHEEL_TEX_SIZE, WHEEL_TEX_SIZE, true);
            wheelTexId = Identifier.fromNamespaceAndPath("cinematicwheel", "dynamic/radial_wheel");
            mc.getTextureManager().register(wheelTexId, wheelTexCache);
            *///?}
            lastWheelCacheKey = Long.MIN_VALUE;
        }
        long cacheKey = 17L;
        cacheKey = cacheKey * 31L + cfg.inventoryWheelTheme;
        cacheKey = cacheKey * 31L + Math.round(wheelAnim * 120.0f);
        cacheKey = cacheKey * 31L + (wheelImpactTimer < 1.0f ? Math.round(wheelImpactTimer * 120.0f) : 120);
        cacheKey = cacheKey * 31L + wheelImpactSector;
        cacheKey = cacheKey * 31L + hoveredWheelSector;
        cacheKey = cacheKey * 31L + focusedSector;
        cacheKey = cacheKey * 31L + (isWheelDragSamePreset ? dragSourceSector : -2);
        cacheKey = cacheKey * 31L + (isIncomingDrop ? incomingTargetSec : -2);
        cacheKey = cacheKey * 31L + (draggingActive ? 1 : 0);

        if (cacheKey != lastWheelCacheKey) {
            lastWheelCacheKey = cacheKey;
            //? if >= 26.4 {
            NativeImage img = wheelTexPixels;
            //?} else {
            /*NativeImage img = wheelTexCache.getPixels();
            *///?}
            if (img != null) {
                for (int dy = -bound; dy <= bound; dy++) {
                    float fy = dy + 0.5f;

            for (int dx = -bound; dx <= bound; dx++) {
                float fx = dx + 0.5f;
                float dist = (float) Math.sqrt(fx * fx + fy * fy);
                int pixelColor = 0;

                if (dist <= hubR + 1.0f && hubEase > 0.05f) {
                    // Sleek dark glass center medallion with delicate metallic hairline ring
                    float hubMask = clampRange(hubR + 0.5f - dist, 0.0f, 1.0f) * hubEase;
                    if (hubMask > 0.02f) {
                        boolean isHubRim = Math.abs(dist - (hubR - 0.6f)) < 0.85f;
                        if (isHubRim) {
                            pixelColor = argb(hubMask * 0.55f, theme.accentR(), theme.accentG(), theme.accentB());
                        } else {
                            pixelColor = argb(hubMask * 0.72f, theme.wheelBgR(), theme.wheelBgG(), theme.wheelBgB());
                        }
                    }
                } else if (dist >= WHEEL_INNER_R * 0.70f - 1.0f && dist <= WHEEL_OUTER_R + 6.0f) {
                    double ang = Math.atan2(fy, fx) - startOffset;
                    ang = ang % (Math.PI * 2.0);
                    if (ang < 0.0) ang += Math.PI * 2.0;

                    int secIdx = (int) Math.floor(ang / sectorStep);
                    if (secIdx >= sectorCount) secIdx = 0;

                    float se = secEase[secIdx];
                    if (se > 0.008f) {
                        float outerR = secOuterR[secIdx];
                        float innerR = secInnerR[secIdx];
                        if (dist >= innerR - 1.0f && dist <= outerR + 1.0f) {
                            float outerEdge = clampRange(outerR + 0.5f - dist, 0.0f, 1.0f);
                            float innerEdge = clampRange(dist - (innerR - 0.5f), 0.0f, 1.0f);
                            float ringMask = outerEdge * innerEdge;

                            if (ringMask > 0.02f) {
                                double localAng = ang - secIdx * sectorStep;
                                double distToEdgeRad = Math.min(localAng, sectorStep - localAng);
                                double spokeHalfPx = distToEdgeRad * dist;

                                if (spokeHalfPx >= 0.90) {
                                    float spokeAA = (float) clampRange((spokeHalfPx - 0.90) / 0.75, 0.0, 1.0);
                                    float m = ringMask * spokeAA * se;
                                    float radialT = clampRange((dist - innerR) / Math.max(1.0f, outerR - innerR), 0.0f, 1.0f);

                                    boolean isOuterRim = Math.abs(dist - (outerR - 0.6f)) < 1.05f;
                                    boolean isSubRim = Math.abs(dist - (outerR - 3.2f)) < 0.55f;
                                    boolean isInnerRim = Math.abs(dist - (innerR + 0.6f)) < 0.90f;
                                    boolean isDragSrc = isWheelDragSamePreset && (secIdx == dragSourceSector);
                                    boolean isDragTarget = (isWheelDragSamePreset && secIdx == hoveredWheelSector && secIdx != dragSourceSector)
                                            || (isIncomingDrop && secIdx == incomingTargetSec);
                                    boolean isImpactSec = (secIdx == wheelImpactSector && impactFlash > 0.04f);
                                    boolean isHoveredDelete = !draggingActive && (secIdx == hoveredWheelSector);
                                    boolean isFocusedSec = (secIdx == focusedSector);

                                    if (isImpactSec) {
                                        float fl = impactFlash * impactFlash;
                                        if (isOuterRim) {
                                            pixelColor = argb(m * Math.min(1.0f, 0.78f + 0.22f * fl), theme.accentHiR(), theme.accentHiG(), theme.accentHiB());
                                        } else if (isInnerRim) {
                                            pixelColor = argb(m * (0.50f + 0.45f * fl), theme.accentR(), theme.accentG(), theme.accentB());
                                        } else {
                                            int rr = Math.min(255, Math.round(theme.wheelBgR() + (theme.accentR() - theme.wheelBgR()) * 0.62f * fl));
                                            int gg = Math.min(255, Math.round(theme.wheelBgG() + (theme.accentG() - theme.wheelBgG()) * 0.62f * fl));
                                            int bb = Math.min(255, Math.round(theme.wheelBgB() + (theme.accentB() - theme.wheelBgB()) * 0.62f * fl));
                                            pixelColor = argb(m * (0.80f + 0.16f * fl), rr, gg, bb);
                                        }
                                    } else if (isDragTarget) {
                                        if (isOuterRim) {
                                            pixelColor = argb(m * 0.98f, theme.accentHiR(), theme.accentHiG(), theme.accentHiB());
                                        } else if (isInnerRim || isSubRim) {
                                            pixelColor = argb(m * 0.58f, theme.accentR(), theme.accentG(), theme.accentB());
                                        } else {
                                            pixelColor = argb(m * 0.84f, theme.secFillR() + 14, theme.secFillG() + 20, theme.secFillB() + 24);
                                        }
                                    } else if (isDragSrc) {
                                        if (isOuterRim) {
                                            pixelColor = argb(m * 0.72f, theme.accentR(), theme.accentG(), theme.accentB());
                                        } else if (isInnerRim) {
                                            pixelColor = argb(m * 0.36f, theme.accentR(), theme.accentG(), theme.accentB());
                                        } else {
                                            pixelColor = argb(m * 0.52f, theme.secFillR(), theme.secFillG(), theme.secFillB());
                                        }
                                    } else if (isHoveredDelete) {
                                        if (isOuterRim) {
                                            pixelColor = argb(m * 0.96f, 255, 118, 124);
                                        } else if (isInnerRim || isSubRim) {
                                            pixelColor = argb(m * 0.50f, 255, 118, 124);
                                        } else {
                                            pixelColor = argb(m * 0.84f, 88, 26, 32);
                                        }
                                    } else if (isFocusedSec) {
                                        if (isOuterRim) {
                                            pixelColor = argb(m * 0.95f, theme.accentHiR(), theme.accentHiG(), theme.accentHiB());
                                        } else if (isInnerRim || isSubRim) {
                                            pixelColor = argb(m * 0.52f, theme.accentR(), theme.accentG(), theme.accentB());
                                        } else {
                                            pixelColor = argb(m * 0.82f, theme.secFillR(), theme.secFillG(), theme.secFillB());
                                        }
                                    } else {
                                        if (isOuterRim) {
                                            pixelColor = argb(m * 0.52f, theme.accentR(), theme.accentG(), theme.accentB());
                                        } else if (isSubRim) {
                                            pixelColor = argb(m * 0.16f, theme.accentHiR(), theme.accentHiG(), theme.accentHiB());
                                        } else if (isInnerRim) {
                                            pixelColor = argb(m * 0.30f, theme.accentR(), theme.accentG(), theme.accentB());
                                        } else {
                                            // Smooth radial glass depth gradient (richer near hub, subtle bevel lift near outer rim)
                                            int bgR = Math.round(theme.wheelBgR() + (theme.wheelEdgeR() - theme.wheelBgR()) * radialT * 0.65f);
                                            int bgG = Math.round(theme.wheelBgG() + (theme.wheelEdgeG() - theme.wheelBgG()) * radialT * 0.65f);
                                            int bgB = Math.round(theme.wheelBgB() + (theme.wheelEdgeB() - theme.wheelBgB()) * radialT * 0.65f);
                                            pixelColor = argb(m * (0.78f + 0.08f * radialT), bgR, bgG, bgB);
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                    //? if >= 1.21.3 {
                    img.setPixel(dx + bound, dy + bound, pixelColor);
                    //?} else {
                    /*int abgr = (pixelColor & 0xFF00FF00) | ((pixelColor & 0x00FF0000) >>> 16) | ((pixelColor & 0x000000FF) << 16);
                    img.setPixelRGBA(dx + bound, dy + bound, abgr);
                    *///?}
                }
            }
            //? if >= 26.4 {
            img.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), wheelTexCache.texture());
            //?} else {
            /*wheelTexCache.upload();
            *///?}
        }
        }
        //? if >= 1.21.8 {
        graphics.blit(wheelTexId, cx - bound, cy - bound, cx - bound + WHEEL_TEX_SIZE, cy - bound + WHEEL_TEX_SIZE, 0.0f, 1.0f, 0.0f, 1.0f);
        //?} elif >= 1.21.3 {
        /*graphics.blit(RenderType::guiTextured, wheelTexId, cx - bound, cy - bound, 0.0f, 0.0f, WHEEL_TEX_SIZE, WHEEL_TEX_SIZE, WHEEL_TEX_SIZE, WHEEL_TEX_SIZE);
        *///?} else {
        /*graphics.blit(wheelTexId, cx - bound, cy - bound, 0.0f, 0.0f, WHEEL_TEX_SIZE, WHEEL_TEX_SIZE, WHEEL_TEX_SIZE, WHEEL_TEX_SIZE);
        *///?}



        // Subtle preset numeral emblem inside the center glass medallion
        if (hubEase > 0.35f) {
            graphics.centeredText(mc.font, String.valueOf(presetIdx + 1), cx, cy - 4,
                    argb(0.78f * hubEase, theme.accentHiR(), theme.accentHiG(), theme.accentHiB()));
        }

        // Render item icons one-by-one as each sector expands into place
        for (int i = 0; i < totalItems; i++) {
            float se = (i < sectorCount) ? secEase[i] : 1.0f;
            if (se <= 0.22f) continue;
            float sIconR = WHEEL_ICON_R * (0.72f + 0.28f * se);
            double angle = -Math.PI * 0.5 + sectorStep * i;
            int ix = cx + (int) Math.round(Math.cos(angle) * sIconR);
            int iy = cy + (int) Math.round(Math.sin(angle) * sIconR);

            ItemStack stack = displayStacks.get(i);
            if (!stack.isEmpty()) {
                if (isWheelDragSamePreset && i == dragSourceSector) {
                    continue;
                }
                boolean hidingForSlam = false;
                for (FlySlam slam : activeSlams) {
                    if (slam.presetIdx == presetIdx && slam.targetSector == i) {
                        hidingForSlam = true;
                        break;
                    }
                }
                if (hidingForSlam) {
                    continue;
                }
                graphics.item(stack, ix - 8, iy - 8);
            }
        }

        // Render dragged item icon (from either inventory or wheel) floating directly under the cursor
        if (draggingActive && !dragSourceStack.isEmpty()) {
            drawChamferedBox(graphics, mx - 10, my - 10, 20, 20,
                    argb(0.75f, theme.wheelBgR(), theme.wheelBgG(), theme.wheelBgB()),
                    argb(0.95f, theme.accentHiR(), theme.accentHiG(), theme.accentHiB()));
            graphics.item(dragSourceStack, mx - 8, my - 8);
        }
    }

    /**
     * Draws a refined, theme-matched highlight frame for an inventory slot belonging to the active preset.
     * Supports 3 craft styles selectable in F8: 0=简约细边, 1=双层边, 2=呼吸流光.
     */
    private static void drawStyledInventorySlotHighlight(
            GuiGraphicsExtractor graphics,
            int sx,
            int sy,
            ItemStack stack,
            UiTheme theme,
            int borderStyle,
            float ease,
            float phase
    ) {
        // Subtle theme-tinted inner backdrop
        graphics.fill(sx - 1, sy - 1, sx + 17, sy + 17, applyAlpha(0xC8000000 | theme.slotBgRgb(), ease));

        int x0 = sx - 1;
        int y0 = sy - 1;
        int w = 18;
        int h = 18;

        if (borderStyle == 0) {
            // 0: 简约细边 — crisp uniform 1px theme-accent border with no corner brackets
            drawRectBorder(graphics, x0, y0, w, h, argb(0.92f * ease, theme.accentR(), theme.accentG(), theme.accentB()));
        } else if (borderStyle == 1) {
            // 1: 双层金边 — outer soft halo + beveled metallic rim (bright top/left, deep bottom/right)
            int hi = argb(0.96f * ease, theme.accentHiR(), theme.accentHiG(), theme.accentHiB());
            int mid = argb(0.86f * ease, theme.accentR(), theme.accentG(), theme.accentB());
            int lo = argb(0.74f * ease, Math.max(0, theme.accentR() - 65), Math.max(0, theme.accentG() - 65), Math.max(0, theme.accentB() - 45));
            // Top & left metallic highlight
            graphics.fill(x0 + 1, y0, x0 + w - 1, y0 + 1, hi);
            graphics.fill(x0, y0 + 1, x0 + 1, y0 + h - 1, mid);
            // Bottom & right metallic shade
            graphics.fill(x0 + 1, y0 + h - 1, x0 + w - 1, y0 + h, lo);
            graphics.fill(x0 + w - 1, y0 + 1, x0 + w, y0 + h - 1, lo);
            // Inner hairline glint
            drawRectBorder(graphics, sx, sy, 16, 16, argb(0.24f * ease, theme.accentHiR(), theme.accentHiG(), theme.accentHiB()));
        } else {
            // 2: 呼吸流光 — sleek luminous rim with gentle breathing pulse & corner sparks
            float pulse = 0.65f + 0.35f * (float) Math.sin(phase * Math.PI * 2.0);
            int rim = argb((0.55f + 0.38f * pulse) * ease, theme.accentR(), theme.accentG(), theme.accentB());
            int spark = argb(pulse * ease, theme.accentHiR(), theme.accentHiG(), theme.accentHiB());
            drawRectBorder(graphics, x0, y0, w, h, rim);
            // Center-top & center-bottom luminous shimmer bars
            graphics.fill(sx + 4, y0, sx + 12, y0 + 1, spark);
            graphics.fill(sx + 4, y0 + h - 1, sx + 12, y0 + h, spark);
        }

        graphics.item(stack, sx, sy);
    }

    /**
     * Clean 1px continuous liquid-light beam gliding smoothly around the hovered slot perimeter.
     */
    private static void drawRotatingSweepBorder(
            GuiGraphicsExtractor graphics,
            int x,
            int y,
            int w,
            int h,
            float phase,
            float ease,
            UiTheme theme
    ) {
        drawRectBorder(graphics, x, y, w, h, argb(0.28f * ease, theme.sweepR(), theme.sweepG(), theme.sweepB()));

        int perim = 2 * (w - 1) + 2 * (h - 1);
        int trailLen = 22;
        int[] heads = {
                (int) (phase * perim) % perim,
                (int) (((phase + 0.5f) % 1.0f) * perim) % perim
        };

        for (int head : heads) {
            for (int step = 0; step < trailLen; step++) {
                int pos = Math.floorMod(head - step, perim);
                float t = 1.0f - (float) step / (float) trailLen;
                float smooth = t * t * (3.0f - 2.0f * t);

                int px;
                int py;
                if (pos < w - 1) {
                    px = x + pos;
                    py = y;
                } else if (pos < (w - 1) + (h - 1)) {
                    px = x + w - 1;
                    py = y + (pos - (w - 1));
                } else if (pos < 2 * (w - 1) + (h - 1)) {
                    px = x + (w - 1) - (pos - (w - 1) - (h - 1));
                    py = y + h - 1;
                } else {
                    px = x;
                    py = y + (h - 1) - (pos - 2 * (w - 1) - (h - 1));
                }

                int r = Math.min(255, Math.round(theme.sweepR() + (255 - theme.sweepR()) * smooth * 0.65f));
                int g = Math.min(255, Math.round(theme.sweepG() + (255 - theme.sweepG()) * smooth * 0.65f));
                int b = Math.min(255, Math.round(theme.sweepB() + (255 - theme.sweepB()) * smooth * 0.65f));
                int c = argb(smooth * 0.96f * ease, r, g, b);
                if ((c >>> 24) > 4) {
                    graphics.fill(px, py, px + 1, py + 1, c);
                }
            }
        }
    }

    private static void drawChamferedBox(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int fillColor, int borderColor) {
        graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, fillColor);
        graphics.fill(x + 1, y, x + w - 1, y + 1, borderColor);
        graphics.fill(x + 1, y + h - 1, x + w - 1, y + h, borderColor);
        graphics.fill(x, y + 1, x + 1, y + h - 1, borderColor);
        graphics.fill(x + w - 1, y + 1, x + w, y + h - 1, borderColor);
    }

    private static void drawChamferedGradientBox(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int topColor, int botColor, int borderColor) {
        int midY = y + h / 2;
        graphics.fill(x + 1, y + 1, x + w - 1, midY, topColor);
        graphics.fill(x + 1, midY, x + w - 1, y + h - 1, botColor);
        graphics.fill(x + 1, y, x + w - 1, y + 1, borderColor);
        graphics.fill(x + 1, y + h - 1, x + w - 1, y + h, borderColor);
        graphics.fill(x, y + 1, x + 1, y + h - 1, borderColor);
        graphics.fill(x + w - 1, y + 1, x + w, y + h - 1, borderColor);
    }

    private static void drawRectBorder(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int color) {
        graphics.fill(x, y, x + w, y + 1, color);
        graphics.fill(x, y + h - 1, x + w, y + h, color);
        graphics.fill(x, y + 1, x + 1, y + h - 1, color);
        graphics.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }

    private static int argb(float alpha01, int r, int g, int b) {
        int a = clampRange(Math.round(alpha01 * 255.0f), 0, 255);
        return (a << 24) | ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF);
    }

    private static int applyAlpha(int argb, float factor) {
        int baseA = (argb >>> 24) & 0xFF;
        int newA = Math.min(255, Math.max(0, Math.round(baseA * factor)));
        return (newA << 24) | (argb & 0x00FFFFFF);
    }
}
