package com.studentphone.client;

import com.studentphone.block.VendingSlot;
import com.studentphone.network.Payloads;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** The machine's own display: pick a product, then scan with the phone. */
final class VendingScreen extends SchoolScreen {
    private static final int W = 212, H = 218, COLS = 4, CELL_W = 48, CELL_H = 42;

    private Payloads.VendingState state;
    private int selected = -1;
    private boolean awaitingScan;
    private long scanUntil;

    VendingScreen(Payloads.VendingState state) {
        super(Ui.tr("vending.title"), W, H);
        this.state = state;
    }

    boolean shows(BlockPos pos) { return state.pos().equals(pos); }

    void update(Payloads.VendingState newState) {
        state = newState;
        rebuildWidgets();
    }

    void awaitScan(int slot) {
        selected = slot;
        awaitingScan = true;
        scanUntil = Util.getMillis() + state.orderSeconds() * 1000L;
        clearFeedback();
        rebuildWidgets();
    }

    @Override
    protected void init() {
        super.init();
        if (awaitingScan) {
            addRenderableWidget(Ui.button(left + 10, top + H - 26, 92, 18, Ui.tr("vending.other"), Ui.NEUTRAL, () -> {
                awaitingScan = false;
                rebuildWidgets();
            }));
            addRenderableWidget(Ui.button(left + 110, top + H - 26, 92, 18, Ui.tr("vending.go_scan"), Ui.ACCENT, this::onClose));
        } else {
            boolean ok = selected >= 0 && slot(selected).available();
            addRenderableWidget(Ui.button(left + 128, top + H - 28, 74, 18, Ui.tr("vending.choose"), Ui.ACCENT,
                    () -> send(new Payloads.VendingSelect(state.pos(), selected))).enabled(ok));
        }
    }

    private VendingSlot slot(int i) { return i < state.slots().size() ? state.slots().get(i) : VendingSlot.EMPTY; }
    private int cellX(int i) { return left + 10 + i % COLS * CELL_W; }
    private int cellY(int i) { return top + 24 + i / COLS * (CELL_H + 2); }

    private int cellAt(double mx, double my) {
        for (int i = 0; i < state.slots().size(); i++)
            if (mx >= cellX(i) && mx < cellX(i) + CELL_W - 2 && my >= cellY(i) && my < cellY(i) + CELL_H) return i;
        return -1;
    }

    @Override
    public void tick() {
        if (awaitingScan && Util.getMillis() > scanUntil) {
            awaitingScan = false;
            rebuildWidgets();
            showFeedback(false, Ui.tr("error.order_expired"));
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int cell = awaitingScan ? -1 : cellAt(mx, my);
        if (cell >= 0 && !slot(cell).isEmpty()) {
            selected = cell;
            clearFeedback();
            rebuildWidgets();
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    protected void drawPanel(GuiGraphics g, int mouseX, int mouseY) {
        Ui.panel(g, left - 1, top - 1, W + 2, H + 2, Ui.LINE);
        Ui.panel(g, left, top, W, H, Ui.BG);
        g.drawString(font, title, left + 10, top + 9, Ui.TEXT, false);
        Component balance = Ui.tr("points", Ui.points(state.points()));
        g.drawString(font, balance, left + W - 10 - font.width(balance), top + 9, Ui.GOLD, false);
        if (awaitingScan) drawScan(g);
        else drawProducts(g, mouseX, mouseY);
    }

    private void drawProducts(GuiGraphics g, int mouseX, int mouseY) {
        for (int i = 0; i < state.slots().size(); i++) {
            VendingSlot slot = slot(i);
            int x = cellX(i), y = cellY(i);
            if (i == selected) Ui.panel(g, x - 1, y - 1, CELL_W, CELL_H + 2, Ui.ACCENT);
            Ui.panel(g, x, y, CELL_W - 2, CELL_H, Ui.CARD);
            if (slot.isEmpty()) continue;
            g.renderFakeItem(slot.item(), x + (CELL_W - 18) / 2, y + 3);
            g.renderItemDecorations(font, slot.item(), x + (CELL_W - 18) / 2, y + 3);
            String price = Ui.points(slot.price());
            g.drawString(font, price, x + (CELL_W - 2 - font.width(price)) / 2, y + 21, Ui.GOLD, false);
            Component stock = slot.infinite() ? Component.literal("∞") : slot.stock() > 0 ? Ui.tr("vending.left", slot.stock()) : Ui.tr("vending.sold_out");
            g.drawString(font, stock, x + (CELL_W - 2 - font.width(stock)) / 2, y + 31, slot.available() ? Ui.MUTED : Ui.BAD, false);
            if (!slot.available()) g.fill(x, y, x + CELL_W - 2, y + 20, 0x90101626);
        }
        if (selected >= 0 && !slot(selected).isEmpty()) {
            VendingSlot slot = slot(selected);
            Ui.clipped(g, font, slot.item().getCount() + "x " + slot.item().getHoverName().getString(), left + 10, top + H - 30, 112, Ui.TEXT);
            g.drawString(font, Ui.tr("points", Ui.points(slot.price())), left + 10, top + H - 18, Ui.GOLD, false);
        } else {
            g.drawString(font, Ui.tr("vending.pick"), left + 10, top + H - 23, Ui.MUTED, false);
        }
    }

    private void drawScan(GuiGraphics g) {
        VendingSlot slot = slot(selected);
        Ui.centered(g, font, Ui.tr("vending.invite"), left + 10, top + 28, W - 20, Ui.TEXT);
        drawCode(g, left + W / 2 - 34, top + 42);
        String what = slot.item().getCount() + "x " + slot.item().getHoverName().getString();
        Ui.centered(g, font, Component.literal(what), left + 10, top + 118, W - 20, Ui.TEXT);
        Ui.centered(g, font, Ui.tr("points", Ui.points(slot.price())), left + 10, top + 132, W - 20, Ui.GOLD);
        long seconds = Math.max(0, (scanUntil - Util.getMillis() + 999) / 1000);
        Ui.centered(g, font, Ui.tr("vending.scan_help", seconds), left + 10, top + 150, W - 20, Ui.MUTED);
    }

    /** A decorative QR-like code: 17 by 17 modules of 4 pixels, fixed for each machine and slot. */
    private void drawCode(GuiGraphics g, int x, int y) {
        int n = 17, px = 4;
        g.fill(x - 3, y - 3, x + n * px + 3, y + n * px + 3, 0xFFFFFFFF);
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                int cr = r < 6 ? r : n - 1 - r, cc = c < 6 ? c : n - 1 - c;
                boolean finder = cr < 6 && cc < 6 && !(r > 10 && c > 10);
                boolean dark = finder
                        ? cr < 5 && cc < 5 && (cr == 0 || cr == 4 || cc == 0 || cc == 4 || cr == 2 && cc == 2)
                        : (Mth.murmurHash3Mixer(state.pos().hashCode() * 31 + selected * 1009 + r * n + c) & 1) == 0;
                if (dark) g.fill(x + c * px, y + r * px, x + (c + 1) * px, y + (r + 1) * px, 0xFF0B1020);
            }
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        drawFeedback(g, left + 10, top + H - 34, W - 20);
        int cell = awaitingScan ? -1 : cellAt(mouseX, mouseY);
        if (cell >= 0 && !slot(cell).isEmpty()) g.renderTooltip(font, slot(cell).item(), mouseX, mouseY);
    }
}
