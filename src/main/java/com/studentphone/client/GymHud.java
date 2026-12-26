package com.studentphone.client;

import com.studentphone.StudentPhone;
import com.studentphone.network.Payloads;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import org.jetbrains.annotations.Nullable;

/** The running training visit, in the top left corner of the screen. */
@EventBusSubscriber(modid = StudentPhone.MODID, value = Dist.CLIENT)
final class GymHud {
    static Payloads.@Nullable GymStatus status;

    private GymHud() {}

    static String duration(long gameMinutes) {
        return String.format(Locale.ROOT, "%02d:%02d", gameMinutes / 60, gameMinutes % 60);
    }

    @SubscribeEvent
    static void render(RenderGuiEvent.Post event) {
        Payloads.GymStatus s = status;
        Minecraft mc = Minecraft.getInstance();
        if (s == null || mc.options.hideGui) return;
        GuiGraphics g = event.getGuiGraphics();
        Font font = mc.font;
        Component[] lines = {Component.literal(s.room()), Ui.tr("gym.time", duration(s.elapsed())),
                Ui.tr("gym.spent", Ui.points(s.spent())), Ui.tr("gym.balance", Ui.points(s.points()))};
        int w = 0;
        for (Component line : lines) w = Math.max(w, font.width(line));
        Ui.panel(g, 4, 4, w + 12, lines.length * 11 + 8, 0xD012182B);
        for (int i = 0; i < lines.length; i++)
            g.drawString(font, lines[i], 10, 9 + i * 11, i == 0 ? Ui.GOLD : i == 3 && s.points() < 5L * s.price() ? Ui.BAD : Ui.TEXT, false);
    }

    @SubscribeEvent
    static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        status = null;
    }
}
