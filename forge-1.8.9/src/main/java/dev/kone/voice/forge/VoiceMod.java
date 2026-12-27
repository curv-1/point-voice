package dev.kone.voice.forge;

import dev.kone.voice.AudioDevices;
import dev.kone.voice.Codec;
import dev.kone.voice.OpusCodec;
import dev.kone.voice.Settings;
import dev.kone.voice.VoiceClient;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.client.C17PacketCustomPayload;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLEventChannel;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import org.lwjgl.input.Keyboard;

import java.io.File;
import java.util.Map;
import java.util.UUID;

/** Minecraft's side only: the channel, the keys, the menu and what is drawn about voice. */
@Mod(modid = "pointvoice", name = "Point Voice", version = "0.2.1", clientSideOnly = true,
        acceptedMinecraftVersions = "[1.8.9]", acceptableRemoteVersions = "*")
public class VoiceMod {

    private static final String CATEGORY = "key.categories.pointvoice";

    static VoiceMod instance;

    private final KeyBinding talkKey = new KeyBinding("key.pointvoice.talk", Keyboard.KEY_V, CATEGORY);
    private final KeyBinding whisperKey = new KeyBinding("key.pointvoice.whisper", Keyboard.KEY_NONE, CATEGORY);
    private final KeyBinding menuKey = new KeyBinding("key.pointvoice.menu", Keyboard.KEY_B, CATEGORY);
    private final KeyBinding muteKey = new KeyBinding("key.pointvoice.mute", Keyboard.KEY_M, CATEGORY);
    private final KeyBinding deafenKey = new KeyBinding("key.pointvoice.deafen", Keyboard.KEY_NONE, CATEGORY);

    Settings settings;
    VoiceClient client;
    AudioDevices devices;
    /** Ticks in a world since connecting; HELLO goes out once, a moment after joining. */
    private int ticks;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        instance = this;
        settings = new Settings(new File(Minecraft.getMinecraft().mcDataDir, "config/pointvoice.properties"));
        client = new VoiceClient(new VoiceClient.Transport() {
            public void send(byte[] data) {
                NetHandlerPlayClient connection = Minecraft.getMinecraft().getNetHandler();
                if (connection != null) {
                    // Straight to the connection, which may be used from the microphone's thread.
                    connection.getNetworkManager().sendPacket(new C17PacketCustomPayload(
                            VoiceClient.CHANNEL, new PacketBuffer(Unpooled.wrappedBuffer(data))));
                }
            }
        }, new Codec.Factory() {
            public Codec create() {
                return new OpusCodec();
            }
        }, settings);
        devices = new AudioDevices(client, settings);
        for (KeyBinding key : new KeyBinding[]{talkKey, whisperKey, menuKey, muteKey, deafenKey}) {
            ClientRegistry.registerKeyBinding(key);
        }
        FMLEventChannel channel = NetworkRegistry.INSTANCE.newEventDrivenChannel(VoiceClient.CHANNEL);
        channel.register(this);
        MinecraftForge.EVENT_BUS.register(this);
        FMLCommonHandler.instance().bus().register(this);
    }

    @SubscribeEvent
    public void onPacket(FMLNetworkEvent.ClientCustomPacketEvent event) {
        ByteBuf payload = event.packet.payload();
        byte[] data = new byte[payload.readableBytes()];
        payload.getBytes(payload.readerIndex(), data);
        client.receive(data);
    }

    @SubscribeEvent
    public void onDisconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
        client.leave();
        ticks = 0;
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft minecraft = Minecraft.getMinecraft();
        boolean online = minecraft.thePlayer != null && !minecraft.isSingleplayer();
        if (online && ticks <= 40 && ++ticks == 40) {
            client.join();
        }
        boolean playing = online && minecraft.currentScreen == null;
        devices.setKeys(playing && talkKey.isKeyDown(), playing && whisperKey.isKeyDown());
        while (menuKey.isPressed()) {
            minecraft.displayGuiScreen(new VoiceScreen(this));
        }
        while (muteKey.isPressed()) {
            settings.muted = !settings.muted;
            settings.save();
        }
        while (deafenKey.isPressed()) {
            settings.deafened = !settings.deafened;
            settings.save();
        }
    }

    static String playerName(UUID id) {
        NetHandlerPlayClient connection = Minecraft.getMinecraft().getNetHandler();
        NetworkPlayerInfo info = connection == null ? null : connection.getPlayerInfo(id);
        return info == null ? "?" : info.getGameProfile().getName();
    }

    @SubscribeEvent
    public void onOverlay(RenderGameOverlayEvent.Post event) {
        if (event.type != RenderGameOverlayEvent.ElementType.TEXT || !settings.hud || !client.isWelcomed()) {
            return;
        }
        int y = 4;
        if (settings.deafened) {
            y = line(y, I18n.format("pointvoice.hud.deafened"), 0xFF5555);
        } else if (settings.muted) {
            y = line(y, I18n.format("pointvoice.hud.muted"), 0xFF5555);
        } else if (devices.isTransmitting()) {
            y = line(y, I18n.format("pointvoice.hud.talking"), 0x55FF55);
        }
        if (devices.microphoneError() != null) {
            y = line(y, I18n.format("pointvoice.hud.nomic"), 0xFF5555);
        }
        if (!client.group().isEmpty()) {
            y = line(y, "[" + client.group() + "]", 0x55FFFF);
        }
        for (Map.Entry<UUID, Boolean> speaker : client.speaking().entrySet()) {
            String name = "\u266A " + playerName(speaker.getKey());
            y = line(y, speaker.getValue() ? name + " " + I18n.format("pointvoice.hud.whisper") : name, 0xFFFFFF);
        }
    }

    private static int line(int y, String text, int color) {
        Minecraft.getMinecraft().fontRendererObj.drawStringWithShadow(text, 4, y, color);
        return y + 10;
    }

    /** A note above the head of whoever is speaking, turned towards the camera like a name tag. */
    @SubscribeEvent
    public void onRenderPlayer(RenderPlayerEvent.Post event) {
        if (!settings.overheadIcons || !client.speaking().containsKey(event.entityPlayer.getUniqueID())) {
            return;
        }
        Minecraft minecraft = Minecraft.getMinecraft();
        RenderManager render = minecraft.getRenderManager();
        FontRenderer font = minecraft.fontRendererObj;
        GlStateManager.pushMatrix();
        GlStateManager.translate((float) event.x, (float) event.y + event.entityPlayer.height + 0.85F, (float) event.z);
        GlStateManager.rotate(-render.playerViewY, 0.0F, 1.0F, 0.0F);
        GlStateManager.rotate(render.playerViewX, 1.0F, 0.0F, 0.0F);
        GlStateManager.scale(-0.04F, -0.04F, 0.04F);
        GlStateManager.disableLighting();
        font.drawString("\u266A", -font.getStringWidth("\u266A") / 2, 0, 0x55FF55);
        GlStateManager.enableLighting();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.popMatrix();
    }
}
