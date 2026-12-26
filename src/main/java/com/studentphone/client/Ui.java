package com.studentphone.client;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Shared colours and drawing helpers. */
final class Ui {
    static final int BG = 0xFF12182B;
    static final int CARD = 0xFF1E2742;
    static final int LINE = 0xFF33406A;
    static final int TEXT = 0xFFF2F5FF;
    static final int MUTED = 0xFF9AA6C8;
    static final int ACCENT = 0xFF2F7BFF;
    static final int GOOD = 0xFF4CD787;
    static final int BAD = 0xFFFF6B6B;
    static final int GOLD = 0xFFFFC94A;
    static final int NEUTRAL = 0xFF3A466E;
    static final int DANGER = 0xFFC23B4B;

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd/MM HH:mm");

    private Ui() {}

    static Component tr(String key, Object... args) {
        return Component.translatable("studentphone." + key, args);
    }

    static String points(long value) {
        return String.format(Locale.GERMANY, "%,d", value);
    }

    static String time(long epochMillis) {
        return TIME.format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()));
    }

    /** Filled rectangle with its corner pixels cut off. */
    static void panel(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x + 1, y, x + w - 1, y + h, color);
        g.fill(x, y + 1, x + 1, y + h - 1, color);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }

    static void clipped(GuiGraphics g, Font font, String text, int x, int y, int width, int color) {
        if (font.width(text) > width) text = font.plainSubstrByWidth(text, width - font.width("...")) + "...";
        g.drawString(font, text, x, y, color, false);
    }

    static void centered(GuiGraphics g, Font font, Component text, int x, int y, int width, int color) {
        for (var line : font.split(text, width)) {
            g.drawString(font, line, x + (width - font.width(line)) / 2, y, color, false);
            y += font.lineHeight + 1;
        }
    }

    static int parse(String text) {
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    static FlatButton button(int x, int y, int w, int h, Component text, int color, Runnable action) {
        return new FlatButton(x, y, w, h, text, color, action);
    }

    static final class FlatButton extends Button {
        private final int color;

        private FlatButton(int x, int y, int w, int h, Component text, int color, Runnable action) {
            super(x, y, w, h, text, b -> action.run(), DEFAULT_NARRATION);
            this.color = color;
        }

        FlatButton enabled(boolean enabled) {
            active = enabled;
            return this;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            Font font = Minecraft.getInstance().font;
            panel(g, getX(), getY(), getWidth(), getHeight(), active ? color : CARD);
            if (active && isHoveredOrFocused()) panel(g, getX(), getY(), getWidth(), getHeight(), 0x30FFFFFF);
            String label = getMessage().getString();
            int w = Math.min(font.width(label), getWidth() - 4);
            clipped(g, font, label, getX() + (getWidth() - w) / 2, getY() + (getHeight() - 8) / 2, getWidth() - 4, active ? TEXT : MUTED);
        }
    }
}
