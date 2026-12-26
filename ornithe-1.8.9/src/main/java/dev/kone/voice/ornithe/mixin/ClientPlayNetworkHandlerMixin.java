package dev.kone.voice.ornithe.mixin;

import dev.kone.voice.ornithe.VoiceMod;
import net.minecraft.client.network.handler.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.CustomPayloadS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayNetworkHandler.class)
public class ClientPlayNetworkHandlerMixin {

    // After the hop to the client thread, so each packet is seen once.
    @Inject(method = "handleCustomPayload", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/PacketUtils;ensureOnSameThread(Lnet/minecraft/network/packet/Packet;Lnet/minecraft/network/handler/PacketHandler;Lnet/minecraft/util/BlockableEventLoop;)V",
            shift = At.Shift.AFTER))
    private void pointvoice$payload(CustomPayloadS2CPacket packet, CallbackInfo ci) {
        VoiceMod.payload(packet.getChannel(), packet.getData());
    }
}
