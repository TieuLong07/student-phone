package com.studentphone.client;

import com.studentphone.Registration;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

final class PhoneToast implements Toast {
    private static final int WIDTH = 190;
    private static final long MILLIS = 4000;

    private final List<FormattedCharSequence> lines;
    private final ItemStack icon = new ItemStack(Registration.PHONE.get());

    PhoneToast(Font font, Component message) {
        lines = font.split(message, WIDTH - 32);
    }

    @Override
    public int width() { return WIDTH; }

    @Override
    public int height() { return Math.max(32, lines.size() * 10 + 20); }

    @Override
    public Visibility render(GuiGraphics g, ToastComponent toasts, long shownFor) {
        Font font = toasts.getMinecraft().font;
        Ui.panel(g, 0, 0, width(), height(), Ui.LINE);
        Ui.panel(g, 1, 1, width() - 2, height() - 2, Ui.BG);
        g.renderFakeItem(icon, 6, (height() - 16) / 2);
        g.drawString(font, Ui.tr("toast.title"), 27, 5, Ui.ACCENT, false);
        for (int i = 0; i < lines.size(); i++) g.drawString(font, lines.get(i), 27, 16 + i * 10, Ui.TEXT, false);
        return shownFor >= MILLIS * toasts.getNotificationDisplayTimeMultiplier() ? Visibility.HIDE : Visibility.SHOW;
    }
}
