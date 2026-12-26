package dev.kone.voice.ornithe;

import dev.kone.voice.AudioDevices;
import dev.kone.voice.Settings;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.resource.language.I18n;

import java.util.List;

/** The settings menu. */
class VoiceScreen extends Screen {

    private static final int MIC = 0, SPEAKERS = 1, ACTIVATION = 2, NOISE = 3, TEST = 4, MUTE = 5, DEAFEN = 6,
            HUD = 7, ICONS = 8, PLAYERS = 9, GROUPS = 10, DONE = 11, GAIN = 12, VOLUME = 13, THRESHOLD = 14;

    private final Settings settings;
    private List<String> microphones;
    private List<String> speakerDevices;
    private Slider gain, volume, threshold;

    VoiceScreen() {
        this.settings = VoiceMod.settings;
    }

    @Override
    public void init() {
        microphones = AudioDevices.devices(true);
        speakerDevices = AudioDevices.devices(false);
        buttons.clear();
        int left = width / 2 - 155, right = width / 2 + 5;
        buttons.add(new ButtonWidget(MIC, left, row(0), 310, 20, ""));
        buttons.add(new ButtonWidget(SPEAKERS, left, row(1), 310, 20, ""));
        gain = slider(GAIN, left, row(2), "pointvoice.gain", 300, settings.micGain);
        volume = slider(VOLUME, right, row(2), "pointvoice.volume", 200, settings.volume);
        buttons.add(new ButtonWidget(ACTIVATION, left, row(3), 150, 20, ""));
        threshold = slider(THRESHOLD, right, row(3), "pointvoice.threshold", 100, settings.threshold);
        int[] ids = {NOISE, TEST, MUTE, DEAFEN, HUD, ICONS, PLAYERS, GROUPS};
        for (int i = 0; i < ids.length; i++) {
            buttons.add(new ButtonWidget(ids[i], i % 2 == 0 ? left : right, row(4 + i / 2), 150, 20, ""));
        }
        buttons.add(new ButtonWidget(DONE, width / 2 - 75, row(8), 150, 20, I18n.translate("gui.done")));
        label();
    }

    private int row(int index) {
        return Math.max(30, height / 2 - 105) + index * 22;
    }

    private Slider slider(int id, int x, int y, String key, int max, float value) {
        Slider slider = new Slider(id, x, y, 150, I18n.translate(key), max, value);
        buttons.add(slider);
        return slider;
    }

    private void label() {
        for (Object each : buttons) {
            ButtonWidget button = (ButtonWidget) each;
            switch (button.id) {
                case MIC:
                    button.message = device("pointvoice.microphone", settings.microphone);
                    break;
                case SPEAKERS:
                    button.message = device("pointvoice.speakers", settings.speakers);
                    break;
                case ACTIVATION:
                    button.message = I18n.translate(settings.voiceActivation
                            ? "pointvoice.activation.voice" : "pointvoice.activation.key");
                    break;
                case NOISE:
                    button.message = toggle("pointvoice.noise", settings.noiseSuppression);
                    break;
                case TEST:
                    button.message = toggle("pointvoice.test", VoiceMod.client.isTesting());
                    break;
                case MUTE:
                    button.message = toggle("pointvoice.mute", settings.muted);
                    break;
                case DEAFEN:
                    button.message = toggle("pointvoice.deafen", settings.deafened);
                    break;
                case HUD:
                    button.message = toggle("pointvoice.hudToggle", settings.hud);
                    break;
                case ICONS:
                    button.message = toggle("pointvoice.icons", settings.overheadIcons);
                    break;
                case PLAYERS:
                    button.message = I18n.translate("pointvoice.players");
                    break;
                case GROUPS:
                    button.message = I18n.translate("pointvoice.groups");
                    break;
                default:
                    break;
            }
        }
    }

    private String device(String key, String name) {
        String shown = name.isEmpty() ? I18n.translate("pointvoice.default") : name;
        return textRenderer.trim(I18n.translate(key) + ": " + shown, 300);
    }

    private static String toggle(String key, boolean on) {
        return I18n.translate(key) + ": " + I18n.translate(on ? "options.on" : "options.off");
    }

    /** The default first, then each device in turn. */
    private static String next(List<String> names, String current) {
        int index = names.indexOf(current) + 1;
        return index < names.size() ? names.get(index) : "";
    }

    @Override
    protected void buttonClicked(ButtonWidget button) {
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
                VoiceMod.client.setTesting(!VoiceMod.client.isTesting());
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
                minecraft.openScreen(new PlayersScreen(this));
                return;
            case GROUPS:
                minecraft.openScreen(new GroupsScreen(this));
                return;
            case DONE:
                minecraft.openScreen(null);
                return;
            default:
                return;
        }
        label();
    }

    @Override
    public void render(int mouseX, int mouseY, float tickDelta) {
        settings.micGain = gain.fraction();
        settings.volume = volume.fraction();
        settings.threshold = threshold.fraction();
        renderBackground();
        drawCenteredString(textRenderer, I18n.translate("pointvoice.title"), width / 2, row(0) - 24, 0xFFFFFF);
        // The microphone's level, with the point where voice activation starts.
        int left = width / 2 - 155, top = row(0) - 10;
        fill(left, top, left + 310, top + 6, 0xFF606060);
        fill(left, top, left + (int) (310 * VoiceMod.devices.level()), top + 6, 0xFF55FF55);
        int mark = left + (int) (310 * settings.threshold);
        fill(mark, top - 2, mark + 1, top + 8, 0xFFFFFFFF);
        super.render(mouseX, mouseY, tickDelta);
        String error = VoiceMod.devices.microphoneError();
        if (error != null) {
            drawCenteredString(textRenderer, I18n.translate("pointvoice.hud.nomic"), width / 2, row(9), 0xFF5555);
        }
    }

    @Override
    public void removed() {
        VoiceMod.client.setTesting(false);
        settings.save();
    }

    @Override
    public boolean shouldPauseGame() {
        return false;
    }
}
