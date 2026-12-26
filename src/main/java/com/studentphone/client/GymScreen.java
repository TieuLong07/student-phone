package com.studentphone.client;

import com.studentphone.network.Payloads;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** The price board at a training room door. */
final class GymScreen extends SchoolScreen {
    private static final int W = 220, H = 156;
    private final Payloads.GymOffer offer;

    GymScreen(Payloads.GymOffer offer) {
        super(Component.literal(offer.room()), W, H);
        this.offer = offer;
    }

    @Override
    protected void init() {
        super.init();
        addRenderableWidget(Ui.button(left + 14, top + H - 28, 92, 20, Ui.tr("phone.cancel"), Ui.NEUTRAL, this::onClose));
        addRenderableWidget(Ui.button(left + 114, top + H - 28, 92, 20, Ui.tr("gym.enter"), Ui.ACCENT, () -> {
            send(new Payloads.GymEnter(offer.pos()));
            onClose();
        }).enabled(offer.points() >= offer.price()));
    }

    @Override
    protected void drawPanel(GuiGraphics g, int mouseX, int mouseY) {
        Ui.panel(g, left - 1, top - 1, W + 2, H + 2, Ui.LINE);
        Ui.panel(g, left, top, W, H, Ui.BG);
        int x = left + 14, w = W - 28;
        Ui.centered(g, font, title, x, top + 10, w, Ui.TEXT);
        Ui.panel(g, x, top + 26, w, 40, Ui.CARD);
        Ui.centered(g, font, Ui.tr("gym.price", Ui.points(offer.price()), offer.minutes()), x + 4, top + 34, w - 8, Ui.GOLD);
        Ui.centered(g, font, Ui.tr("gym.price_note"), x + 4, top + 50, w - 8, Ui.MUTED);
        Ui.centered(g, font, Ui.tr("gym.balance", Ui.points(offer.points())), x, top + 76, w, Ui.TEXT);
        long affordable = offer.points() / offer.price() * offer.minutes();
        Ui.centered(g, font, offer.points() >= offer.price() ? Ui.tr("gym.affordable", GymHud.duration(affordable)) : Ui.tr("gym.too_poor"),
                x, top + 92, w, offer.points() >= offer.price() ? Ui.MUTED : Ui.BAD);
    }
}
