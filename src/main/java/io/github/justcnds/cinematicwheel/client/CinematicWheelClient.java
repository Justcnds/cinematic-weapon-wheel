package io.github.justcnds.cinematicwheel.client;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.justcnds.cinematicwheel.CinematicWheelMod;
import io.github.justcnds.cinematicwheel.client.gui.InventoryWheelOverlay;
import io.github.justcnds.cinematicwheel.client.gui.TunerScreen;
import io.github.justcnds.cinematicwheel.client.render.FloatingWeaponWorldRenderer;
import io.github.justcnds.cinematicwheel.client.render.WheelOverlayRenderer;
import io.github.justcnds.cinematicwheel.client.state.EquipHelper;
import io.github.justcnds.cinematicwheel.client.state.RemoteWheelManager;
import io.github.justcnds.cinematicwheel.client.state.ToolScanner;
import io.github.justcnds.cinematicwheel.client.state.WheelSlowMoController;
import io.github.justcnds.cinematicwheel.client.state.WheelSoundHelper;
import io.github.justcnds.cinematicwheel.client.state.WheelState;
import io.github.justcnds.cinematicwheel.config.WheelConfig;
//? if fabric {
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
//? if >= 1.21.8 {
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
//?}
//? if >= 26.4 {
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
//?}
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.event.Event;
//?} elif neoforge && >= 1.20.6 {
/*import io.github.justcnds.cinematicwheel.client.state.WheelCameraBridge;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
//? if >= 26.4 {
import net.neoforged.neoforge.client.event.RegisterHudLayersEvent;
import net.neoforged.neoforge.client.event.RenderHudLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaHudLayers;
//?} else {
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
//?}
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;
import java.util.Set;
*///?} elif neoforge {
/*import io.github.justcnds.cinematicwheel.client.state.WheelCameraBridge;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.TickEvent;
*///?} elif forge {
/*import io.github.justcnds.cinematicwheel.client.state.WheelCameraBridge;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
*///?}
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

