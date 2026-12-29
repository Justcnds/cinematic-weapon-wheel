package io.github.justcnds.cinematicwheel.mixin.compat;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.justcnds.cinematicwheel.network.compat.Nf2641OutboundCompletion;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFuture;
import io.netty.channel.socket.SocketChannel;
import net.minecraft.SharedConstants;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.ProtocolInfo;
import net.minecraft.network.protocol.PacketFlow;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForgeVersion;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.network.registration.ChannelAttributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Temporary exact-version interoperability fence for NeoForge issue #3879.
 * The 26.4.1 server's original outbound task configures the encoder and
 * injects NeoForge filters on the Netty event loop. In 26.4.1.7-beta the
 * server thread discards that task's future, then may reinitialize the same
 * filters concurrently. Wait for the original task only on the narrowly
 * affected dedicated-server vanilla connection transition. No filter change.
 */
@Mixin(Connection.class)
public abstract class Nf2641OutboundProtocolFenceMixin {
    @WrapOperation(method="setupOutboundProtocol(Lnet/minecraft/network/ProtocolInfo;)V",
            at=@At(value="INVOKE",target="Lio/netty/channel/Channel;writeAndFlush(Ljava/lang/Object;)Lio/netty/channel/ChannelFuture;",remap=false),
            require=1)
    private ChannelFuture cw$completeOtherPlayOutbound(Channel channel, Object task,
            Operation<ChannelFuture> original, @Local(argsOnly=true) ProtocolInfo<?> protocol) {
        ChannelFuture future=original.call(channel,task);
        if (FMLEnvironment.getDist()==Dist.DEDICATED_SERVER
                && "26.4.1".equals(SharedConstants.getCurrentVersion().name())
                && "26.4.1.7-beta".equals(NeoForgeVersion.getVersion())
                && channel instanceof SocketChannel
                && protocol.flow()==PacketFlow.CLIENTBOUND
                && protocol.id()==ConnectionProtocol.PLAY
                && ChannelAttributes.getConnectionType((Connection)(Object)this)==ConnectionType.OTHER
                && !channel.eventLoop().inEventLoop()) {
            Nf2641OutboundCompletion.awaitOriginal(future);
        }
        return future;
    }
}
