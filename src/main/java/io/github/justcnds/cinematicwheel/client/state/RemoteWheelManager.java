package io.github.justcnds.cinematicwheel.client.state;

import io.github.justcnds.cinematicwheel.config.WheelConfig;
import io.github.justcnds.cinematicwheel.network.WheelNetworkPayloads;
import io.github.justcnds.cinematicwheel.network.WheelNetworkPayloads.WheelSyncC2SPayload;
import io.github.justcnds.cinematicwheel.network.WheelNetworkPayloads.WheelSyncS2CPayload;
//? if fabric && >= 1.20.6 {
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
//?} elif fabric {
/*import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.network.FriendlyByteBuf;
*///?} elif neoforge && >= 1.21.8 {
/*import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.common.NeoForge;
*///?} elif neoforge {
/*import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.common.NeoForge;
*///?} elif forge {
/*import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.common.MinecraftForge;
*///?}
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class RemoteWheelManager {
    public static final class RemoteWheelState {
        public final UUID playerUuid;
        public boolean open;
        public int selectedIndex;
        public float ringYawDeg;
        public List<ItemStack> stacks = Collections.emptyList();
        public float openProgress = 0.0f;
        public float currentAngle = 0.0f;
        public float targetAngle = 0.0f;
        public long lastUpdateNanos = System.nanoTime();

        RemoteWheelState(UUID playerUuid) {
            this.playerUuid = playerUuid;
        }

        public float getEasedProgress() {
            float inv = 1.0f - Math.max(0.0f, Math.min(1.0f, openProgress));
            return 1.0f - inv * inv * inv;
        }
    }

    private static final Map<UUID, RemoteWheelState> REMOTE_WHEELS = new ConcurrentHashMap<>();
    private static boolean initialized = false;

    private static boolean lastSentOpen = false;
    private static int lastSentSelected = -1;
    private static float lastSentYaw = 0.0f;
    private static List<String> lastSentItems = Collections.emptyList();
    private static int yawSyncTicker = 0;
    private static long lastFrameNanos = System.nanoTime();

    private RemoteWheelManager() {}

    public static void initClient() {
        if (initialized) return;
        initialized = true;
        WheelNetworkPayloads.clientS2CHandler = RemoteWheelManager::handleS2C;

        //? if fabric && >= 1.20.6 {
        ClientPlayNetworking.registerGlobalReceiver(WheelSyncS2CPayload.TYPE, (payload, context) -> {
            context.client().execute(() -> handleS2C(payload));
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> clearAll());
        //?} elif fabric {
        /*ClientPlayNetworking.registerGlobalReceiver(WheelNetworkPayloads.S2C_ID, (client, handler, buf, responseSender) -> {
            WheelSyncS2CPayload payload = WheelSyncS2CPayload.readBuf(buf);
            client.execute(() -> handleS2C(payload));
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> clearAll());
        *///?} elif neoforge {
        /*NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> clearAll());
        *///?} elif forge {
        /*MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> clearAll());
        *///?}
    }

    public static void clearAll() {
        REMOTE_WHEELS.clear();
        lastSentOpen = false;
        lastSentSelected = -1;
        lastSentItems = Collections.emptyList();
        yawSyncTicker = 0;
    }

    public static Collection<RemoteWheelState> getActiveRemoteWheels() {
        return REMOTE_WHEELS.values();
    }

    public static int getActiveRemoteCount() {
        int count = 0;
        for (RemoteWheelState st : REMOTE_WHEELS.values()) {
            if (st.open || st.openProgress > 0.01f) count++;
        }
        return count;
    }

    public static void handleS2C(WheelSyncS2CPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.getUUID().equals(payload.playerUuid())) {
            return;
        }
        RemoteWheelState st = REMOTE_WHEELS.computeIfAbsent(payload.playerUuid(), RemoteWheelState::new);
        st.lastUpdateNanos = System.nanoTime();
        if (!payload.open() || payload.itemIds() == null || payload.itemIds().isEmpty()) {
            st.open = false;
            return;
        }

        List<ItemStack> resolved = new ArrayList<>(payload.itemIds().size());
        for (String rawId : payload.itemIds()) {
            Identifier id = Identifier.tryParse(rawId);
            if (id != null) {
                Item item = BuiltInRegistries.ITEM.getValue(id);
                if (item != null && item != Items.AIR) {
                    resolved.add(new ItemStack(item));
                }
            }
        }
        if (resolved.isEmpty()) {
            st.open = false;
            return;
        }

        boolean wasOpen = st.open;
        st.open = true;
        st.stacks = resolved;
        st.selectedIndex = Math.floorMod(payload.selectedIndex(), resolved.size());
        st.ringYawDeg = payload.ringYawDeg();
        float target = (float) (Math.PI * 0.5 - (Math.PI * 2.0 * st.selectedIndex) / resolved.size());
        if (!wasOpen) {
            st.currentAngle = target;
            st.targetAngle = target;
        } else {
            float diff = wrapPi(target - st.targetAngle);
            st.targetAngle += diff;
        }
    }

    private static boolean canSendC2S(Minecraft mc) {
        try {
            //? if fabric && >= 1.20.6 {
            return ClientPlayNetworking.canSend(WheelSyncC2SPayload.TYPE);
            //?} elif fabric {
            /*return ClientPlayNetworking.canSend(WheelNetworkPayloads.C2S_ID);
            *///?} elif neoforge && >= 1.20.6 {
            /*return mc.getConnection() != null && mc.getConnection().hasChannel(WheelSyncC2SPayload.TYPE);
            *///?} elif neoforge && > 1.20.2 {
            /*return mc.getConnection() != null && mc.getConnection().isConnected(WheelNetworkPayloads.C2S_ID);
            *///?} elif forge || neoforge {
            /*return mc.getConnection() != null && WheelNetworkPayloads.FORGE_CHANNEL.isRemotePresent(mc.getConnection().getConnection());
            *///?}
        } catch (Exception ignored) {
            return false;
        }
    }

    private static void sendC2S(WheelSyncC2SPayload payload) {
        //? if fabric && >= 1.20.6 {
        ClientPlayNetworking.send(payload);
        //?} elif fabric {
        /*FriendlyByteBuf buf = PacketByteBufs.create();
        WheelSyncC2SPayload.writeBuf(buf, payload);
        ClientPlayNetworking.send(WheelNetworkPayloads.C2S_ID, buf);
        *///?} elif neoforge && >= 1.21.8 {
        /*ClientPacketDistributor.sendToServer(payload);
        *///?} elif neoforge && >= 1.20.6 {
        /*PacketDistributor.sendToServer(payload);
        *///?} elif neoforge && > 1.20.2 {
        /*PacketDistributor.SERVER.noArg().send(payload);
        *///?} elif forge || neoforge {
        /*WheelNetworkPayloads.FORGE_CHANNEL.sendToServer(payload);
        *///?}
    }

    public static void tickLocalSync(Minecraft mc) {
        if (mc == null || mc.player == null || mc.level == null || mc.getConnection() == null) {
            if (!REMOTE_WHEELS.isEmpty() || lastSentOpen) {
                clearAll();
            }
            return;
        }

        if (!canSendC2S(mc)) {
            lastSentOpen = false;
            lastSentSelected = -1;
            lastSentItems = Collections.emptyList();
            return;
        }

        WheelConfig cfg = WheelConfig.get();
        boolean wantOpen = cfg.broadcastWheelPose
                && WheelState.isOpen()
                && !WheelState.isPreviewMode()
                && mc.player.isAlive()
                && io.github.justcnds.cinematicwheel.client.CinematicWheelClient.getScreen(mc) == null;

        if (!wantOpen) {
            if (lastSentOpen) {
                sendC2S(new WheelSyncC2SPayload(false, 0, 0.0f, Collections.emptyList()));
                lastSentOpen = false;
                lastSentSelected = -1;
                lastSentItems = Collections.emptyList();
            }
            return;
        }

        List<WheelState.WheelEntry> entries = WheelState.getEntries();
        if (entries.isEmpty()) {
            if (lastSentOpen) {
                sendC2S(new WheelSyncC2SPayload(false, 0, 0.0f, Collections.emptyList()));
                lastSentOpen = false;
                lastSentSelected = -1;
                lastSentItems = Collections.emptyList();
            }
            return;
        }

        List<String> itemIds = new ArrayList<>(Math.min(8, entries.size()));
        for (int i = 0; i < entries.size() && itemIds.size() < 8; i++) {
            WheelState.WheelEntry entry = entries.get(i);
            ItemStack stack = !entry.displayStack().isEmpty()
                    ? entry.displayStack()
                    : mc.player.getInventory().getItem(entry.inventorySlot());
            if (!stack.isEmpty()) {
                itemIds.add(ToolScanner.getItemId(stack));
            }
        }
        if (itemIds.isEmpty()) return;

        int sel = Math.floorMod(WheelState.getSelectedIndex(), itemIds.size());
        float yaw = mc.player.getYRot();
        yawSyncTicker++;
        boolean changed = !lastSentOpen
                || sel != lastSentSelected
                || !Objects.equals(itemIds, lastSentItems)
                || (yawSyncTicker >= 4 && Math.abs(yaw - lastSentYaw) > 2.5f);

        if (changed) {
            yawSyncTicker = 0;
            lastSentOpen = true;
            lastSentSelected = sel;
            lastSentYaw = yaw;
            lastSentItems = itemIds;
            sendC2S(new WheelSyncC2SPayload(true, sel, yaw, itemIds));
        }
    }

    public static void updateFrame() {
        long now = System.nanoTime();
        float dt = Math.min(0.05f, Math.max(0.0001f, (now - lastFrameNanos) / 1_000_000_000.0f));
        lastFrameNanos = now;

        if (REMOTE_WHEELS.isEmpty()) return;
        WheelConfig cfg = WheelConfig.get();
        Iterator<Map.Entry<UUID, RemoteWheelState>> it = REMOTE_WHEELS.entrySet().iterator();
        while (it.hasNext()) {
            RemoteWheelState st = it.next().getValue();
            if (st.open && (now - st.lastUpdateNanos) > 15_000_000_000L) {
                st.open = false;
            }
            float targetP = st.open ? 1.0f : 0.0f;
            float speed = st.open ? cfg.wheelOpenSpeed : cfg.wheelCloseSpeed;
            float alpha = 1.0f - (float) Math.exp(-Math.max(1.0f, speed) * dt);
            st.openProgress += (targetP - st.openProgress) * alpha;
            if (Math.abs(targetP - st.openProgress) < 0.002f) {
                st.openProgress = targetP;
            }
            float angAlpha = 1.0f - (float) Math.exp(-14.0 * dt);
            st.currentAngle += (st.targetAngle - st.currentAngle) * angAlpha;

            if (!st.open && st.openProgress <= 0.002f) {
                it.remove();
            }
        }
    }

    private static float wrapPi(float a) {
        float twoPi = (float) (Math.PI * 2.0);
        a = (float) ((a + Math.PI) % twoPi);
        if (a < 0.0f) a += twoPi;
        return a - (float) Math.PI;
    }
}
