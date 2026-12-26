package com.studentphone.client;

import com.studentphone.block.VendingSlot;
import com.studentphone.network.Payloads;
import com.studentphone.network.Payloads.VendingEdit;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Staff view: choose a slot, pick a sample item from the inventory, set price and stock. */
final class VendingEditScreen extends SchoolScreen {
    private static final int W = 200, H = 232, SLOT = 20;

    private Payloads.VendingState state;
    private int selected;
    private int source = VendingEdit.KEEP;
    private String price = "", stock = "";
    private boolean infinite;

    VendingEditScreen(Payloads.VendingState state) {
        super(Ui.tr("vending.edit_title"), W, H);
        this.state = state;
        load(0);
    }

    boolean shows(BlockPos pos) { return state.pos().equals(pos); }

    void update(Payloads.VendingState newState) {
        state = newState;
        rebuildWidgets();
    }

    @Override
    void showFeedback(boolean ok, Component message) {
        super.showFeedback(ok, message);
        if (ok) source = VendingEdit.KEEP; // the sample is now stored in the machine
    }

    private void load(int slot) {
        selected = slot;
        VendingSlot s = state.slots().get(slot);
        source = VendingEdit.KEEP;
        price = String.valueOf(s.price());
        stock = String.valueOf(s.stock());
        infinite = s.infinite();
    }

    @Override
    protected void init() {
        super.init();
        int x = left + 10;
        EditBox priceBox = field(x + 30, top + 82, 58, price, Ui.tr("vending.price"), 7, true);
        priceBox.setResponder(s -> price = s);
        EditBox stockBox = field(x + 122, top + 82, 58, stock, Ui.tr("vending.stock"), 4, true);
        stockBox.setResponder(s -> stock = s);
        stockBox.setEditable(!infinite);
        addRenderableWidget(Ui.button(x, top + 103, 180, 16, Ui.tr(infinite ? "vending.infinite_on" : "vending.infinite_off"),
                infinite ? 0xFF1F8A5B : Ui.NEUTRAL, () -> { infinite = !infinite; rebuildWidgets(); }));
        addRenderableWidget(Ui.button(x, top + 122, 88, 16, Ui.tr("vending.clear"), Ui.DANGER, () -> {
            send(new VendingEdit(state.pos(), selected, VendingEdit.CLEAR, 1, 0, false));
            price = "1";
            stock = "0";
            infinite = false;
        }));
        addRenderableWidget(Ui.button(x + 92, top + 122, 88, 16, Ui.tr("vending.save"), Ui.ACCENT,
                () -> send(new VendingEdit(state.pos(), selected, source, Ui.parse(price), infinite && stock.isEmpty() ? 0 : Ui.parse(stock), infinite))));
    }

    private ItemStack inventory(int i) { return minecraft.player.getInventory().getItem(i); }
    private int slotX(int i) { return left + 40 + i % 6 * SLOT; }
    private int slotY(int i) { return top + 20 + i / 6 * SLOT; }
    private int invX(int i) { return left + 19 + i % 9 * 18; }
    /** The hotbar (0-8) goes last, as in the normal inventory. */
    private int invY(int i) { return top + 153 + (i < 9 ? 3 * 18 + 3 : (i / 9 - 1) * 18); }

    private static boolean inside(double mx, double my, int x, int y) {
        return mx >= x && mx < x + 18 && my >= y && my < y + 18;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        for (int i = 0; i < state.slots().size(); i++) {
            if (inside(mx, my, slotX(i), slotY(i))) {
                load(i);
                clearFeedback();
                rebuildWidgets();
                return true;
            }
        }
        for (int i = 0; i < 36; i++) {
            if (inside(mx, my, invX(i), invY(i)) && !inventory(i).isEmpty()) {
                source = i;
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    private void drawSlot(GuiGraphics g, ItemStack stack, int x, int y, boolean marked) {
        g.fill(x, y, x + 18, y + 18, marked ? Ui.ACCENT : Ui.LINE);
        g.fill(x + 1, y + 1, x + 17, y + 17, Ui.CARD);
        g.renderFakeItem(stack, x + 1, y + 1);
        g.renderItemDecorations(font, stack, x + 1, y + 1);
    }

    @Override
    protected void drawPanel(GuiGraphics g, int mouseX, int mouseY) {
        Ui.panel(g, left - 1, top - 1, W + 2, H + 2, Ui.LINE);
        Ui.panel(g, left, top, W, H, Ui.BG);
        g.drawString(font, title, left + 10, top + 7, Ui.TEXT, false);
        for (int i = 0; i < state.slots().size(); i++) drawSlot(g, state.slots().get(i).item(), slotX(i), slotY(i), i == selected);

        ItemStack product = source >= 0 ? inventory(source) : state.slots().get(selected).item();
        String name = product.isEmpty() ? Ui.tr("vending.no_product").getString() : product.getCount() + "x " + product.getHoverName().getString();
        Ui.clipped(g, font, Ui.tr("vending.slot", selected + 1, name).getString(), left + 10, top + 67, W - 20, source >= 0 ? Ui.GOLD : Ui.TEXT);
        g.drawString(font, Ui.tr("vending.price"), left + 10, top + 86, Ui.MUTED, false);
        g.drawString(font, Ui.tr("vending.stock"), left + 104, top + 86, Ui.MUTED, false);
        g.drawString(font, Ui.tr("vending.sample"), left + 10, top + 142, Ui.MUTED, false);
        for (int i = 0; i < 36; i++) drawSlot(g, inventory(i), invX(i), invY(i), i == source);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        drawFeedback(g, left + 10, top + 62, W - 20);
    }
}
