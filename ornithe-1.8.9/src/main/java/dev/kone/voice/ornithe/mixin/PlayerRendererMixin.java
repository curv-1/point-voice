package dev.kone.voice.ornithe.mixin;

import dev.kone.voice.ornithe.VoiceMod;
import net.minecraft.client.entity.living.player.ClientPlayerEntity;
import net.minecraft.client.render.entity.PlayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerRenderer.class)
public class PlayerRendererMixin {

    @Inject(method = "render(Lnet/minecraft/client/entity/living/player/ClientPlayerEntity;DDDFF)V", at = @At("TAIL"))
    private void pointvoice$note(ClientPlayerEntity player, double x, double y, double z, float yaw, float tickDelta,
            CallbackInfo ci) {
        VoiceMod.drawNote(player, x, y, z);
    }
}
