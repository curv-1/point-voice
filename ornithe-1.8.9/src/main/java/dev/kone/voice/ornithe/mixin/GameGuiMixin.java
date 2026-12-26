package dev.kone.voice.ornithe.mixin;

import dev.kone.voice.ornithe.VoiceMod;
import net.minecraft.client.gui.GameGui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameGui.class)
public class GameGuiMixin {

    @Inject(method = "render", at = @At("TAIL"))
    private void pointvoice$hud(float tickDelta, CallbackInfo ci) {
        VoiceMod.drawHud();
    }
}
