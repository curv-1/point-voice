package dev.kone.voice.ornithe;

import dev.kone.voice.AudioDevices;
import dev.kone.voice.Codec;
import dev.kone.voice.OpusCodec;
import dev.kone.voice.Settings;
import dev.kone.voice.VoiceClient;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.living.player.ClientPlayerEntity;
import net.minecraft.client.network.PlayerInfo;
import net.minecraft.client.network.handler.ClientPlayNetworkHandler;
import net.minecraft.client.options.KeyBinding;
import net.minecraft.client.render.TextRenderer;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.render.platform.GlStateManager;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.packet.c2s.play.CustomPayloadC2SPacket;
import net.ornithemc.osl.entrypoints.api.client.ClientModInitializer;
import net.ornithemc.osl.keybinds.api.KeybindEvents;
import net.ornithemc.osl.keybinds.api.KeybindRegistry;
import net.ornithemc.osl.lifecycle.api.client.MinecraftClientEvents;
import org.lwjgl.input.Keyboard;

import java.util.Map;
import java.util.UUID;

/** Minecraft's side only: the channel, the keys, the menu and what is drawn about voice. */
public class VoiceMod implements ClientModInitializer {

    private static final String CATEGORY = "key.categories.pointvoice";

    static Settings settings;
    static VoiceClient client;
    static AudioDevices devices;
    private static KeyBinding talkKey, whisperKey, menuKey, muteKey, deafenKey;
    /** The connection HELLO belongs to; a new one starts over. */
    private static ClientPlayNetworkHandler connection;
    private static int ticks;

    @Override
    public void initClient() {
        settings = new Settings(FabricLoader.getInstance().getConfigDir().resolve("pointvoice.properties").toFile());
        client = new VoiceClient(new VoiceClient.Transport() {
            public void send(byte[] data) {
                ClientPlayNetworkHandler handler = Minecraft.getInstance().getNetworkHandler();
                if (handler != null) {
                    // Straight to the connection, which may be used from the microphone's thread.
                    handler.sendPacket(new CustomPayloadC2SPacket(VoiceClient.CHANNEL,
                            new PacketByteBuf(Unpooled.wrappedBuffer(data))));
                }
            }
        }, new Codec.Factory() {
            public Codec create() {
                return new OpusCodec();
            }
        }, settings);
        devices = new AudioDevices(client, settings);
        KeybindEvents.REGISTER_KEYBINDS.register(() -> {
            talkKey = key("talk", Keyboard.KEY_V);
            whisperKey = key("whisper", Keyboard.KEY_NONE);
            menuKey = key("menu", Keyboard.KEY_B);
            muteKey = key("mute", Keyboard.KEY_M);
            deafenKey = key("deafen", Keyboard.KEY_NONE);
        });
        MinecraftClientEvents.TICK_END.register(VoiceMod::tick);
    }

    private static KeyBinding key(String name, int code) {
        return KeybindRegistry.register("key.pointvoice." + name, code, CATEGORY);
    }

    private static void tick(Minecraft minecraft) {
        ClientPlayNetworkHandler current = minecraft.getNetworkHandler();
        boolean online = minecraft.player != null && current != null && !minecraft.isIntegratedServerRunning();
        if (current != connection) {
            connection = current;
            client.leave();
            ticks = 0;
        }
        if (online && ticks <= 40 && ++ticks == 40) {
            client.join();
        }
        if (talkKey == null) {
            return;
        }
        boolean playing = online && minecraft.screen == null;
        devices.setKeys(playing && talkKey.isPressed(), playing && whisperKey.isPressed());
        while (menuKey.consumeClick()) {
            minecraft.openScreen(new VoiceScreen());
        }
        while (muteKey.consumeClick()) {
            settings.muted = !settings.muted;
            settings.save();
        }
        while (deafenKey.consumeClick()) {
            settings.deafened = !settings.deafened;
            settings.save();
        }
    }

    public static void payload(String channel, ByteBuf payload) {
        if (client != null && VoiceClient.CHANNEL.equals(channel)) {
            byte[] data = new byte[payload.readableBytes()];
            payload.getBytes(payload.readerIndex(), data);
            client.receive(data);
        }
    }

    static String playerName(UUID id) {
        ClientPlayNetworkHandler handler = Minecraft.getInstance().getNetworkHandler();
        PlayerInfo info = handler == null ? null : handler.getOnlinePlayer(id);
        return info == null ? "?" : info.getProfile().getName();
    }

    public static void drawHud() {
        if (client == null || !settings.hud || !client.isWelcomed()) {
            return;
        }
        int y = 4;
        if (settings.deafened) {
            y = line(y, I18n.translate("pointvoice.hud.deafened"), 0xFF5555);
        } else if (settings.muted) {
            y = line(y, I18n.translate("pointvoice.hud.muted"), 0xFF5555);
        } else if (devices.isTransmitting()) {
            y = line(y, I18n.translate("pointvoice.hud.talking"), 0x55FF55);
        }
        if (devices.microphoneError() != null) {
            y = line(y, I18n.translate("pointvoice.hud.nomic"), 0xFF5555);
        }
        if (!client.group().isEmpty()) {
            y = line(y, "[" + client.group() + "]", 0x55FFFF);
        }
        for (Map.Entry<UUID, Boolean> speaker : client.speaking().entrySet()) {
            String name = "\u266A " + playerName(speaker.getKey());
            y = line(y, speaker.getValue() ? name + " " + I18n.translate("pointvoice.hud.whisper") : name, 0xFFFFFF);
        }
        GlStateManager.color4f(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private static int line(int y, String text, int color) {
        Minecraft.getInstance().textRenderer.drawWithShadow(text, 4, y, color);
        return y + 10;
    }

    /** A note above the head of whoever is speaking, turned towards the camera like a name tag. */
    public static void drawNote(ClientPlayerEntity player, double x, double y, double z) {
        if (client == null || !settings.overheadIcons || player.isInvisible()
                || !client.speaking().containsKey(player.getUuid())) {
            return;
        }
        EntityRenderDispatcher camera = Minecraft.getInstance().getEntityRenderDispatcher();
        TextRenderer font = Minecraft.getInstance().textRenderer;
        GlStateManager.pushMatrix();
        GlStateManager.translatef((float) x, (float) y + player.height + 0.85F, (float) z);
        GlStateManager.rotatef(-camera.cameraYaw, 0.0F, 1.0F, 0.0F);
        GlStateManager.rotatef(camera.cameraPitch, 1.0F, 0.0F, 0.0F);
        GlStateManager.scalef(-0.04F, -0.04F, 0.04F);
        GlStateManager.disableLighting();
        font.draw("\u266A", -font.getWidth("\u266A") / 2, 0, 0x55FF55);
        GlStateManager.enableLighting();
        GlStateManager.color4f(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.popMatrix();
    }
}
