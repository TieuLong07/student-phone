package com.studentphone.client;

import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/** A centred panel with a line for the result of the last action. */
abstract class SchoolScreen extends Screen {
    private static final long FEEDBACK_MILLIS = 3500;

    protected final int panelWidth, panelHeight;
    protected int left, top;
    private @Nullable Component feedback;
    private boolean feedbackOk;
    private long feedbackUntil;

    protected SchoolScreen(Component title, int width, int height) {
        super(title);
        panelWidth = width;
        panelHeight = height;
    }

    @Override
    protected void init() {
        left = (width - panelWidth) / 2;
        top = (height - panelHeight) / 2;
    }

    void showFeedback(boolean ok, Component message) {
        feedback = message;
        feedbackOk = ok;
        feedbackUntil = Util.getMillis() + FEEDBACK_MILLIS;
    }

    protected void clearFeedback() { feedback = null; }

    /** Drawn above the given bottom edge, so long messages grow upwards. */
    protected void drawFeedback(GuiGraphics g, int x, int bottom, int w) {
        if (feedback == null || Util.getMillis() > feedbackUntil) return;
        int h = font.split(feedback, w - 6).size() * (font.lineHeight + 1) + 5;
        Ui.panel(g, x, bottom - h, w, h, feedbackOk ? 0xFF1F5C3D : 0xFF6B2430);
        Ui.centered(g, font, feedback, x + 3, bottom - h + 3, w - 6, Ui.TEXT);
    }

    protected EditBox field(int x, int y, int w, String value, Component label, int maxLength, boolean digitsOnly) {
        EditBox box = new EditBox(font, x, y, w, 16, label);
        box.setMaxLength(maxLength);
        if (digitsOnly) box.setFilter(s -> s.chars().allMatch(c -> c >= '0' && c <= '9'));
        box.setValue(value);
        return addRenderableWidget(box);
    }

    protected static void send(CustomPacketPayload payload) {
        PacketDistributor.sendToServer(payload);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        drawPanel(g, mouseX, mouseY);
    }

    /** Everything below the widgets. */
    protected abstract void drawPanel(GuiGraphics g, int mouseX, int mouseY);

    @Override
    public boolean isPauseScreen() { return false; }
}
