package io.github.justcnds.cinematicwheel.network.compat;
import io.netty.channel.ChannelFuture;
import java.util.concurrent.TimeUnit;

/** No game state, no filtering, no network reply wait. Only the local original
 * Netty outbound pipeline write task's bounded completion on the server thread. */
public final class Nf2641OutboundCompletion {
    private Nf2641OutboundCompletion() {}
    public static void awaitOriginal(ChannelFuture future) {
        if (future.channel().eventLoop().inEventLoop()) {
            throw new IllegalStateException("Refused to block the Netty event loop");
        }
        try {
            if (!future.await(2,TimeUnit.SECONDS)) {
                throw new IllegalStateException("NeoForge 26.4.1 outbound PLAY pipeline configuration timed out");
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("NeoForge 26.4.1 outbound PLAY pipeline configuration interrupted",interrupted);
        }
        if (!future.isSuccess()) {
            throw new IllegalStateException("NeoForge 26.4.1 outbound PLAY pipeline configuration failed",future.cause());
        }
    }
}
