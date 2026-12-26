package dev.kone.voice.ornithe;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.widget.ButtonWidget;

/** A draggable percentage. */
class Slider extends ButtonWidget {

    private final String prefix;
    private final int max;
    private int value;
    private boolean dragging;

    Slider(int id, int x, int y, int width, String prefix, int max, float fraction) {
        super(id, x, y, width, 20, "");
        this.prefix = prefix;
        this.max = max;
        set(Math.round(fraction * 100));
    }

    /** 1.0 for 100%. */
    float fraction() {
        return value / 100f;
    }

    private void set(int percent) {
        value = Math.max(0, Math.min(max, percent));
        message = prefix + ": " + value + "%";
    }

    private void drag(int mouseX) {
        set(Math.round((mouseX - (x + 4)) * max / (float) (width - 8)));
    }

    @Override
    protected int getYImage(boolean hovered) {
        return 0; // the dark, disabled look as the track
    }

    @Override
    protected void renderBackground(Minecraft minecraft, int mouseX, int mouseY) {
        if (!visible) {
            return;
        }
        if (dragging) {
            drag(mouseX);
        }
        int knob = x + (int) (value / (float) max * (width - 8));
        fill(knob, y, knob + 8, y + 20, 0xC0C0C0C0);
    }

    @Override
    public boolean mouseClicked(Minecraft minecraft, int mouseX, int mouseY) {
        if (!super.mouseClicked(minecraft, mouseX, mouseY)) {
            return false;
        }
        drag(mouseX);
        dragging = true;
        return true;
    }

    @Override
    public void mouseReleased(int mouseX, int mouseY) {
        dragging = false;
    }
}
