package dev.kone.voice.forge;

import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.network.FMLEventChannel;
import cpw.mods.fml.common.network.FMLNetworkEvent;
import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.relauncher.Side;
import dev.kone.voice.AudioDevices;
import dev.kone.voice.Codec;
import dev.kone.voice.OpusCodec;
import dev.kone.voice.Settings;
import dev.kone.voice.VoiceClient;
import io.netty.buffer.ByteBuf;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.play.client.C17PacketCustomPayload;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.MinecraftForge;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

import java.io.File;
import java.util.Map;
import java.util.UUID;

/** Minecraft's side only: the channel, the keys, the menu and what is drawn about voice. */
@Mod(modid = "pointvoice", name = "Point Voice", version = "0.2.1", acceptedMinecraftVersions = "[1.7.10]",
        acceptableRemoteVersions = "*")
public class VoiceMod {

    private static final String CATEGORY = "key.categories.pointvoice";

    private KeyBinding talkKey, whisperKey, menuKey, muteKey, deafenKey;

    Settings settings;
    VoiceClient client;
    AudioDevices devices;
    /** Ticks in a world since connecting; HELLO goes out once, a moment after joining. */
    private int ticks;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        if (event.getSide() != Side.CLIENT) {
            return;
        }
        settings = new Settings(new File(Minecraft.getMinecraft().mcDataDir, "config/pointvoice.properties"));
        client = new VoiceClient(new VoiceClient.Transport() {
            public void send(byte[] data) {
                NetHandlerPlayClient connection = Minecraft.getMinecraft().getNetHandler();
                if (connection != null) {
                    connection.addToSendQueue(new C17PacketCustomPayload(VoiceClient.CHANNEL, data));
                }
            }
        }, new Codec.Factory() {
            public Codec create() {
                return new OpusCodec();
            }
        }, settings);
        devices = new AudioDevices(client, settings);
        talkKey = key("talk", Keyboard.KEY_V);
        whisperKey = key("whisper", Keyboard.KEY_NONE);
        menuKey = key("menu", Keyboard.KEY_B);
        muteKey = key("mute", Keyboard.KEY_M);
        deafenKey = key("deafen", Keyboard.KEY_NONE);
        FMLEventChannel channel = NetworkRegistry.INSTANCE.newEventDrivenChannel(VoiceClient.CHANNEL);
        channel.register(this);
        MinecraftForge.EVENT_BUS.register(this);
        FMLCommonHandler.instance().bus().register(this);
    }

    private static KeyBinding key(String name, int code) {
        KeyBinding key = new KeyBinding("key.pointvoice." + name, code, CATEGORY);
        ClientRegistry.registerKeyBinding(key);
        return key;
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
        devices.setKeys(playing && talkKey.getIsKeyPressed(), playing && whisperKey.getIsKeyPressed());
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

    String playerName(UUID id) {
        String name = client.players().get(id);
        return name == null ? "?" : name;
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
        Minecraft.getMinecraft().fontRenderer.drawStringWithShadow(text, 4, y, color);
        return y + 10;
    }

    /** A note above the head of whoever is speaking, turned towards the camera like a name tag. */
    @SubscribeEvent
    public void onRenderWorld(RenderWorldLastEvent event) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (!settings.overheadIcons || minecraft.theWorld == null) {
            return;
        }
        Map<UUID, Boolean> speaking = client.speaking();
        if (speaking.isEmpty()) {
            return;
        }
        RenderManager render = RenderManager.instance;
        FontRenderer font = minecraft.fontRenderer;
        float partial = event.partialTicks;
        for (Object each : minecraft.theWorld.playerEntities) {
            EntityPlayer player = (EntityPlayer) each;
            if (player == minecraft.thePlayer || player.isInvisible() || !speaking.containsKey(player.getUniqueID())) {
                continue;
            }
            double x = player.lastTickPosX + (player.posX - player.lastTickPosX) * partial - RenderManager.renderPosX;
            double y = player.lastTickPosY + (player.posY - player.lastTickPosY) * partial - RenderManager.renderPosY;
            double z = player.lastTickPosZ + (player.posZ - player.lastTickPosZ) * partial - RenderManager.renderPosZ;
            GL11.glPushMatrix();
            // Another player's position is their eyes' or feet's depending on the entity; go by the box.
            GL11.glTranslated(x, y - player.yOffset + player.height + 0.85, z);
            GL11.glRotatef(-render.playerViewY, 0.0F, 1.0F, 0.0F);
            GL11.glRotatef(render.playerViewX, 1.0F, 0.0F, 0.0F);
            GL11.glScalef(-0.04F, -0.04F, 0.04F);
            GL11.glDisable(GL11.GL_LIGHTING);
            font.drawString("\u266A", -font.getStringWidth("\u266A") / 2, 0, 0x55FF55);
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            GL11.glPopMatrix();
        }
    }
}
