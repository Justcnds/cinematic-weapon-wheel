package io.github.justcnds.cinematicwheel.network;

import io.github.justcnds.cinematicwheel.CinematicWheelMod;
//? if fabric && >= 1.20.6 {
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
//?} elif fabric {
/*import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
*///?} elif neoforge && >= 1.20.6 {
/*import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
*///?} elif neoforge && > 1.20.2 {
/*import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.TickEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlerEvent;
import net.neoforged.neoforge.network.registration.IPayloadRegistrar;
*///?} elif neoforge {
/*import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.TickEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PlayNetworkDirection;
import net.neoforged.neoforge.network.NetworkRegistry;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.simple.SimpleChannel;
*///?} elif forge {
/*import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
*///?}
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Optional multiplayer networking for broadcasting floating 3D weapon wheels between
 * players who both have Cinematic Weapon Wheel installed on a server that also has it.
 * 100% optional, vanilla-safe, and dedicated-server safe (zero client imports).
 */
public final class WheelNetworkPayloads {
    public static final int MAX_SYNC_ITEMS = 8;

    /** Registered by RemoteWheelManager on client init so this common class stays 100% server-safe. */
    public static volatile Consumer<WheelSyncS2CPayload> clientS2CHandler;

    private static final class ActiveServerWheel {
        final WheelSyncS2CPayload payload;
        final ServerLevel level;
        final long updatedAtMillis;

        ActiveServerWheel(WheelSyncS2CPayload payload, ServerLevel level) {
            this.payload = payload;
            this.level = level;
            this.updatedAtMillis = System.currentTimeMillis();
        }
    }

    private static final Map<UUID, ActiveServerWheel> ACTIVE_WHEELS = new ConcurrentHashMap<>();
    private static boolean registered = false;

    public static final Identifier C2S_ID = Identifier.fromNamespaceAndPath(
            CinematicWheelMod.MOD_ID, "wheel_sync_c2s"
    );
    public static final Identifier S2C_ID = Identifier.fromNamespaceAndPath(
            CinematicWheelMod.MOD_ID, "wheel_sync_s2c"
    );
    //? if forge || (neoforge && <= 1.20.2) {
    /*public static final SimpleChannel FORGE_CHANNEL = NetworkRegistry.newSimpleChannel(
            Identifier.fromNamespaceAndPath(CinematicWheelMod.MOD_ID, "main"),
            () -> "1",
            s -> "1".equals(s) || NetworkRegistry.ACCEPTVANILLA.equals(s),
            s -> "1".equals(s) || NetworkRegistry.ACCEPTVANILLA.equals(s)
    );
    *///?}

    private WheelNetworkPayloads() {}

