package dev.kone.voice.forge;

import dev.kone.voice.AudioDevices;
import dev.kone.voice.Settings;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.fml.client.config.GuiSlider;

import java.util.List;

/** The settings menu. */
class VoiceScreen extends GuiScreen {

    private static final int MIC = 0, SPEAKERS = 1, ACTIVATION = 2, NOISE = 3, TEST = 4, MUTE = 5, DEAFEN = 6,
            HUD = 7, ICONS = 8, PLAYERS = 9, GROUPS = 10, DONE = 11, GAIN = 12, VOLUME = 13, THRESHOLD = 14;

    private final VoiceMod mod;
    private final Settings settings;
    private List<String> microphones;
    private List<String> speakerDevices;
    private GuiSlider gain, volume, threshold;

    VoiceScreen(VoiceMod mod) {
        this.mod = mod;
        this.settings = mod.settings;
    }

    @Override
    public void initGui() {
        microphones = AudioDevices.devices(true);
        speakerDevices = AudioDevices.devices(false);
        buttonList.clear();
        int left = width / 2 - 155, right = width / 2 + 5;
        buttonList.add(new GuiButton(MIC, left, row(0), 310, 20, ""));
        buttonList.add(new GuiButton(SPEAKERS, left, row(1), 310, 20, ""));
        gain = slider(GAIN, left, row(2), "pointvoice.gain", 300, settings.micGain);
        volume = slider(VOLUME, right, row(2), "pointvoice.volume", 200, settings.volume);
        buttonList.add(new GuiButton(ACTIVATION, left, row(3), 150, 20, ""));
        threshold = slider(THRESHOLD, right, row(3), "pointvoice.threshold", 100, settings.threshold);
        int[] ids = {NOISE, TEST, MUTE, DEAFEN, HUD, ICONS, PLAYERS, GROUPS};
        for (int i = 0; i < ids.length; i++) {
            buttonList.add(new GuiButton(ids[i], i % 2 == 0 ? left : right, row(4 + i / 2), 150, 20, ""));
        }
        buttonList.add(new GuiButton(DONE, width / 2 - 75, row(8), 150, 20, I18n.format("gui.done")));
        label();
    }

    private int row(int index) {
        return Math.max(30, height / 2 - 105) + index * 22;
    }

    private GuiSlider slider(int id, int x, int y, String key, int max, float value) {
        GuiSlider slider = new GuiSlider(id, x, y, 150, 20, I18n.format(key) + ": ", "%", 0, max,
                Math.round(value * 100), false, true);
        buttonList.add(slider);
        return slider;
    }

    private void label() {
        for (Object each : buttonList) {
            GuiButton button = (GuiButton) each;
            switch (button.id) {
                case MIC:
                    button.displayString = device("pointvoice.microphone", settings.microphone);
                    break;
                case SPEAKERS:
                    button.displayString = device("pointvoice.speakers", settings.speakers);
                    break;
                case ACTIVATION:
                    button.displayString = I18n.format(settings.voiceActivation
                            ? "pointvoice.activation.voice" : "pointvoice.activation.key");
                    break;
                case NOISE:
                    button.displayString = toggle("pointvoice.noise", settings.noiseSuppression);
                    break;
                case TEST:
                    button.displayString = toggle("pointvoice.test", mod.client.isTesting());
                    break;
                case MUTE:
                    button.displayString = toggle("pointvoice.mute", settings.muted);
                    break;
                case DEAFEN:
                    button.displayString = toggle("pointvoice.deafen", settings.deafened);
                    break;
                case HUD:
                    button.displayString = toggle("pointvoice.hudToggle", settings.hud);
                    break;
                case ICONS:
                    button.displayString = toggle("pointvoice.icons", settings.overheadIcons);
                    break;
                case PLAYERS:
                    button.displayString = I18n.format("pointvoice.players");
                    break;
                case GROUPS:
                    button.displayString = I18n.format("pointvoice.groups");
                    break;
                default:
                    break;
            }
        }
    }

    private String device(String key, String name) {
        String shown = name.isEmpty() ? I18n.format("pointvoice.default") : name;
        return fontRendererObj.trimStringToWidth(I18n.format(key) + ": " + shown, 300);
    }

    private static String toggle(String key, boolean on) {
        return I18n.format(key) + ": " + I18n.format(on ? "options.on" : "options.off");
    }

    /** The default first, then each device in turn. */
    private static String next(List<String> names, String current) {
        int index = names.indexOf(current) + 1;
        return index < names.size() ? names.get(index) : "";
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        switch (button.id) {
            case MIC:
                settings.microphone = next(microphones, settings.microphone);
                break;
            case SPEAKERS:
                settings.speakers = next(speakerDevices, settings.speakers);
                break;
            case ACTIVATION:
                settings.voiceActivation = !settings.voiceActivation;
                break;
            case NOISE:
                settings.noiseSuppression = !settings.noiseSuppression;
                break;
            case TEST:
                mod.client.setTesting(!mod.client.isTesting());
                break;
            case MUTE:
                settings.muted = !settings.muted;
                break;
            case DEAFEN:
                settings.deafened = !settings.deafened;
                break;
            case HUD:
                settings.hud = !settings.hud;
                break;
            case ICONS:
                settings.overheadIcons = !settings.overheadIcons;
                break;
            case PLAYERS:
                mc.displayGuiScreen(new PlayersScreen(mod, this));
                return;
            case GROUPS:
                mc.displayGuiScreen(new GroupsScreen(mod, this));
                return;
            case DONE:
                mc.displayGuiScreen(null);
                return;
            default:
                return;
        }
        label();
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        settings.micGain = gain.getValueInt() / 100f;
        settings.volume = volume.getValueInt() / 100f;
        settings.threshold = threshold.getValueInt() / 100f;
        drawDefaultBackground();
        drawCenteredString(fontRendererObj, I18n.format("pointvoice.title"), width / 2, row(0) - 24, 0xFFFFFF);
        // The microphone's level, with the point where voice activation starts.
        int left = width / 2 - 155, top = row(0) - 10;
        drawRect(left, top, left + 310, top + 6, 0xFF606060);
        drawRect(left, top, left + (int) (310 * mod.devices.level()), top + 6, 0xFF55FF55);
        int mark = left + (int) (310 * settings.threshold);
        drawRect(mark, top - 2, mark + 1, top + 8, 0xFFFFFFFF);
        super.drawScreen(mouseX, mouseY, partialTicks);
        String error = mod.devices.microphoneError();
        if (error != null) {
            drawCenteredString(fontRendererObj, I18n.format("pointvoice.hud.nomic"), width / 2, row(9), 0xFF5555);
        }
    }

    @Override
    public void onGuiClosed() {
        mod.client.setTesting(false);
        settings.save();
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
