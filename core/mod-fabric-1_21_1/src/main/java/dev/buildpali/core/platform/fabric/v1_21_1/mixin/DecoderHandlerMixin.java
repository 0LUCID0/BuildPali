package dev.buildpali.core.platform.fabric.v1_21_1.mixin;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.handler.DecoderHandler;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

@Mixin(value = DecoderHandler.class, priority = 10000)
public class DecoderHandlerMixin {
    private static final Logger LOGGER = LogManager.getLogger("buildpali-decoder-handler-mixin");
    private static final Set<String> WARNED_PACKET_TYPES = ConcurrentHashMap.newKeySet();

    @Inject(
        method = "decode",
        at = @At(
            value = "NEW",
            target = "java/io/IOException",
            remap = false
        ),
        cancellable = true,
        locals = LocalCapture.CAPTURE_FAILSOFT,
        require = 0,
        remap = false
    )
    private void onThrowIOException(
        ChannelHandlerContext ctx, ByteBuf in, List<Object> out, CallbackInfo ci
    ) {
        try {
            if (in != null) {
                int extraBytes = in.readableBytes();
                if (WARNED_PACKET_TYPES.add("GenericPacket") && extraBytes > 0) {
                    LOGGER.warn("DecoderHandler detected {} extra bytes; suppressing disconnect.", extraBytes);
                }
            }
        } catch (Throwable ignored) {}
    }
}
