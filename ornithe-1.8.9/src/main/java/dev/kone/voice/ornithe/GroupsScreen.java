package dev.kone.voice.ornithe;

import dev.kone.voice.VoiceClient;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.resource.language.I18n;
import org.lwjgl.input.Keyboard;

import java.util.List;

/** Join or make a voice group. Clicking a group without a password joins it at once. */
class GroupsScreen extends Screen {

    private static final int SHOWN = 5, JOIN = 100, LEAVE = 101, BACK = 102;

    private final Screen parent;
    private TextFieldWidget name, password;
    private List<VoiceClient.Group> groups;

    GroupsScreen(Screen parent) {
        this.parent = parent;
    }

    @Override
    public void init() {
        Keyboard.enableRepeatEvents(true);
        String typedName = name == null ? "" : name.getText();
        String typedPassword = password == null ? "" : password.getText();
        name = field(0, width / 2 - 155, typedName);
        password = field(1, width / 2 + 5, typedPassword);
        buttons();
    }

    private TextFieldWidget field(int id, int x, String text) {
        TextFieldWidget field = new TextFieldWidget(id, textRenderer, x, height / 2 - 70, 150, 18);
        field.setMaxLength(16);
        field.setText(text);
        return field;
    }

    private void buttons() {
        buttons.clear();
        groups = VoiceMod.client.groups();
        int top = height / 2 - 46;
        buttons.add(new ButtonWidget(JOIN, width / 2 - 155, top, 150, 20, I18n.translate("pointvoice.join")));
        buttons.add(new ButtonWidget(LEAVE, width / 2 + 5, top, 150, 20, I18n.translate("pointvoice.leave")));
        for (int i = 0; i < Math.min(SHOWN, groups.size()); i++) {
            VoiceClient.Group group = groups.get(i);
            buttons.add(new ButtonWidget(i, width / 2 - 100, top + 26 + i * 22, 200, 20, group.name
                    + " (" + group.members + ")" + (group.locked ? " " + I18n.translate("pointvoice.locked") : "")));
        }
        buttons.add(new ButtonWidget(BACK, width / 2 - 75, top + 26 + SHOWN * 22 + 4, 150, 20, I18n.translate("gui.back")));
    }

    @Override
    protected void buttonClicked(ButtonWidget button) {
        if (button.id == BACK) {
            minecraft.openScreen(parent);
        } else if (button.id == LEAVE) {
            VoiceMod.client.leaveGroup();
        } else if (button.id == JOIN) {
            VoiceMod.client.joinGroup(name.getText(), password.getText());
        } else if (button.id < groups.size()) {
            VoiceClient.Group group = groups.get(button.id);
            name.setText(group.name);
            if (group.locked) {
                name.setFocused(false);
                password.setFocused(true);
            } else {
                VoiceMod.client.joinGroup(group.name, "");
            }
        }
    }

    @Override
    public void tick() {
        name.tick();
        password.tick();
        if (groups != VoiceMod.client.groups()) {
            buttons();
        }
    }

    @Override
    protected void keyPressed(char typed, int code) {
        if (name.keyPressed(typed, code) || password.keyPressed(typed, code)) {
            return;
        }
        super.keyPressed(typed, code);
    }

    @Override
    protected void mouseClicked(int x, int y, int button) {
        name.mouseClicked(x, y, button);
        password.mouseClicked(x, y, button);
        super.mouseClicked(x, y, button);
    }

    @Override
    public void render(int mouseX, int mouseY, float tickDelta) {
        renderBackground();
        drawCenteredString(textRenderer, I18n.translate("pointvoice.groups"), width / 2, height / 2 - 100, 0xFFFFFF);
        drawString(textRenderer, I18n.translate("pointvoice.groupName"), width / 2 - 155, height / 2 - 82, 0xAAAAAA);
        drawString(textRenderer, I18n.translate("pointvoice.password"), width / 2 + 5, height / 2 - 82, 0xAAAAAA);
        name.render();
        password.render();
        String status = !VoiceMod.client.isWelcomed() ? I18n.translate("pointvoice.noserver")
                : VoiceMod.client.notice() != 0 ? I18n.translate("pointvoice.notice." + VoiceMod.client.notice())
                : VoiceMod.client.group().isEmpty() ? "" : I18n.translate("pointvoice.current", VoiceMod.client.group());
        drawCenteredString(textRenderer, status, width / 2, height / 2 + 100,
                VoiceMod.client.notice() != 0 ? 0xFF5555 : 0x55FFFF);
        super.render(mouseX, mouseY, tickDelta);
    }

    @Override
    public void removed() {
        Keyboard.enableRepeatEvents(false);
    }

    @Override
    public boolean shouldPauseGame() {
        return false;
    }
}
