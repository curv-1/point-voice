package dev.kone.voice.forge;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.fml.client.config.GuiSlider;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** A volume slider for each other player on the server; 0 mutes them. */
class PlayersScreen extends GuiScreen {

    private static final int PER_PAGE = 6, PREVIOUS = 100, NEXT = 101, BACK = 102;

    private final VoiceMod mod;
    private final GuiScreen parent;
    private final List<UUID> shown = new ArrayList<UUID>();
    private final List<GuiSlider> sliders = new ArrayList<GuiSlider>();
    private int page;

    PlayersScreen(VoiceMod mod, GuiScreen parent) {
        this.mod = mod;
        this.parent = parent;
    }

    @Override
    public void initGui() {
        buttonList.clear();
        shown.clear();
        sliders.clear();
        List<UUID> others = new ArrayList<UUID>();
        for (Object each : mc.getNetHandler().getPlayerInfoMap()) {
            UUID id = ((NetworkPlayerInfo) each).getGameProfile().getId();
            if (!id.equals(mc.thePlayer.getUniqueID())) {
                others.add(id);
            }
        }
        page = Math.max(0, Math.min(page, (others.size() - 1) / PER_PAGE));
        int top = height / 2 - 80;
        for (int i = page * PER_PAGE; i < Math.min(others.size(), (page + 1) * PER_PAGE); i++) {
            UUID id = others.get(i);
            GuiSlider slider = new GuiSlider(sliders.size(), width / 2 - 100, top + sliders.size() * 22, 200, 20,
                    VoiceMod.playerName(id) + ": ", "%", 0, 200,
                    Math.round(mod.settings.volumeOf(id) * 100), false, true);
            shown.add(id);
            sliders.add(slider);
            buttonList.add(slider);
        }
        int bottom = top + PER_PAGE * 22 + 4;
        buttonList.add(new GuiButton(PREVIOUS, width / 2 - 100, bottom, 40, 20, "<"));
        buttonList.add(new GuiButton(BACK, width / 2 - 55, bottom, 110, 20, I18n.format("gui.back")));
        buttonList.add(new GuiButton(NEXT, width / 2 + 60, bottom, 40, 20, ">"));
    }

    private void apply() {
        for (int i = 0; i < sliders.size(); i++) {
            mod.settings.setVolume(shown.get(i), sliders.get(i).getValueInt() / 100f);
        }
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button.id == BACK) {
            mc.displayGuiScreen(parent);
        } else if (button.id == PREVIOUS || button.id == NEXT) {
            apply();
            page += button.id == NEXT ? 1 : -1;
            initGui();
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        apply();
        drawDefaultBackground();
        drawCenteredString(fontRendererObj, I18n.format("pointvoice.players"), width / 2, height / 2 - 100, 0xFFFFFF);
        if (sliders.isEmpty()) {
            drawCenteredString(fontRendererObj, I18n.format("pointvoice.noplayers"), width / 2, height / 2 - 40, 0xAAAAAA);
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    public void onGuiClosed() {
        mod.settings.save();
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
