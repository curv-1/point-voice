package dev.kone.voice.forge;

import dev.kone.voice.VoiceClient;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;
import org.lwjgl.input.Keyboard;

import java.io.IOException;
import java.util.List;

/** Join or make a voice group. Clicking a group without a password joins it at once. */
class GroupsScreen extends GuiScreen {

    private static final int SHOWN = 5, JOIN = 100, LEAVE = 101, BACK = 102;

    private final VoiceMod mod;
    private final GuiScreen parent;
    private GuiTextField name, password;
    private List<VoiceClient.Group> groups;

    GroupsScreen(VoiceMod mod, GuiScreen parent) {
        this.mod = mod;
        this.parent = parent;
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        String typedName = name == null ? "" : name.getText();
        String typedPassword = password == null ? "" : password.getText();
        name = field(0, width / 2 - 155, typedName);
        password = field(1, width / 2 + 5, typedPassword);
        buttons();
    }

    private GuiTextField field(int id, int x, String text) {
        GuiTextField field = new GuiTextField(id, fontRendererObj, x, height / 2 - 70, 150, 18);
        field.setMaxStringLength(16);
        field.setText(text);
        return field;
    }

    private void buttons() {
        buttonList.clear();
        groups = mod.client.groups();
        int top = height / 2 - 46;
        buttonList.add(new GuiButton(JOIN, width / 2 - 155, top, 150, 20, I18n.format("pointvoice.join")));
        buttonList.add(new GuiButton(LEAVE, width / 2 + 5, top, 150, 20, I18n.format("pointvoice.leave")));
        for (int i = 0; i < Math.min(SHOWN, groups.size()); i++) {
            VoiceClient.Group group = groups.get(i);
            buttonList.add(new GuiButton(i, width / 2 - 100, top + 26 + i * 22, 200, 20, group.name
                    + " (" + group.members + ")" + (group.locked ? " " + I18n.format("pointvoice.locked") : "")));
        }
        buttonList.add(new GuiButton(BACK, width / 2 - 75, top + 26 + SHOWN * 22 + 4, 150, 20, I18n.format("gui.back")));
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button.id == BACK) {
            mc.displayGuiScreen(parent);
        } else if (button.id == LEAVE) {
            mod.client.leaveGroup();
        } else if (button.id == JOIN) {
            mod.client.joinGroup(name.getText(), password.getText());
        } else if (button.id < groups.size()) {
            VoiceClient.Group group = groups.get(button.id);
            name.setText(group.name);
            if (group.locked) {
                name.setFocused(false);
                password.setFocused(true);
            } else {
                mod.client.joinGroup(group.name, "");
            }
        }
    }

    @Override
    public void updateScreen() {
        name.updateCursorCounter();
        password.updateCursorCounter();
        if (groups != mod.client.groups()) {
            buttons();
        }
    }

    @Override
    protected void keyTyped(char typed, int code) throws IOException {
        if (name.textboxKeyTyped(typed, code) || password.textboxKeyTyped(typed, code)) {
            return;
        }
        super.keyTyped(typed, code);
    }

    @Override
    protected void mouseClicked(int x, int y, int button) throws IOException {
        name.mouseClicked(x, y, button);
        password.mouseClicked(x, y, button);
        super.mouseClicked(x, y, button);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        drawCenteredString(fontRendererObj, I18n.format("pointvoice.groups"), width / 2, height / 2 - 100, 0xFFFFFF);
        drawString(fontRendererObj, I18n.format("pointvoice.groupName"), width / 2 - 155, height / 2 - 82, 0xAAAAAA);
        drawString(fontRendererObj, I18n.format("pointvoice.password"), width / 2 + 5, height / 2 - 82, 0xAAAAAA);
        name.drawTextBox();
        password.drawTextBox();
        String status = !mod.client.isWelcomed() ? I18n.format("pointvoice.noserver")
                : mod.client.notice() != 0 ? I18n.format("pointvoice.notice." + mod.client.notice())
                : mod.client.group().isEmpty() ? "" : I18n.format("pointvoice.current", mod.client.group());
        drawCenteredString(fontRendererObj, status, width / 2, height / 2 + 100,
                mod.client.notice() != 0 ? 0xFF5555 : 0x55FFFF);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