    public record WheelSyncC2SPayload(
            boolean open,
            int selectedIndex,
            float ringYawDeg,
            List<String> itemIds
    //? if >= 1.20.6 || (neoforge && > 1.20.2) {
    ) implements CustomPacketPayload {
    //?} else {
    /*) {
    *///?}
        //? if >= 1.20.6 {
        public static final CustomPacketPayload.Type<WheelSyncC2SPayload> TYPE =
                new CustomPacketPayload.Type<>(C2S_ID);

        public static final StreamCodec<RegistryFriendlyByteBuf, WheelSyncC2SPayload> CODEC =
                StreamCodec.of(WheelSyncC2SPayload::writeBuf, WheelSyncC2SPayload::readBuf);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
        //?} elif neoforge && > 1.20.2 {
        /*@Override
        public void write(FriendlyByteBuf buf) {
            writeBuf(buf, this);
        }

        @Override
        public Identifier id() {
            return C2S_ID;
        }
        *///?}

        public static void writeBuf(FriendlyByteBuf buf, WheelSyncC2SPayload p) {
            buf.writeBoolean(p.open);
            buf.writeVarInt(p.selectedIndex);
            buf.writeFloat(p.ringYawDeg);
            List<String> list = p.itemIds == null ? Collections.emptyList() : p.itemIds;
            int count = Math.min(MAX_SYNC_ITEMS, list.size());
            buf.writeVarInt(count);
            for (int i = 0; i < count; i++) {
                String id = list.get(i);
                buf.writeUtf(id == null ? "" : id, 128);
            }
        }

        public static WheelSyncC2SPayload readBuf(FriendlyByteBuf buf) {
            boolean open = buf.readBoolean();
            int selectedIndex = buf.readVarInt();
            float ringYawDeg = buf.readFloat();
            int count = Math.max(0, Math.min(MAX_SYNC_ITEMS, buf.readVarInt()));
            List<String> items = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                items.add(buf.readUtf(128));
            }
            return new WheelSyncC2SPayload(open, selectedIndex, ringYawDeg, items);
        }
    }

    public record WheelSyncS2CPayload(
            UUID playerUuid,
            boolean open,
            int selectedIndex,
            float ringYawDeg,
            List<String> itemIds
    //? if >= 1.20.6 || (neoforge && > 1.20.2) {
    ) implements CustomPacketPayload {
    //?} else {
    /*) {
    *///?}
        //? if >= 1.20.6 {
        public static final CustomPacketPayload.Type<WheelSyncS2CPayload> TYPE =
                new CustomPacketPayload.Type<>(S2C_ID);

        public static final StreamCodec<RegistryFriendlyByteBuf, WheelSyncS2CPayload> CODEC =
                StreamCodec.of(WheelSyncS2CPayload::writeBuf, WheelSyncS2CPayload::readBuf);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
        //?} elif neoforge && > 1.20.2 {
        /*@Override
        public void write(FriendlyByteBuf buf) {
            writeBuf(buf, this);
        }

        @Override
        public Identifier id() {
            return S2C_ID;
        }
        *///?}

        public static void writeBuf(FriendlyByteBuf buf, WheelSyncS2CPayload p) {
            buf.writeUUID(p.playerUuid);
            buf.writeBoolean(p.open);
            buf.writeVarInt(p.selectedIndex);
            buf.writeFloat(p.ringYawDeg);
            List<String> list = p.itemIds == null ? Collections.emptyList() : p.itemIds;
            int count = Math.min(MAX_SYNC_ITEMS, list.size());
            buf.writeVarInt(count);
            for (int i = 0; i < count; i++) {
                String id = list.get(i);
                buf.writeUtf(id == null ? "" : id, 128);
            }
        }

        public static WheelSyncS2CPayload readBuf(FriendlyByteBuf buf) {
            UUID uuid = buf.readUUID();
            boolean open = buf.readBoolean();
            int selectedIndex = buf.readVarInt();
            float ringYawDeg = buf.readFloat();
            int count = Math.max(0, Math.min(MAX_SYNC_ITEMS, buf.readVarInt()));
            List<String> items = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                items.add(buf.readUtf(128));
            }
            return new WheelSyncS2CPayload(uuid, open, selectedIndex, ringYawDeg, items);
        }
    }

    //? if fabric && >= 1.20.6 {
    public static void registerCommon() {
        if (registered) return;
        registered = true;

        PayloadTypeRegistry.serverboundPlay().register(WheelSyncC2SPayload.TYPE, WheelSyncC2SPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(WheelSyncS2CPayload.TYPE, WheelSyncS2CPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(WheelSyncC2SPayload.TYPE, (payload, context) -> {
            ServerPlayer sender = context.player();
            if (sender == null) return;
            handleC2S(sender, payload);
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            if (handler.player != null) {
                clearAndBroadcastClose(handler.player);
            }
        });

        EntityTrackingEvents.START_TRACKING.register((trackedEntity, viewer) -> {
            if (trackedEntity instanceof ServerPlayer trackedPlayer && viewer != trackedPlayer) {
                ActiveServerWheel active = ACTIVE_WHEELS.get(trackedPlayer.getUUID());
                if (active != null && active.payload.open() && canSendTo(viewer)) {
                    sendTo(viewer, active.payload);
                }
            }
        });

        EntityTrackingEvents.STOP_TRACKING.register((trackedEntity, viewer) -> {
            if (trackedEntity instanceof ServerPlayer trackedPlayer && viewer != trackedPlayer) {
                if (canSendTo(viewer)) {
                    sendTo(viewer, closedPayload(trackedPlayer.getUUID()));
                }
            }
        });

        ServerTickEvents.END_SERVER_TICK.register(WheelNetworkPayloads::tickServerCleanup);
    }
    //?} elif fabric {
    /*public static void registerCommon() {
        if (registered) return;
        registered = true;

        ServerPlayNetworking.registerGlobalReceiver(C2S_ID, (server, player, handler, buf, responseSender) -> {
            WheelSyncC2SPayload payload = WheelSyncC2SPayload.readBuf(buf);
            server.execute(() -> handleC2S(player, payload));
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            if (handler.player != null) {
                clearAndBroadcastClose(handler.player);
            }
        });

        EntityTrackingEvents.START_TRACKING.register((trackedEntity, viewer) -> {
            if (trackedEntity instanceof ServerPlayer trackedPlayer && viewer != trackedPlayer) {
                ActiveServerWheel active = ACTIVE_WHEELS.get(trackedPlayer.getUUID());
                if (active != null && active.payload.open() && canSendTo(viewer)) {
                    sendTo(viewer, active.payload);
                }
            }
        });

        EntityTrackingEvents.STOP_TRACKING.register((trackedEntity, viewer) -> {
            if (trackedEntity instanceof ServerPlayer trackedPlayer && viewer != trackedPlayer) {
                if (canSendTo(viewer)) {
                    sendTo(viewer, closedPayload(trackedPlayer.getUUID()));
                }
            }
        });

        ServerTickEvents.END_SERVER_TICK.register(WheelNetworkPayloads::tickServerCleanup);
    }
    *///?} elif neoforge && >= 1.20.6 {
    /*public static void registerCommon(IEventBus modBus) {
        if (registered) return;
        registered = true;

        modBus.addListener((RegisterPayloadHandlersEvent event) -> {
            PayloadRegistrar registrar = event.registrar("1").optional();
            registrar.playToServer(WheelSyncC2SPayload.TYPE, WheelSyncC2SPayload.CODEC, (payload, ctx) -> {
                if (ctx.player() instanceof ServerPlayer sp) {
                    ctx.enqueueWork(() -> handleC2S(sp, payload));
                }
            });
            registrar.playToClient(WheelSyncS2CPayload.TYPE, WheelSyncS2CPayload.CODEC, (payload, ctx) -> {
                ctx.enqueueWork(() -> {
                    Consumer<WheelSyncS2CPayload> handler = clientS2CHandler;
                    if (handler != null) {
                        handler.accept(payload);
                    }
                });
            });
        });

        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer sp) {
                clearAndBroadcastClose(sp);
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.StartTracking event) -> {
            if (event.getTarget() instanceof ServerPlayer tracked && event.getEntity() instanceof ServerPlayer viewer && viewer != tracked) {
                ActiveServerWheel active = ACTIVE_WHEELS.get(tracked.getUUID());
                if (active != null && active.payload.open() && canSendTo(viewer)) {
                    sendTo(viewer, active.payload);
                }
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.StopTracking event) -> {
            if (event.getTarget() instanceof ServerPlayer tracked && event.getEntity() instanceof ServerPlayer viewer && viewer != tracked) {
                if (canSendTo(viewer)) {
                    sendTo(viewer, closedPayload(tracked.getUUID()));
                }
            }
        });
        NeoForge.EVENT_BUS.addListener((LivingDeathEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer sp) {
                clearAndBroadcastClose(sp);
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer sp) {
                clearAndBroadcastClose(sp);
            }
        });
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> {
            tickServerCleanup(event.getServer());
        });
    }
    *///?} elif neoforge && > 1.20.2 {
    /*public static void registerCommon(IEventBus modBus) {
        if (registered) return;
        registered = true;

        modBus.addListener((RegisterPayloadHandlerEvent event) -> {
            IPayloadRegistrar registrar = event.registrar(CinematicWheelMod.MOD_ID).versioned("1").optional();
            registrar.play(C2S_ID, WheelSyncC2SPayload::readBuf, handler -> handler.server((payload, ctx) -> {
                ctx.workHandler().execute(() -> {
                    if (ctx.player().orElse(null) instanceof ServerPlayer sp) {
                        handleC2S(sp, payload);
                    }
                });
            }));
            registrar.play(S2C_ID, WheelSyncS2CPayload::readBuf, handler -> handler.client((payload, ctx) -> {
                ctx.workHandler().execute(() -> {
                    Consumer<WheelSyncS2CPayload> h = clientS2CHandler;
                    if (h != null) {
                        h.accept(payload);
                    }
                });
            }));
        });

        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer sp) {
                clearAndBroadcastClose(sp);
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.StartTracking event) -> {
            if (event.getTarget() instanceof ServerPlayer tracked && event.getEntity() instanceof ServerPlayer viewer && viewer != tracked) {
                ActiveServerWheel active = ACTIVE_WHEELS.get(tracked.getUUID());
                if (active != null && active.payload.open() && canSendTo(viewer)) {
                    sendTo(viewer, active.payload);
                }
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.StopTracking event) -> {
            if (event.getTarget() instanceof ServerPlayer tracked && event.getEntity() instanceof ServerPlayer viewer && viewer != tracked) {
                if (canSendTo(viewer)) {
                    sendTo(viewer, closedPayload(tracked.getUUID()));
                }
            }
        });
        NeoForge.EVENT_BUS.addListener((LivingDeathEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer sp) {
                clearAndBroadcastClose(sp);
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer sp) {
                clearAndBroadcastClose(sp);
            }
        });
        NeoForge.EVENT_BUS.addListener((TickEvent.ServerTickEvent event) -> {
            if (event.phase == TickEvent.Phase.END) {
                tickServerCleanup(event.getServer());
            }
        });
    }
    *///?} elif neoforge {
    /*public static void registerCommon(IEventBus modBus) {
        if (registered) return;
        registered = true;

        FORGE_CHANNEL.messageBuilder(WheelSyncC2SPayload.class, 0, PlayNetworkDirection.PLAY_TO_SERVER)
                .encoder((msg, buf) -> WheelSyncC2SPayload.writeBuf(buf, msg))
                .decoder(WheelSyncC2SPayload::readBuf)
                .consumerMainThread((msg, ctxSup) -> {
                    ServerPlayer sp = ctxSup.getSender();
                    if (sp != null) {
                        handleC2S(sp, msg);
                    }
                })
                .add();

        FORGE_CHANNEL.messageBuilder(WheelSyncS2CPayload.class, 1, PlayNetworkDirection.PLAY_TO_CLIENT)
                .encoder((msg, buf) -> WheelSyncS2CPayload.writeBuf(buf, msg))
                .decoder(WheelSyncS2CPayload::readBuf)
                .consumerMainThread((msg, ctxSup) -> {
                    Consumer<WheelSyncS2CPayload> h = clientS2CHandler;
                    if (h != null) {
                        h.accept(msg);
                    }
                })
                .add();

        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer sp) {
                clearAndBroadcastClose(sp);
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.StartTracking event) -> {
            if (event.getTarget() instanceof ServerPlayer tracked && event.getEntity() instanceof ServerPlayer viewer && viewer != tracked) {
                ActiveServerWheel active = ACTIVE_WHEELS.get(tracked.getUUID());
                if (active != null && active.payload.open() && canSendTo(viewer)) {
                    sendTo(viewer, active.payload);
                }
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.StopTracking event) -> {
            if (event.getTarget() instanceof ServerPlayer tracked && event.getEntity() instanceof ServerPlayer viewer && viewer != tracked) {
                if (canSendTo(viewer)) {
                    sendTo(viewer, closedPayload(tracked.getUUID()));
                }
            }
        });
        NeoForge.EVENT_BUS.addListener((LivingDeathEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer sp) {
                clearAndBroadcastClose(sp);
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer sp) {
                clearAndBroadcastClose(sp);
            }
        });
        NeoForge.EVENT_BUS.addListener((TickEvent.ServerTickEvent event) -> {
            if (event.phase == TickEvent.Phase.END) {
                tickServerCleanup(event.getServer());
            }
        });
    }
    *///?} elif forge {
    /*public static void registerCommon() {
        if (registered) return;
        registered = true;

        FORGE_CHANNEL.messageBuilder(WheelSyncC2SPayload.class, 0, NetworkDirection.PLAY_TO_SERVER)
                .encoder((msg, buf) -> WheelSyncC2SPayload.writeBuf(buf, msg))
                .decoder(WheelSyncC2SPayload::readBuf)
                .consumerMainThread((msg, ctxSup) -> {
                    ServerPlayer sp = ctxSup.get().getSender();
                    if (sp != null) {
                        handleC2S(sp, msg);
                    }
                })
                .add();

        FORGE_CHANNEL.messageBuilder(WheelSyncS2CPayload.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((msg, buf) -> WheelSyncS2CPayload.writeBuf(buf, msg))
                .decoder(WheelSyncS2CPayload::readBuf)
                .consumerMainThread((msg, ctxSup) -> {
                    Consumer<WheelSyncS2CPayload> h = clientS2CHandler;
                    if (h != null) {
                        h.accept(msg);
                    }
                })
                .add();

        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer sp) {
                clearAndBroadcastClose(sp);
            }
        });
        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.StartTracking event) -> {
            if (event.getTarget() instanceof ServerPlayer tracked && event.getEntity() instanceof ServerPlayer viewer && viewer != tracked) {
                ActiveServerWheel active = ACTIVE_WHEELS.get(tracked.getUUID());
                if (active != null && active.payload.open() && canSendTo(viewer)) {
                    sendTo(viewer, active.payload);
                }
            }
        });
        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.StopTracking event) -> {
            if (event.getTarget() instanceof ServerPlayer tracked && event.getEntity() instanceof ServerPlayer viewer && viewer != tracked) {
                if (canSendTo(viewer)) {
                    sendTo(viewer, closedPayload(tracked.getUUID()));
                }
            }
        });
        MinecraftForge.EVENT_BUS.addListener((LivingDeathEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer sp) {
                clearAndBroadcastClose(sp);
            }
        });
        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer sp) {
                clearAndBroadcastClose(sp);
            }
        });
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ServerTickEvent event) -> {
            if (event.phase == TickEvent.Phase.END) {
                tickServerCleanup(event.getServer());
            }
        });
    }
    *///?}

    private static boolean canSendTo(ServerPlayer viewer) {
        //? if fabric && >= 1.20.6 {
        return ServerPlayNetworking.canSend(viewer, WheelSyncS2CPayload.TYPE);
        //?} elif fabric {
        /*return ServerPlayNetworking.canSend(viewer, S2C_ID);
        *///?} elif neoforge && >= 1.20.6 {
        /*return viewer.connection != null && viewer.connection.hasChannel(WheelSyncS2CPayload.TYPE);
        *///?} elif neoforge && > 1.20.2 {
        /*return viewer.connection != null && viewer.connection.isConnected(S2C_ID);
        *///?} elif forge || neoforge {
        /*return viewer.connection != null && FORGE_CHANNEL.isRemotePresent(viewer.connection.connection);
        *///?}
    }

    private static void sendTo(ServerPlayer viewer, WheelSyncS2CPayload payload) {
        //? if fabric && >= 1.20.6 {
        ServerPlayNetworking.send(viewer, payload);
        //?} elif fabric {
        /*FriendlyByteBuf buf = PacketByteBufs.create();
        WheelSyncS2CPayload.writeBuf(buf, payload);
        ServerPlayNetworking.send(viewer, S2C_ID, buf);
        *///?} elif neoforge && >= 1.20.6 {
        /*PacketDistributor.sendToPlayer(viewer, payload);
        *///?} elif neoforge && > 1.20.2 {
        /*PacketDistributor.PLAYER.with(viewer).send(payload);
        *///?} elif forge || neoforge {
        /*FORGE_CHANNEL.send(PacketDistributor.PLAYER.with(() -> viewer), payload);
        *///?}
    }

    private static void handleC2S(ServerPlayer sender, WheelSyncC2SPayload payload) {
        UUID uuid = sender.getUUID();
        boolean validOpen = payload.open() && sender.isAlive() && !sender.isRemoved()
                && payload.itemIds() != null && !payload.itemIds().isEmpty();

        if (!validOpen) {
            clearAndBroadcastClose(sender);
            return;
        }

        int count = Math.min(MAX_SYNC_ITEMS, payload.itemIds().size());
        List<String> sanitized = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            String raw = payload.itemIds().get(i);
            if (raw != null && !raw.isBlank()) {
                sanitized.add(raw);
            }
        }
        if (sanitized.isEmpty()) {
            clearAndBroadcastClose(sender);
            return;
        }

        int safeIdx = Math.floorMod(payload.selectedIndex(), sanitized.size());
        float safeYaw = Float.isFinite(payload.ringYawDeg()) ? payload.ringYawDeg() : sender.getYRot();
        WheelSyncS2CPayload s2c = new WheelSyncS2CPayload(uuid, true, safeIdx, safeYaw, sanitized);
        ACTIVE_WHEELS.put(uuid, new ActiveServerWheel(s2c, (ServerLevel) sender.level()));
        broadcastToTracking(sender, s2c);
    }

    private static void clearAndBroadcastClose(ServerPlayer player) {
        UUID uuid = player.getUUID();
        ActiveServerWheel prev = ACTIVE_WHEELS.remove(uuid);
        if (prev != null) {
            broadcastToTracking(player, closedPayload(uuid));
        }
    }

    private static void broadcastToTracking(ServerPlayer sender, WheelSyncS2CPayload s2c) {
        //? if fabric {
        for (ServerPlayer viewer : PlayerLookup.tracking(sender)) {
            if (viewer == sender) continue;
            if (canSendTo(viewer)) {
                sendTo(viewer, s2c);
            }
        }
        //?} else {
        /*ServerLevel lvl = (ServerLevel) sender.level();
        for (ServerPlayer viewer : lvl.players()) {
            if (viewer == sender) continue;
            if (viewer.distanceToSqr(sender) <= 128.0 * 128.0 && canSendTo(viewer)) {
                sendTo(viewer, s2c);
            }
        }
        *///?}
    }

    private static void tickServerCleanup(MinecraftServer server) {
        if (ACTIVE_WHEELS.isEmpty()) return;
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<UUID, ActiveServerWheel>> it = ACTIVE_WHEELS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, ActiveServerWheel> entry = it.next();
            UUID uuid = entry.getKey();
            ActiveServerWheel active = entry.getValue();
            ServerPlayer player = server.getPlayerList().getPlayer(uuid);
            boolean invalid = player == null
                    || !player.isAlive()
                    || player.isRemoved()
                    || player.level() != active.level
                    || (now - active.updatedAtMillis) > 12_000L;
            if (invalid) {
                it.remove();
                WheelSyncS2CPayload close = closedPayload(uuid);
                for (ServerPlayer viewer : server.getPlayerList().getPlayers()) {
                    if (!viewer.getUUID().equals(uuid) && canSendTo(viewer)) {
                        sendTo(viewer, close);
                    }
                }
            }
        }
    }

    private static WheelSyncS2CPayload closedPayload(UUID uuid) {
        return new WheelSyncS2CPayload(uuid, false, 0, 0.0f, Collections.emptyList());
    }
}
