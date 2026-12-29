package io.github.justcnds.cinematicwheel.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
//? if fabric {
import net.fabricmc.loader.api.FabricLoader;
//?} elif neoforge {
/*import net.neoforged.fml.loading.FMLPaths;
*///?} elif forge {
/*import net.minecraftforge.fml.loading.FMLPaths;
*///?}

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Shared JSON configuration for Cinematic Weapon Wheel with automatic live hot-reload.
 * Editing config/cinematicwheel.json (or using the in-game F8 Live Tuner) takes effect
 * immediately with zero restart required.
 */
public final class WheelConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final long POLL_INTERVAL_NANOS = 250_000_000L; // 250ms

    private static WheelConfig instance;
    private static long lastPollNanos = 0L;
    private static FileTime lastModifiedTime = null;
    private static String activeWorldScope = null;

    private static final class PresetProfile {
        public int activeWheelPreset = 0;
        public List<List<String>> wheelPresetItems = createEmptyPresets();
    }

    private static final class PresetStore {
        public Map<String, PresetProfile> profiles = new LinkedHashMap<>();
    }

    // --- Slow motion & Audio ---
    /** Target world tick rate multiplier during singleplayer slow motion (0.05 ~ 1.0). */
    public float slowMotionRate = 0.2f;

    /** Enable smooth singleplayer bullet-time slow motion while holding the wheel key. */
    public boolean enableSingleplayerSlowMotion = true;

    /** Play subtle UI sounds on open, scroll tick, and equip. */
    public boolean enableSounds = true;

    /** Allow servers running this mod to broadcast floating weapon wheel cosmetics to nearby players. */
    public boolean broadcastWheelPose = true;

    /** Show other players' floating 3D weapon wheels in multiplayer (when server & both clients have the mod). */
    public boolean showOtherPlayersWheel = true;

    // --- Custom Wheel Presets (1..4, isolated per singleplayer save / multiplayer server) ---
    public static final int PRESET_COUNT = 4;
    public static final int MAX_SLOTS_PER_PRESET = 8;

    /** Currently active wheel preset index (0..3 -> 轮盘 1..4) for the active world/server scope. */
    public transient int activeWheelPreset = 0;

    /** 4 user-curated wheel presets for the active world/server scope (stored in cinematicwheel_presets.json). */
    public transient List<List<String>> wheelPresetItems = createEmptyPresets();

    private static List<List<String>> createEmptyPresets() {
        List<List<String>> list = new ArrayList<>(PRESET_COUNT);
        for (int i = 0; i < PRESET_COUNT; i++) {
            list.add(new ArrayList<>());
        }
        return list;
    }

    public void ensurePresets() {
        if (wheelPresetItems == null) {
            wheelPresetItems = createEmptyPresets();
        }
        while (wheelPresetItems.size() < PRESET_COUNT) {
            wheelPresetItems.add(new ArrayList<>());
        }
        while (wheelPresetItems.size() > PRESET_COUNT) {
            wheelPresetItems.remove(wheelPresetItems.size() - 1);
        }
        for (int i = 0; i < PRESET_COUNT; i++) {
            List<String> raw = wheelPresetItems.get(i);
            List<String> clean = new ArrayList<>();
            if (raw != null) {
                for (String itemId : raw) {
                    if (itemId != null && !itemId.isBlank() && !clean.contains(itemId)) {
                        clean.add(itemId);
                        if (clean.size() >= MAX_SLOTS_PER_PRESET) break;
                    }
                }
            }
            wheelPresetItems.set(i, clean);
        }
        activeWheelPreset = clampInt(activeWheelPreset, 0, PRESET_COUNT - 1);
    }

    public List<String> getPresetItems(int presetIdx) {
        ensurePresets();
        return wheelPresetItems.get(clampInt(presetIdx, 0, PRESET_COUNT - 1));
    }

    public boolean isItemInPreset(int presetIdx, String itemId) {
        if (itemId == null || itemId.isBlank()) return false;
        return getPresetItems(presetIdx).contains(itemId);
    }

    public boolean isItemInAnyPreset(String itemId) {
        if (itemId == null || itemId.isBlank()) return false;
        ensurePresets();
        for (int i = 0; i < PRESET_COUNT; i++) {
            if (wheelPresetItems.get(i).contains(itemId)) return true;
        }
        return false;
    }

    /**
     * Toggles an item registry ID in the given preset (0..3) and saves immediately.
     * @return true if added, false if removed (or full).
     */
    public boolean toggleItemInPreset(int presetIdx, String itemId) {
        if (itemId == null || itemId.isBlank()) return false;
        List<String> items = getPresetItems(presetIdx);
        int idx = items.indexOf(itemId);
        boolean added;
        if (idx >= 0) {
            items.remove(idx);
            added = false;
        } else {
            if (items.size() >= MAX_SLOTS_PER_PRESET) {
                return false;
            }
            items.add(itemId);
            added = true;
        }
        savePresets();
        return added;
    }

    /**
     * Swaps the positions of two items inside the given preset (0..3) and saves immediately.
     */
    public boolean swapPresetItems(int presetIdx, String idA, String idB) {
        if (idA == null || idB == null || idA.equals(idB)) return false;
        List<String> items = getPresetItems(presetIdx);
        int idxA = items.indexOf(idA);
        int idxB = items.indexOf(idB);
        if (idxA < 0 || idxB < 0 || idxA == idxB) return false;
        items.set(idxA, idB);
        items.set(idxB, idA);
        savePresets();
        return true;
    }

    /**
     * Adds an item to the given preset at targetIndex (or moves it there if already present).
     * Returns true if the preset list changed.
     */
    public boolean addItemToPresetAt(int presetIdx, String itemId, int targetIndex) {
        if (itemId == null || itemId.isBlank()) return false;
        List<String> items = getPresetItems(presetIdx);
        int existing = items.indexOf(itemId);
        if (existing >= 0) {
            if (targetIndex < 0 || targetIndex >= items.size() || existing == targetIndex) {
                return false;
            }
            String other = items.get(targetIndex);
            items.set(targetIndex, itemId);
            items.set(existing, other);
            savePresets();
            return true;
        }
        if (items.size() >= MAX_SLOTS_PER_PRESET) {
            if (targetIndex >= 0 && targetIndex < items.size()) {
                items.set(targetIndex, itemId);
                savePresets();
                return true;
            }
            return false;
        }
        if (targetIndex >= 0 && targetIndex < items.size()) {
            items.add(targetIndex, itemId);
        } else {
            items.add(itemId);
        }
        savePresets();
        return true;
    }

    /**
     * Moves an item from one preset into another preset at targetIndex.
     */
    public boolean moveItemBetweenPresets(int fromPreset, int toPreset, String itemId, int targetIndex) {
        if (fromPreset == toPreset || itemId == null || itemId.isBlank()) return false;
        List<String> dst = getPresetItems(toPreset);
        if (!dst.contains(itemId) && dst.size() >= MAX_SLOTS_PER_PRESET && (targetIndex < 0 || targetIndex >= dst.size())) {
            return false;
        }
        List<String> src = getPresetItems(fromPreset);
        src.remove(itemId);
        addItemToPresetAt(toPreset, itemId, targetIndex);
        savePresets();
        return true;
    }

    public static Path getConfigDir() {
        //? if fabric {
        return FabricLoader.getInstance().getConfigDir();
        //?} else {
        /*return FMLPaths.CONFIGDIR.get();
        *///?}
    }

    public static Path getPresetsPath() {
        return getConfigDir().resolve("cinematicwheel_presets.json");
    }

    /**
     * Switches the active world/server preset scope (e.g. "sp:<saveFolder>" or "mp:<serverIp>").
     * Passing null (main menu / disconnected) clears the in-memory presets so nothing ever leaks across worlds.
     */
    public static synchronized void setActiveWorldScope(String scopeKey) {
        String normalized = (scopeKey == null || scopeKey.isBlank()) ? null : scopeKey.trim();
        if (Objects.equals(activeWorldScope, normalized)) {
            return;
        }
        activeWorldScope = normalized;
        WheelConfig cfg = get();
        if (activeWorldScope == null) {
            cfg.activeWheelPreset = 0;
            cfg.wheelPresetItems = createEmptyPresets();
            return;
        }
        PresetStore store = readPresetStore();
        PresetProfile profile = store.profiles != null ? store.profiles.get(activeWorldScope) : null;
        if (profile != null) {
            cfg.activeWheelPreset = profile.activeWheelPreset;
            cfg.wheelPresetItems = deepCopyPresets(profile.wheelPresetItems);
        } else {
            cfg.activeWheelPreset = 0;
            cfg.wheelPresetItems = createEmptyPresets();
        }
        cfg.ensurePresets();
    }

    public synchronized void savePresets() {
        ensurePresets();
        if (activeWorldScope == null) {
            return;
        }
        try {
            PresetStore store = readPresetStore();
            if (store.profiles == null) {
                store.profiles = new LinkedHashMap<>();
            }
            PresetProfile profile = new PresetProfile();
            profile.activeWheelPreset = this.activeWheelPreset;
            profile.wheelPresetItems = deepCopyPresets(this.wheelPresetItems);
            store.profiles.put(activeWorldScope, profile);

            Path path = getPresetsPath();
            Files.createDirectories(path.getParent());
            Files.writeString(path, GSON.toJson(store), StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
    }

    private static PresetStore readPresetStore() {
        Path path = getPresetsPath();
        if (Files.isRegularFile(path)) {
            try {
                String json = Files.readString(path, StandardCharsets.UTF_8);
                PresetStore loaded = GSON.fromJson(json, PresetStore.class);
                if (loaded != null) {
                    if (loaded.profiles == null) {
                        loaded.profiles = new LinkedHashMap<>();
                    }
                    return loaded;
                }
            } catch (Exception ignored) {
            }
        }
        return new PresetStore();
    }

    private static List<List<String>> deepCopyPresets(List<List<String>> src) {
        List<List<String>> copy = createEmptyPresets();
        if (src == null) return copy;
        for (int i = 0; i < Math.min(src.size(), PRESET_COUNT); i++) {
            List<String> srcSlot = src.get(i);
            if (srcSlot != null) {
                copy.set(i, new ArrayList<>(srcSlot));
            }
        }
        return copy;
    }

    // --- DoF, Darkening & Lighting ---
    /** Enable camera bokeh Depth-of-Field + depth-exact background darkening. */
    public boolean enableFocusPostEffect = true;

    /** DoF & background darkening intensity scale (0.0 = off, 0.35 = low, 0.70 = mid, 1.0 = high). */
    public float dofStrength = 1.0f;

    /** Intensity of background environment dim (0.0 ~ 1.0). */
    public float backgroundDimStrength = 0.50f;

    /** Enable camera depth-reprojection motion blur while the weapon wheel is active. */
    public boolean enableMotionBlur = true;

    /** Motion blur intensity multiplier (0.0 ~ 1.5, default 0.90). */
    public float motionBlurStrength = 0.90f;

    /** Force player lighting boost while wheel is open. */
    public boolean playerFullBright = true;

    /** Target light level (0 ~ 15) for the local player when playerFullBright is enabled. */
    public int playerLightLevel = 10;

    /** Lock player arm poses to EMPTY so switching weapons never raises or twitches arms. */
    public boolean lockPlayerArmPose = true;

    /** Light level (0 ~ 15) for the currently selected 3D floating weapon. */
    public int weaponSelectedLight = 15;

    /** Light level (0 ~ 15) for non-selected 3D floating weapons. */
    public int weaponUnselectedLight = 8;

    /** Emit enchant particles while opening/closing the wheel. */
    public boolean enableWheelParticles = true;

    /** Fade nearby entities above the player's feet plane down to nearbyEntityMinAlpha (20% -> 100% by distance). */
    public boolean enableNearbyFade = true;

    /** Minimum opacity for nearby entities close to player/camera while wheel is open (0.05 ~ 1.0, default 0.20 = 20%). */
    public float nearbyEntityMinAlpha = 0.20f;

    /** Distance (in blocks) at which nearby entities return to 100% full opacity (2.5 ~ 12.0). */
    public float nearbyFadeRadius = 5.5f;

    // --- Weapon Bloom / Glow Halo ---
    /** Enable additive HDR radial bloom halo behind orbiting 3D weapons. */
    public boolean enableWeaponGlow = true;

    /** Use shader-native world-space RenderTypes.eyes (gbuffers_spidereyes) glow instead of post-Iris silhouette bloom. */
    public boolean useShaderNativeGlow = false;

    /** Glow brightness for the selected weapon (0.0 ~ 2.0, >1.0 adds extra HDR additive bloom). */
    public float weaponSelectedGlow = 0.16f;

    /** Glow brightness for non-selected orbiting weapons (0.0 ~ 1.5). */
    public float weaponUnselectedGlow = 0.03f;

    /** Glow halo diameter (in blocks) for the selected weapon. */
    public float weaponSelectedGlowSize = 1.00f;

    /** Glow halo diameter (in blocks) for non-selected weapons. */
    public float weaponUnselectedGlowSize = 0.68f;

    /** Glow tint hue in degrees (0 ~ 360; default 42 = warm golden starlight). */
    public float weaponGlowHue = 42.0f;

    /** Glow tint saturation (0.0 = pure white starlight, 1.0 = vivid neon color). */
    public float weaponGlowSaturation = 0.35f;

    /** Enable extra bright inner star-core flare on the currently selected weapon. */
    public boolean enableSelectedCoreFlare = true;

    // --- Camera & Framing ---
    /** Fixed cinematic FOV blended to while the wheel is open. */
    public float targetFov = 40.36f;

    /** Target camera pitch (degrees) while open: almost level + slight downward angle. */
    public float targetPitch = 20.4f;

    /** Camera over-the-shoulder right offset (player framed on left, weapons orbiting mid-right). */
    public float cameraShoulderOffset = 0.60f;

    /** Camera distance behind the player while the wheel is open (from 1st-person). */
    public float cameraDistance = 1.50f;

    /** Extra forward pull when already in 3rd-person so the player stays large on screen. */
    public float cameraThirdPersonPull = 1.30f;

    /** Camera vertical offset while open. */
    public float cameraUpOffset = -0.45f;

    /** Plan A cinematic orbit-in yaw angle (degrees) around the player (-90 ~ +90, default -20.5 deg). */
    public float cameraOrbitYaw = -20.5f;

    /** Ease-out exponential damping speed for the orbit-in camera swing (1.0 ~ 12.0, lower = longer glide). */
    public float cameraOrbitSpeed = 4.0f;

    /** Multiplier for max mouse-look parallax sway angle while wheel is open (0.0 = locked). */
    public float cameraLookRange = 1.0f;

    /** Mouse sensitivity for damped camera parallax sway while wheel is open. */
    public float cameraLookSensitivity = 0.045f;

    /** Custom subtle cinematic camera sway/bobbing intensity while wheel is open (0.0 ~ 2.0, independent of vanilla View Bobbing). */
    public float cameraSwayStrength = 1.0f;

    // --- 3D Weapon Ring ---
    /** Cluster the front visible weapons densely on the camera-facing arc while keeping full 360-deg orbit. */
    public boolean enableFrontCluster = true;

    /** Minimum number of weapons guaranteed inside the camera-facing front arc (2 ~ 8, default 3). */
    public int wheelVisibleCount = 3;

    /** Angular width (degrees) of the camera-facing dense arc (35 ~ 220; smaller = denser cluster). */
    public float wheelFrontArcDeg = 95.0f;

    /** Radius of the 3D world-space floating weapon ring around the player (in blocks). */
    public float weaponOrbitRadius = 0.90f;

    /** Anchor height ratio along player bounding box (0.0 = feet, 1.0 = head). */
    public float weaponAnchorHeight = 0.50f;

    /** Vertical ellipse ratio of the 3D floating halo. */
    public float weaponVerticalScale = 0.0f;

    /** Depth tilt ratio of the 3D floating halo. */
    public float weaponDepthScale = -1.0f;

    /** Scale of the currently selected 3D floating weapon. */
    public float weaponSelectedScale = 0.55f;

    /** Scale of non-selected 3D floating weapons. */
    public float weaponUnselectedScale = 0.35f;

    /** Forward offset of the selected weapon (negative = closer to camera). */
    public float weaponSelectedDepthOffset = -0.04f;

    /** Vertical lift (in blocks) applied to the currently selected weapon. */
    public float weaponSelectedLift = 0.07f;

    /** Roll tilt angle (degrees) for the selected weapon. */
    public float weaponSelectedTiltZ = 0.28f;

    /** Subtle bobbing amplitude in blocks. */
    public float weaponHoverAmplitude = 0.02f;

    /** Subtle breathing pulse amplitude for the selected weapon. */
    public float weaponPulseAmplitude = 0.02f;

    // --- Animation Feel ---
    /** Opening transition exponential speed. */
    public float wheelOpenSpeed = 6.8f;

    /** Closing transition exponential speed. */
    public float wheelCloseSpeed = 9.0f;

    /** Spring stiffness for wheel rotation when scrolling. */
    public float wheelSpinStiffness = 125.5f;

    /** Spring damping for wheel rotation when scrolling. */
    public float wheelSpinDamping = 25.2f;

    /** Spin weapons around their longest shaft/handle axis on select-in and deselect-out. */
    public boolean enableWeaponSelectSpin = true;

    /** Number of full rotations (turns) for axial spin-in / spin-out when switching weapons (0.5 ~ 2.0, default 1.0). */
    public float weaponSelectSpinTurns = 1.0f;

    /** Inventory wheel & preset UI visual theme (0=白色, 1=黄色, 2=蓝色, 3=紫色, 4=绿色, 5=红色). */
    public int inventoryWheelTheme = 0;

    /** Inventory preset item highlight border craft style (0=简约细边, 1=双层边, 2=呼吸流光). */
    public int inventoryBorderStyle = 0;

    /** Automatically poll config/cinematicwheel.json and reload changes while playing. */
    public boolean autoReloadConfig = true;

    public static synchronized WheelConfig get() {
        if (instance == null) {
            instance = loadOrCreate();
            lastPollNanos = System.nanoTime();
            return instance;
        }
        if (instance.autoReloadConfig) {
            long now = System.nanoTime();
            if (now - lastPollNanos >= POLL_INTERVAL_NANOS) {
                lastPollNanos = now;
                checkAndReload();
            }
        }
        return instance;
    }

    public static Path getPath() {
        return getConfigDir().resolve("cinematicwheel.json");
    }

    public static synchronized void checkAndReload() {
        Path path = getPath();
        if (!Files.isRegularFile(path)) return;
        try {
            FileTime current = Files.getLastModifiedTime(path);
            if (lastModifiedTime == null || !current.equals(lastModifiedTime)) {
                WheelConfig reloaded = readFromFile(path);
                if (reloaded != null) {
                    if (instance != null) {
                        reloaded.activeWheelPreset = instance.activeWheelPreset;
                        reloaded.wheelPresetItems = instance.wheelPresetItems;
                        reloaded.ensurePresets();
                    }
                    instance = reloaded;
                    lastModifiedTime = current;
                }
            }
        } catch (Exception ignored) {
            // Keep previous valid config while file is being written
        }
    }

    public static WheelConfig loadOrCreate() {
        Path path = getPath();
        if (Files.isRegularFile(path)) {
            WheelConfig loaded = readFromFile(path);
            if (loaded != null) {
                try {
                    lastModifiedTime = Files.getLastModifiedTime(path);
                } catch (Exception ignored) {
                }
                return loaded;
            }
        }
        WheelConfig defaults = new WheelConfig();
        defaults.clamp();
        defaults.save();
        return defaults;
    }

    private static WheelConfig readFromFile(Path path) {
        try {
            String json = Files.readString(path, StandardCharsets.UTF_8);
            WheelConfig cfg = GSON.fromJson(json, WheelConfig.class);
            if (cfg != null) {
                cfg.clamp();
                return cfg;
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    public void resetToDefaults() {
        WheelConfig d = new WheelConfig();
        this.slowMotionRate = d.slowMotionRate;
        this.enableSingleplayerSlowMotion = d.enableSingleplayerSlowMotion;
        this.enableSounds = d.enableSounds;
        this.broadcastWheelPose = d.broadcastWheelPose;
        this.showOtherPlayersWheel = d.showOtherPlayersWheel;
        this.enableFocusPostEffect = d.enableFocusPostEffect;
        this.dofStrength = d.dofStrength;
        this.backgroundDimStrength = d.backgroundDimStrength;
        this.enableMotionBlur = d.enableMotionBlur;
        this.motionBlurStrength = d.motionBlurStrength;
        this.playerFullBright = d.playerFullBright;
        this.playerLightLevel = d.playerLightLevel;
        this.lockPlayerArmPose = d.lockPlayerArmPose;
        this.weaponSelectedLight = d.weaponSelectedLight;
        this.weaponUnselectedLight = d.weaponUnselectedLight;
        this.enableWheelParticles = d.enableWheelParticles;
        this.enableNearbyFade = d.enableNearbyFade;
        this.nearbyEntityMinAlpha = d.nearbyEntityMinAlpha;
        this.nearbyFadeRadius = d.nearbyFadeRadius;
        this.enableWeaponGlow = d.enableWeaponGlow;
        this.useShaderNativeGlow = d.useShaderNativeGlow;
        this.weaponSelectedGlow = d.weaponSelectedGlow;
        this.weaponUnselectedGlow = d.weaponUnselectedGlow;
        this.weaponSelectedGlowSize = d.weaponSelectedGlowSize;
        this.weaponUnselectedGlowSize = d.weaponUnselectedGlowSize;
        this.weaponGlowHue = d.weaponGlowHue;
        this.weaponGlowSaturation = d.weaponGlowSaturation;
        this.enableSelectedCoreFlare = d.enableSelectedCoreFlare;
        this.targetFov = d.targetFov;
        this.targetPitch = d.targetPitch;
        this.cameraShoulderOffset = d.cameraShoulderOffset;
        this.cameraDistance = d.cameraDistance;
        this.cameraThirdPersonPull = d.cameraThirdPersonPull;
        this.cameraUpOffset = d.cameraUpOffset;
        this.cameraOrbitYaw = d.cameraOrbitYaw;
        this.cameraOrbitSpeed = d.cameraOrbitSpeed;
        this.cameraLookRange = d.cameraLookRange;
        this.cameraLookSensitivity = d.cameraLookSensitivity;
        this.cameraSwayStrength = d.cameraSwayStrength;
        this.enableFrontCluster = d.enableFrontCluster;
        this.wheelVisibleCount = d.wheelVisibleCount;
        this.wheelFrontArcDeg = d.wheelFrontArcDeg;
        this.weaponOrbitRadius = d.weaponOrbitRadius;
        this.weaponAnchorHeight = d.weaponAnchorHeight;
        this.weaponVerticalScale = d.weaponVerticalScale;
        this.weaponDepthScale = d.weaponDepthScale;
        this.weaponSelectedScale = d.weaponSelectedScale;
        this.weaponUnselectedScale = d.weaponUnselectedScale;
        this.weaponSelectedDepthOffset = d.weaponSelectedDepthOffset;
        this.weaponSelectedLift = d.weaponSelectedLift;
        this.weaponSelectedTiltZ = d.weaponSelectedTiltZ;
        this.weaponHoverAmplitude = d.weaponHoverAmplitude;
        this.weaponPulseAmplitude = d.weaponPulseAmplitude;
        this.wheelOpenSpeed = d.wheelOpenSpeed;
        this.wheelCloseSpeed = d.wheelCloseSpeed;
        this.wheelSpinStiffness = d.wheelSpinStiffness;
        this.wheelSpinDamping = d.wheelSpinDamping;
        this.enableWeaponSelectSpin = d.enableWeaponSelectSpin;
        this.weaponSelectSpinTurns = d.weaponSelectSpinTurns;
        this.inventoryWheelTheme = d.inventoryWheelTheme;
        this.inventoryBorderStyle = d.inventoryBorderStyle;
        clamp();
    }

    public void save() {
        clamp();
        try {
            Path path = getPath();
            Files.createDirectories(path.getParent());
            Files.writeString(path, GSON.toJson(this), StandardCharsets.UTF_8);
            lastModifiedTime = Files.getLastModifiedTime(path);
        } catch (Exception ignored) {
        }
        savePresets();
    }

    public void clamp() {
        slowMotionRate = clampFloat(slowMotionRate, 0.05f, 1.0f);
        dofStrength = clampFloat(dofStrength, 0.0f, 1.0f);
        backgroundDimStrength = clampFloat(backgroundDimStrength, 0.0f, 1.0f);
        motionBlurStrength = clampFloat(motionBlurStrength, 0.0f, 1.5f);
        playerLightLevel = clampInt(playerLightLevel, 0, 15);
        weaponSelectedLight = clampInt(weaponSelectedLight, 0, 15);
        weaponUnselectedLight = clampInt(weaponUnselectedLight, 0, 15);
        weaponSelectedGlow = clampFloat(weaponSelectedGlow, 0.0f, 2.0f);
        weaponUnselectedGlow = clampFloat(weaponUnselectedGlow, 0.0f, 1.5f);
        weaponSelectedGlowSize = clampFloat(weaponSelectedGlowSize, 0.25f, 3.0f);
        weaponUnselectedGlowSize = clampFloat(weaponUnselectedGlowSize, 0.15f, 2.0f);
        weaponGlowHue = clampFloat(weaponGlowHue, 0.0f, 360.0f);
        weaponGlowSaturation = clampFloat(weaponGlowSaturation, 0.0f, 1.0f);
        targetFov = clampFloat(targetFov, 20.0f, 110.0f);
        targetPitch = clampFloat(targetPitch, -45.0f, 75.0f);
        cameraShoulderOffset = clampFloat(cameraShoulderOffset, 0.0f, 2.5f);
        cameraDistance = clampFloat(cameraDistance, 0.6f, 5.0f);
        cameraThirdPersonPull = clampFloat(cameraThirdPersonPull, 0.0f, 3.5f);
        cameraUpOffset = clampFloat(cameraUpOffset, -1.2f, 1.2f);
        cameraOrbitYaw = clampFloat(cameraOrbitYaw, -90.0f, 90.0f);
        cameraOrbitSpeed = clampFloat(cameraOrbitSpeed, 1.0f, 12.0f);
        cameraLookRange = clampFloat(cameraLookRange, 0.0f, 2.0f);
        cameraLookSensitivity = clampFloat(cameraLookSensitivity, 0.0f, 0.15f);
        cameraSwayStrength = clampFloat(cameraSwayStrength, 0.0f, 2.0f);
        wheelVisibleCount = clampInt(wheelVisibleCount, 2, 8);
        wheelFrontArcDeg = clampFloat(wheelFrontArcDeg, 35.0f, 220.0f);
        weaponOrbitRadius = clampFloat(weaponOrbitRadius, 0.35f, 3.0f);
        weaponAnchorHeight = clampFloat(weaponAnchorHeight, 0.1f, 1.3f);
        weaponVerticalScale = clampFloat(weaponVerticalScale, -1.5f, 1.5f);
        weaponDepthScale = clampFloat(weaponDepthScale, -1.5f, 1.5f);
        weaponSelectedScale = clampFloat(weaponSelectedScale, 0.15f, 2.0f);
        weaponUnselectedScale = clampFloat(weaponUnselectedScale, 0.12f, 1.5f);
        weaponSelectedDepthOffset = clampFloat(weaponSelectedDepthOffset, -1.5f, 1.5f);
        weaponSelectedLift = clampFloat(weaponSelectedLift, -0.2f, 0.4f);
        weaponSelectedTiltZ = clampFloat(weaponSelectedTiltZ, -60.0f, 60.0f);
        weaponHoverAmplitude = clampFloat(weaponHoverAmplitude, 0.0f, 0.3f);
        weaponPulseAmplitude = clampFloat(weaponPulseAmplitude, 0.0f, 0.2f);
        wheelOpenSpeed = clampFloat(wheelOpenSpeed, 2.0f, 16.0f);
        wheelCloseSpeed = clampFloat(wheelCloseSpeed, 3.0f, 20.0f);
        wheelSpinStiffness = clampFloat(wheelSpinStiffness, 50.0f, 300.0f);
        wheelSpinDamping = clampFloat(wheelSpinDamping, 8.0f, 35.0f);
        nearbyEntityMinAlpha = clampFloat(nearbyEntityMinAlpha, 0.05f, 1.0f);
        nearbyFadeRadius = clampFloat(nearbyFadeRadius, 2.5f, 12.0f);
        weaponSelectSpinTurns = clampFloat(weaponSelectSpinTurns, 0.25f, 2.0f);
        inventoryWheelTheme = clampInt(inventoryWheelTheme, 0, 5);
        inventoryBorderStyle = clampInt(inventoryBorderStyle, 0, 2);
        ensurePresets();
    }

    private static float clampFloat(float v, float min, float max) {
        if (Float.isNaN(v) || Float.isInfinite(v)) return min;
        return Math.max(min, Math.min(max, v));
    }

    private static int clampInt(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }
}
