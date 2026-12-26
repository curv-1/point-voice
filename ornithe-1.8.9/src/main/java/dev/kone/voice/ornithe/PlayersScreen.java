package dev.kone.voice.ornithe;

import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.network.PlayerInfo;
import net.minecraft.client.resource.language.I18n;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** A volume slider for each other player on the server; 0 mutes them. */
class PlayersScreen extends Screen {

    private static final int PER_PAGE = 6, PREVIOUS = 100, NEXT = 101, BACK = 102;

    private final Screen parent;
    private final List<UUID> shown = new ArrayList<UUID>();
    private final List<Slider> sliders = new ArrayList<Slider>();
    private int page;

    PlayersScreen(Screen parent) {
        this.parent = parent;
    }

    @Override
    public void init() {
        buttons.clear();
        shown.clear();
        sliders.clear();
        List<UUID> others = new ArrayList<UUID>();
        for (Object each : minecraft.getNetworkHandler().getOnlinePlayers()) {
            UUID id = ((PlayerInfo) each).getProfile().getId();
            if (!id.equals(minecraft.player.getUuid())) {
                others.add(id);
            }
        }
        page = Math.max(0, Math.min(page, (others.size() - 1) / PER_PAGE));
        int top = height / 2 - 80;
        for (int i = page * PER_PAGE; i < Math.min(others.size(), (page + 1) * PER_PAGE); i++) {
            UUID id = others.get(i);
            Slider slider = new Slider(sliders.size(), width / 2 - 100, top + sliders.size() * 22, 200,
                    VoiceMod.playerName(id), 200, VoiceMod.settings.volumeOf(id));
            shown.add(id);
            sliders.add(slider);
            buttons.add(slider);
        }
        int bottom = top + PER_PAGE * 22 + 4;
        buttons.add(new ButtonWidget(PREVIOUS, width / 2 - 100, bottom, 40, 20, "<"));
        buttons.add(new ButtonWidget(BACK, width / 2 - 55, bottom, 110, 20, I18n.translate("gui.back")));
        buttons.add(new ButtonWidget(NEXT, width / 2 + 60, bottom, 40, 20, ">"));
    }

    private void apply() {
        for (int i = 0; i < sliders.size(); i++) {
            VoiceMod.settings.setVolume(shown.get(i), sliders.get(i).fraction());
        }
    }

    @Override
    protected void buttonClicked(ButtonWidget button) {
        if (button.id == BACK) {
            minecraft.openScreen(parent);
        } else if (button.id == PREVIOUS || button.id == NEXT) {
            apply();
            page += button.id == NEXT ? 1 : -1;
            init();
        }
    }

    @Override
    public void render(int mouseX, int mouseY, float tickDelta) {
        apply();
        renderBackground();
        drawCenteredString(textRenderer, I18n.translate("pointvoice.players"), width / 2, height / 2 - 100, 0xFFFFFF);
        if (sliders.isEmpty()) {
            drawCenteredString(textRenderer, I18n.translate("pointvoice.noplayers"), width / 2, height / 2 - 40, 0xAAAAAA);
        }
        super.render(mouseX, mouseY, tickDelta);
    }

    @Override
    public void removed() {
        VoiceMod.settings.save();
    }

    @Override
    public boolean shouldPauseGame() {
        return false;
    }
}