//? if fabric {
public class CinematicWheelClient implements ClientModInitializer {
//?} else {
/*public class CinematicWheelClient {
*///?}
    public static final Identifier WHEEL_HUD_ID = Identifier.fromNamespaceAndPath(
            CinematicWheelMod.MOD_ID, "weapon_wheel"
    );
    //? if >= 1.21.10 {
    //? if fabric {
    public static final KeyMapping.Category WHEEL_KEY_CATEGORY = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath(CinematicWheelMod.MOD_ID, "main")
    );
    //?} elif neoforge {
    /*public static final KeyMapping.Category WHEEL_KEY_CATEGORY = new KeyMapping.Category(
            Identifier.fromNamespaceAndPath(CinematicWheelMod.MOD_ID, "main")
    );
    private static boolean hudSlidePushed = false;
    *///?}
    //?} else {
    /*public static final String WHEEL_KEY_CATEGORY = "key.categories.cinematicwheel";
    //? if neoforge {
    private static boolean hudSlidePushed = false;
    //?}
    *///?}
    public static KeyMapping OPEN_WHEEL_KEY;
    public static KeyMapping OPEN_TUNER_KEY;
    private static final boolean[] PRESET_KEY_WAS_DOWN = new boolean[WheelConfig.PRESET_COUNT];

    //? if fabric {
    //? if >= 1.21.8 {
    private static final Identifier[] HIDDEN_HUD_ELEMENTS = new Identifier[] {
            VanillaHudElements.CROSSHAIR,
            VanillaHudElements.HOTBAR,
            VanillaHudElements.HELD_ITEM_TOOLTIP,
            VanillaHudElements.HEALTH_BAR,
            VanillaHudElements.FOOD_BAR,
            VanillaHudElements.ARMOR_BAR,
            VanillaHudElements.AIR_BAR,
            VanillaHudElements.MOUNT_HEALTH,
            VanillaHudElements.EXPERIENCE_LEVEL,
            VanillaHudElements.INFO_BAR
            //? if >= 26.3 {
            , VanillaHudElements.INFO_BAR_FOREGROUND
            //?}
    };
    //?}

    @Override
    public void onInitializeClient() {
        WheelConfig.get();
        RemoteWheelManager.initClient();

        //? if >= 26.3 {
        final InputConstants.Type kbType = InputConstants.Type.KEYBOARD;
        //?} else {
        /*final InputConstants.Type kbType = InputConstants.Type.KEYSYM;
        *///?}
        OPEN_WHEEL_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.cinematicwheel.open",
                kbType,
                InputConstants.KEY_LALT,
                WHEEL_KEY_CATEGORY
        ));

        OPEN_TUNER_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.cinematicwheel.tuner",
                kbType,
                InputConstants.KEY_F8,
                WHEEL_KEY_CATEGORY
        ));

        //? if >= 1.21.8 {
        for (Identifier id : HIDDEN_HUD_ELEMENTS) {
            final boolean slideUp = !id.equals(VanillaHudElements.CROSSHAIR);
            //? if >= 26.4 {
            HudElementRegistry.replaceElement(id, original -> graphics -> {
            //?} else {
            /*HudElementRegistry.replaceElement(id, original -> (graphics, deltaTracker) -> {
            *///?}
                if (WheelState.isOpen()) {
                    return;
                }
                float ret = WheelState.getHudReturnProgress();
                if (ret <= 0.001f) {
                    return;
                }
                if (slideUp && ret < 0.999f) {
                    float ease = WheelState.getHudReturnEased();
                    float slideY = (1.0f - ease) * 52.0f;
                    graphics.pose().pushMatrix();
                    graphics.pose().translate(0.0f, slideY);
                    //? if >= 26.4 {
                    original.extractRenderState(graphics);
                    //?} else {
                    /*original.extractRenderState(graphics, deltaTracker);
                    *///?}
                    graphics.pose().popMatrix();
                } else {
                    //? if >= 26.4 {
                    original.extractRenderState(graphics);
                    //?} else {
                    /*original.extractRenderState(graphics, deltaTracker);
                    *///?}
                }
            });
        }
        //?}

        //? if >= 26.4 {
        LevelRenderEvents.COLLECT_SUBMITS.register(ctx -> {
            FloatingWeaponWorldRenderer.collectSubmits(ctx);
        });
        //?}

        //? if >= 1.21.8 {
        //? if >= 26.4 {
        HudElementRegistry.addLast(WHEEL_HUD_ID, graphics -> {
        //?} else {
        /*HudElementRegistry.addLast(WHEEL_HUD_ID, (graphics, deltaTracker) -> {
        *///?}
            WheelOverlayRenderer.extract(graphics);
        });
        //?}

        ClientTickEvents.START_CLIENT_TICK.register(mc -> {
            if (WheelState.isOpen() && !WheelState.isPreviewMode()) {
                preventCrouch(mc);
            }
        });

        ClientTickEvents.END_CLIENT_TICK.register(CinematicWheelClient::onClientTick);

        final Identifier topmostPhase = Identifier.fromNamespaceAndPath(CinematicWheelMod.MOD_ID, "topmost_overlay");
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            var afterRender = ScreenEvents.afterExtract(screen);
            afterRender.addPhaseOrdering(Event.DEFAULT_PHASE, topmostPhase);
            //? if >= 26.4 {
            afterRender.register(topmostPhase, (scr, drawContext) ->
                    InventoryWheelOverlay.renderTopmost(scr, drawContext, drawContext.mouseX(), drawContext.mouseY()));
            //?} else {
            /*afterRender.register(topmostPhase, (scr, drawContext, mouseX, mouseY, tickDelta) ->
                    InventoryWheelOverlay.renderTopmost(scr, drawContext, mouseX, mouseY));
            *///?}
        });

        CinematicWheelMod.LOGGER.info("Cinematic Weapon Wheel initialized (client, Fabric).");
    }
    //?} elif neoforge && >= 1.20.6 {
    /*//? if >= 26.4 {
    private static final Set<Identifier> HIDDEN_HUD_LAYERS = Set.of(
            VanillaHudLayers.CROSSHAIR,
            VanillaHudLayers.HOTBAR,
            VanillaHudLayers.SELECTED_ITEM_NAME,
            VanillaHudLayers.PLAYER_HEALTH,
            VanillaHudLayers.FOOD_LEVEL,
            VanillaHudLayers.ARMOR_LEVEL,
            VanillaHudLayers.AIR_LEVEL,
            VanillaHudLayers.VEHICLE_HEALTH,
            VanillaHudLayers.EXPERIENCE_LEVEL,
            VanillaHudLayers.CONTEXTUAL_INFO_BAR_BACKGROUND,
            VanillaHudLayers.CONTEXTUAL_INFO_BAR
    );
    //?} else {
    private static final Set<Identifier> HIDDEN_HUD_LAYERS = Set.of(
            VanillaGuiLayers.CROSSHAIR,
            VanillaGuiLayers.HOTBAR,
            VanillaGuiLayers.SELECTED_ITEM_NAME,
            VanillaGuiLayers.PLAYER_HEALTH,
            VanillaGuiLayers.FOOD_LEVEL,
            VanillaGuiLayers.ARMOR_LEVEL,
            VanillaGuiLayers.AIR_LEVEL,
            VanillaGuiLayers.VEHICLE_HEALTH,
            VanillaGuiLayers.EXPERIENCE_LEVEL,
            //? if >= 1.21.8 {
            VanillaGuiLayers.CONTEXTUAL_INFO_BAR_BACKGROUND,
            VanillaGuiLayers.CONTEXTUAL_INFO_BAR
            //?} else {
            VanillaGuiLayers.EXPERIENCE_BAR,
            VanillaGuiLayers.JUMP_METER
            //?}
    );
    //?}

    public static void init(IEventBus modBus) {
        WheelConfig.get();
        RemoteWheelManager.initClient();

        modBus.addListener(CinematicWheelClient::onRegisterKeyMappings);
        modBus.addListener(CinematicWheelClient::onRegisterGuiLayers);

        NeoForge.EVENT_BUS.addListener(CinematicWheelClient::onRenderGuiLayerPre);
        NeoForge.EVENT_BUS.addListener(CinematicWheelClient::onRenderGuiLayerPost);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, CinematicWheelClient::onScreenRenderPost);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, CinematicWheelClient::onScreenMousePressedPre);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, CinematicWheelClient::onScreenKeyPressedPre);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, CinematicWheelClient::onComputeCameraAngles);
        NeoForge.EVENT_BUS.addListener(CinematicWheelClient::onClientTickPre);
        NeoForge.EVENT_BUS.addListener(CinematicWheelClient::onClientTickPost);

        CinematicWheelMod.LOGGER.info("Cinematic Weapon Wheel initialized (client, NeoForge).");
    }

    private static void onScreenRenderPost(ScreenEvent.Render.Post event) {
        //? if >= 26.4 {
        var gfx = event.getGuiGraphics();
        InventoryWheelOverlay.renderTopmost(event.getScreen(), gfx, gfx.mouseX(), gfx.mouseY());
        //?} else {
        InventoryWheelOverlay.renderTopmost(event.getScreen(), event.getGuiGraphics(), event.getMouseX(), event.getMouseY());
        //?}
    }

    private static void onScreenMousePressedPre(ScreenEvent.MouseButtonPressed.Pre event) {
        if (InventoryWheelOverlay.isOverlayActive()) {
            event.setCanceled(true);
        }
    }

    private static void onScreenKeyPressedPre(ScreenEvent.KeyPressed.Pre event) {
        //? if >= 1.21.10 {
        int keyCode = event.getKeyEvent().key();
        //?} else {
        int keyCode = event.getKeyCode();
        //?}
        if (InventoryWheelOverlay.handleKeyPressed(keyCode)) {
            event.setCanceled(true);
        }
    }

    private static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (WheelCameraBridge.State.isActive()) {
            WheelCameraBridge.State.reapply(event.getCamera());
            event.setYaw(WheelCameraBridge.State.getYaw());
            event.setPitch(WheelCameraBridge.State.getPitch());
            event.setRoll(0.0f);
        }
    }

    private static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        //? if >= 1.21.10 {
        event.registerCategory(WHEEL_KEY_CATEGORY);
        //?}
        //? if >= 26.3 {
        final InputConstants.Type kbType = InputConstants.Type.KEYBOARD;
        //?} else {
        final InputConstants.Type kbType = InputConstants.Type.KEYSYM;
        //?}
        OPEN_WHEEL_KEY = new KeyMapping(
                "key.cinematicwheel.open",
                kbType,
                InputConstants.KEY_LALT,
                WHEEL_KEY_CATEGORY
        );
        OPEN_TUNER_KEY = new KeyMapping(
                "key.cinematicwheel.tuner",
                kbType,
                InputConstants.KEY_F8,
                WHEEL_KEY_CATEGORY
        );
        event.register(OPEN_WHEEL_KEY);
        event.register(OPEN_TUNER_KEY);
    }

    //? if >= 26.4 {
    private static void onRegisterGuiLayers(RegisterHudLayersEvent event) {
        event.registerAboveAll(WHEEL_HUD_ID, graphics -> WheelOverlayRenderer.extract(graphics));
    }

    private static void onRenderGuiLayerPre(RenderHudLayerEvent.Pre event) {
        hudSlidePushed = false;
        if (!HIDDEN_HUD_LAYERS.contains(event.getName())) {
            return;
        }
        float ret = WheelState.getHudReturnProgress();
        if (WheelState.isOpen() || ret <= 0.001f) {
            event.setCanceled(true);
            return;
        }
        if (!event.getName().equals(VanillaHudLayers.CROSSHAIR) && ret < 0.999f) {
            float slideY = (1.0f - WheelState.getHudReturnEased()) * 52.0f;
            event.getGuiGraphics().pose().pushMatrix();
            event.getGuiGraphics().pose().translate(0.0f, slideY);
            hudSlidePushed = true;
        }
    }

    private static void onRenderGuiLayerPost(RenderHudLayerEvent.Post event) {
        if (hudSlidePushed) {
            event.getGuiGraphics().pose().popMatrix();
            hudSlidePushed = false;
        }
    }
    //?} else {
    private static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(WHEEL_HUD_ID, (graphics, deltaTracker) -> {
            WheelOverlayRenderer.extract(graphics);
        });
    }

    private static void onRenderGuiLayerPre(RenderGuiLayerEvent.Pre event) {
        hudSlidePushed = false;
        if (!HIDDEN_HUD_LAYERS.contains(event.getName())) {
            return;
        }
        float ret = WheelState.getHudReturnProgress();
        if (WheelState.isOpen() || ret <= 0.001f) {
            event.setCanceled(true);
            return;
        }
        if (!event.getName().equals(VanillaGuiLayers.CROSSHAIR) && ret < 0.999f) {
            float slideY = (1.0f - WheelState.getHudReturnEased()) * 52.0f;
            //? if >= 1.21.8 {
            event.getGuiGraphics().pose().pushMatrix();
            event.getGuiGraphics().pose().translate(0.0f, slideY);
            //?} else {
            event.getGuiGraphics().pose().pushPose();
            event.getGuiGraphics().pose().translate(0.0f, slideY, 0.0f);
            //?}
            hudSlidePushed = true;
        }
    }

    private static void onRenderGuiLayerPost(RenderGuiLayerEvent.Post event) {
        if (hudSlidePushed) {
            //? if >= 1.21.8 {
            event.getGuiGraphics().pose().popMatrix();
            //?} else {
            event.getGuiGraphics().pose().popPose();
            //?}
            hudSlidePushed = false;
        }
    }
    //?}

    private static void onClientTickPre(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (WheelState.isOpen() && !WheelState.isPreviewMode()) {
            preventCrouch(mc);
        }
    }

    private static void onClientTickPost(ClientTickEvent.Post event) {
        onClientTick(Minecraft.getInstance());
    }
    *///?} elif neoforge {
    /*public static void init(IEventBus modBus) {
        WheelConfig.get();
        RemoteWheelManager.initClient();

        modBus.addListener(CinematicWheelClient::onRegisterKeyMappings);
        //? if >= 1.20.2 && <= 1.20.4 {
        modBus.addListener(CinematicWheelClient::onRegisterLegacyGuiOverlays);
        //?}

        NeoForge.EVENT_BUS.addListener(CinematicWheelClient::onClientTickEvent);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, CinematicWheelClient::onScreenRenderPost);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, CinematicWheelClient::onScreenMousePressedPre);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, CinematicWheelClient::onScreenKeyPressedPre);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, CinematicWheelClient::onComputeCameraAngles);

        CinematicWheelMod.LOGGER.info("Cinematic Weapon Wheel initialized (client, NeoForge 1.20.4).");
    }

    //? if >= 1.20.2 && <= 1.20.4 {
    // NF 20.2.93 and 20.4.253 actual ExtendedGui render overrides Gui.render and
    // dispatches registered overlays without invoking the vanilla Gui render.
    private static void onRegisterLegacyGuiOverlays(net.neoforged.neoforge.client.event.RegisterGuiOverlaysEvent event) {
        event.registerAboveAll(WHEEL_HUD_ID, (gui, graphics, partialTick, screenWidth, screenHeight) -> {
            WheelOverlayRenderer.extract(graphics);
        });
    }
    //?}

    private static void onScreenRenderPost(ScreenEvent.Render.Post event) {
        InventoryWheelOverlay.renderTopmost(event.getScreen(), event.getGuiGraphics(), event.getMouseX(), event.getMouseY());
    }

    private static void onScreenMousePressedPre(ScreenEvent.MouseButtonPressed.Pre event) {
        if (InventoryWheelOverlay.isOverlayActive()) {
            event.setCanceled(true);
        }
    }

    private static void onScreenKeyPressedPre(ScreenEvent.KeyPressed.Pre event) {
        if (InventoryWheelOverlay.handleKeyPressed(event.getKeyCode())) {
            event.setCanceled(true);
        }
    }

    private static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (WheelCameraBridge.State.isActive()) {
            WheelCameraBridge.State.reapply(event.getCamera());
            event.setYaw(WheelCameraBridge.State.getYaw());
            event.setPitch(WheelCameraBridge.State.getPitch());
            event.setRoll(0.0f);
        }
    }

    private static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        OPEN_WHEEL_KEY = new KeyMapping(
                "key.cinematicwheel.open",
                InputConstants.Type.KEYSYM,
                InputConstants.KEY_LALT,
                WHEEL_KEY_CATEGORY
        );
        OPEN_TUNER_KEY = new KeyMapping(
                "key.cinematicwheel.tuner",
                InputConstants.Type.KEYSYM,
                InputConstants.KEY_F8,
                WHEEL_KEY_CATEGORY
        );
        event.register(OPEN_WHEEL_KEY);
        event.register(OPEN_TUNER_KEY);
    }

    private static void onClientTickEvent(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase == TickEvent.Phase.START) {
            if (WheelState.isOpen() && !WheelState.isPreviewMode()) {
                preventCrouch(mc);
            }
        } else {
            onClientTick(mc);
        }
    }
    *///?} elif forge {
    /*public static void init(IEventBus modBus) {
        WheelConfig.get();
        RemoteWheelManager.initClient();

        modBus.addListener(CinematicWheelClient::onRegisterKeyMappings);
        modBus.addListener(CinematicWheelClient::onRegisterLegacyForgeGuiOverlays);

        MinecraftForge.EVENT_BUS.addListener(CinematicWheelClient::onClientTickEvent);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, CinematicWheelClient::onScreenRenderPost);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, CinematicWheelClient::onScreenMousePressedPre);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, CinematicWheelClient::onScreenKeyPressedPre);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, CinematicWheelClient::onComputeCameraAngles);

        CinematicWheelMod.LOGGER.info("Cinematic Weapon Wheel initialized (client, Forge).");
    }

    // Forge47.3.0 actual ForgeGui overrides Gui.render, calling registered overlays.
    // Its old API requires unqualified String id; Forge supplies the active namespace.
    private static void onRegisterLegacyForgeGuiOverlays(net.minecraftforge.client.event.RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("weapon_wheel", (gui, graphics, partialTick, screenWidth, screenHeight) -> {
            WheelOverlayRenderer.extract(graphics);
        });
    }

    private static void onScreenRenderPost(ScreenEvent.Render.Post event) {
        InventoryWheelOverlay.renderTopmost(event.getScreen(), event.getGuiGraphics(), event.getMouseX(), event.getMouseY());
    }

    private static void onScreenMousePressedPre(ScreenEvent.MouseButtonPressed.Pre event) {
        if (InventoryWheelOverlay.isOverlayActive()) {
            event.setCanceled(true);
        }
    }

    private static void onScreenKeyPressedPre(ScreenEvent.KeyPressed.Pre event) {
        if (InventoryWheelOverlay.handleKeyPressed(event.getKeyCode())) {
            event.setCanceled(true);
        }
    }

    private static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (WheelCameraBridge.State.isActive()) {
            WheelCameraBridge.State.reapply(event.getCamera());
            event.setYaw(WheelCameraBridge.State.getYaw());
            event.setPitch(WheelCameraBridge.State.getPitch());
            event.setRoll(0.0f);
        }
    }

    private static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        OPEN_WHEEL_KEY = new KeyMapping(
                "key.cinematicwheel.open",
                InputConstants.Type.KEYSYM,
                InputConstants.KEY_LALT,
                WHEEL_KEY_CATEGORY
        );
        OPEN_TUNER_KEY = new KeyMapping(
                "key.cinematicwheel.tuner",
                InputConstants.Type.KEYSYM,
                InputConstants.KEY_F8,
                WHEEL_KEY_CATEGORY
        );
        event.register(OPEN_WHEEL_KEY);
        event.register(OPEN_TUNER_KEY);
    }

    private static void onClientTickEvent(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase == TickEvent.Phase.START) {
            if (WheelState.isOpen() && !WheelState.isPreviewMode()) {
                preventCrouch(mc);
            }
        } else {
            onClientTick(mc);
        }
    }
    *///?}

    private static boolean isTunerScreen(Screen screen) {
        return screen instanceof TunerScreen;
    }

    private static void onClientTick(Minecraft mc) {
        if (mc.player == null || mc.level == null) {
            WheelConfig.setActiveWorldScope(null);
            if (WheelState.isOpen()) {
                WheelState.closeWheel();
            }
            WheelSlowMoController.resetImmediately(mc);
            return;
        }

        WheelConfig.setActiveWorldScope(resolveWorldScope(mc));

        while (OPEN_TUNER_KEY != null && OPEN_TUNER_KEY.consumeClick()) {
            if (isTunerScreen(getScreen(mc))) {
                setScreen(mc, null);
            } else if (getScreen(mc) == null) {
                setScreen(mc, new TunerScreen());
            }
        }

        if (isTunerScreen(getScreen(mc))) {
            WheelSlowMoController.resetImmediately(mc);
            RemoteWheelManager.tickLocalSync(mc);
            handlePresetHotkeys(mc, true);
            return;
        }

        if (getScreen(mc) != null) {
            if (WheelState.isOpen()) {
                WheelState.closeWheel();
            }
            WheelSlowMoController.resetImmediately(mc);
            RemoteWheelManager.tickLocalSync(mc);
            return;
        }

        boolean keyDown = OPEN_WHEEL_KEY != null && OPEN_WHEEL_KEY.isDown();
        if (keyDown && !WheelState.isOpen()) {
            List<WheelState.WheelEntry> items = ToolScanner.scanForActivePreset(mc.player);
            int initialIdx = ToolScanner.findIndexForSlot(items, EquipHelper.getSelectedSlot(mc.player.getInventory()));
            WheelState.openWheel(items, initialIdx);
            WheelSoundHelper.playOpen();
            preventCrouch(mc);
        } else if (keyDown && WheelState.isOpen()) {
            preventCrouch(mc);
            handlePresetHotkeys(mc, false);
            WheelState.WheelEntry current = WheelState.getSelectedEntry();
            if (current != null) {
                int slot = current.inventorySlot();
                if (slot >= 0 && slot < 9 && EquipHelper.getSelectedSlot(mc.player.getInventory()) != slot) {
                    EquipHelper.setSelectedSlot(mc.player.getInventory(), slot);
                }
            }
        } else if (!keyDown && WheelState.isOpen()) {
            WheelState.WheelEntry selected = WheelState.getSelectedEntry();
            WheelState.closeWheel();
            if (selected != null) {
                EquipHelper.equipSlot(mc, selected.inventorySlot());
                WheelSoundHelper.playEquip();
            }
        }

        WheelSlowMoController.update(mc);
        RemoteWheelManager.tickLocalSync(mc);
    }

    private static String resolveWorldScope(Minecraft mc) {
        if (mc.hasSingleplayerServer()) {
            IntegratedServer server = mc.getSingleplayerServer();
            if (server != null) {
                try {
                    Path root = server.getWorldPath(LevelResource.ROOT).normalize();
                    Path folder = root.getFileName();
                    if (folder != null && !folder.toString().isBlank()) {
                        return "sp:" + folder.toString();
                    }
                } catch (Exception ignored) {
                }
                if (server.getWorldData() != null && server.getWorldData().getLevelName() != null) {
                    return "sp:" + server.getWorldData().getLevelName();
                }
            }
            return "sp:default";
        }
        ServerData serverData = mc.getCurrentServer();
        if (serverData != null && serverData.ip != null && !serverData.ip.isBlank()) {
            String normalizedIp = serverData.ip.trim().toLowerCase(Locale.ROOT);
            if (normalizedIp.endsWith(":25565")) {
                normalizedIp = normalizedIp.substring(0, normalizedIp.length() - 6);
            }
            if (serverData.isLan()) {
                String lanName = serverData.name != null ? serverData.name.trim() : "";
                return "lan:" + normalizedIp + "|" + lanName;
            }
            return "mp:" + normalizedIp;
        }
        if (mc.getConnection() != null
                && mc.getConnection().getConnection() != null
                && mc.getConnection().getConnection().getRemoteAddress() != null) {
            return "mp:" + mc.getConnection().getConnection().getRemoteAddress().toString();
        }
        return "unknown";
    }

    public static Screen getScreen(Minecraft mc) {
        //? if >= 26.2 {
        return mc.gui.screen();
        //?} else {
        /*return mc.screen;
        *///?}
    }

    public static void setScreen(Minecraft mc, Screen screen) {
        //? if >= 26.2 {
        mc.gui.setScreen(screen);
        //?} else {
        /*mc.setScreen(screen);
        *///?}
    }

    public static boolean isKeyDown(Minecraft mc, int key) {
        //? if >= 26.3 {
        return InputConstants.isKeyDown(key);
        //?} elif >= 1.21.10 {
        /*return mc != null && InputConstants.isKeyDown(mc.getWindow(), key);
        *///?} else {
        /*return mc != null && InputConstants.isKeyDown(mc.getWindow().getWindow(), key);
        *///?}
    }

    private static void handlePresetHotkeys(Minecraft mc, boolean previewMode) {
        WheelConfig cfg = WheelConfig.get();
        for (int i = 0; i < WheelConfig.PRESET_COUNT; i++) {
            boolean down = isKeyDown(mc, InputConstants.KEY_1 + i);
            if (down && !PRESET_KEY_WAS_DOWN[i] && cfg.activeWheelPreset != i) {
                cfg.activeWheelPreset = i;
                cfg.savePresets();
                List<WheelState.WheelEntry> items = ToolScanner.scanPresetOrFallback(mc.player, i);
                int initialIdx = ToolScanner.findIndexForSlot(items, EquipHelper.getSelectedSlot(mc.player.getInventory()));
                if (previewMode) {
                    WheelState.setPreviewMode(true, items, initialIdx);
                } else {
                    WheelState.openWheel(items, initialIdx);
                }
                WheelSoundHelper.playScrollTick();
            }
            PRESET_KEY_WAS_DOWN[i] = down;
        }
    }

    private static void preventCrouch(Minecraft mc) {
        if (mc.options != null && mc.options.keyShift.isDown()) {
            mc.options.keyShift.setDown(false);
        }
        if (mc.player != null) {
            mc.player.setShiftKeyDown(false);
        }
    }
}
