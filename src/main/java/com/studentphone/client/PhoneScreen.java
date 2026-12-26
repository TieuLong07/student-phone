package com.studentphone.client;

import com.studentphone.StudentPhone;
import com.studentphone.network.Payloads;
import com.studentphone.school.LedgerEntry;
import com.studentphone.school.Note;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/** The phone: a home page with apps, each app being one or more pages. */
public final class PhoneScreen extends SchoolScreen {
    private enum Page {
        HOME(null), PROFILE(HOME), WALLET(HOME), TRANSFER(WALLET), CONFIRM(TRANSFER), HISTORY(WALLET), NOTES(HOME), DUELS(HOME);

        final @Nullable Page parent;

        Page(@Nullable Page parent) { this.parent = parent; }
    }

    private static final Page[] APPS = {Page.PROFILE, Page.WALLET, Page.NOTES, Page.DUELS};
    private static final int W = 150, H = 230, BEZEL = 6;
    private static final int ICON = 32;
    /** Where page content starts, below the status bar and the page header. */
    private static final int CONTENT = 36;

    /** A card in a scrolling list. */
    private record Row(List<FormattedCharSequence> text, String small, String right, int rightColor) {
        int height() { return text.size() * 10 + 18; }
    }

    private Payloads.PhoneState state;
    private Page page = Page.HOME;
    private List<Row> rows = List.of();
    private double scroll;
    private String code = "", amount = "";
    private Payloads.@Nullable TransferPreview preview;

    PhoneScreen(Payloads.PhoneState state) {
        super(Component.translatable("item.studentphone.phone"), W, H);
        this.state = state;
    }

    void update(Payloads.PhoneState newState) {
        state = newState;
        if (page == Page.NOTES && state.unread() > 0) send(new Payloads.ReadNotes());
        rebuild();
    }

    void confirmTransfer(Payloads.TransferPreview p) {
        if (page != Page.TRANSFER) return;
        preview = p;
        go(Page.CONFIRM);
    }

    @Override
    void showFeedback(boolean ok, Component message) {
        super.showFeedback(ok, message);
        if (page == Page.CONFIRM) {
            // The transfer was answered: done, or back to the form to correct it.
            if (ok) code = amount = "";
            page = ok ? Page.WALLET : Page.TRANSFER;
            rebuild();
        }
    }

    private void go(Page next) {
        page = next;
        scroll = 0;
        clearFeedback();
        if (next == Page.NOTES && state.unread() > 0) send(new Payloads.ReadNotes());
        setFocused(null);
        rebuild();
    }

    private void rebuild() {
        if (minecraft != null) rebuildWidgets();
    }

    private int x() { return left + BEZEL + 4; }
    private int w() { return W - 2 * (BEZEL + 4); }

    @Override
    protected void init() {
        super.init();
        rows = List.of();
        if (state.profile().isEmpty()) return;
        int x = x(), w = w(), y = top + CONTENT;
        if (page.parent != null) addRenderableWidget(Ui.button(x, top + 18, 14, 14, Component.literal("<"), Ui.NEUTRAL, () -> go(page.parent)));
        switch (page) {
            case HOME -> {
                for (int i = 0; i < APPS.length; i++) {
                    Page app = APPS[i];
                    addRenderableWidget(new AppButton(appX(i), appY(i), app));
                }
            }
            case WALLET -> {
                addRenderableWidget(Ui.button(x, y + 52, w, 18, Ui.tr("phone.transfer"), Ui.ACCENT, () -> go(Page.TRANSFER)));
                addRenderableWidget(Ui.button(x, y + 74, w, 18, Ui.tr("phone.history"), Ui.NEUTRAL, () -> go(Page.HISTORY)));
                if (state.checkInReward() > 0) {
                    addRenderableWidget(Ui.button(x, y + 96, w, 18,
                            state.canCheckIn() ? Ui.tr("phone.check_in", Ui.points(state.checkInReward())) : Ui.tr("phone.checked_in"),
                            0xFF1F8A5B, () -> send(new Payloads.CheckIn())).enabled(state.canCheckIn()));
                }
            }
            case TRANSFER -> {
                EditBox codeBox = field(x, y + 36, w, code, Ui.tr("phone.code"), 32, false);
                EditBox amountBox = field(x, y + 72, w, amount, Ui.tr("phone.amount"), 9, true);
                Ui.FlatButton next = Ui.button(x, y + 98, w, 18, Ui.tr("phone.continue"), Ui.ACCENT,
                        () -> send(new Payloads.Transfer(code.strip(), Ui.parse(amount), false)));
                Runnable validate = () -> next.enabled(!code.isBlank() && Ui.parse(amount) > 0);
                codeBox.setResponder(s -> { code = s; validate.run(); });
                amountBox.setResponder(s -> { amount = s; validate.run(); });
                validate.run();
                addRenderableWidget(next);
            }
            case CONFIRM -> {
                Payloads.TransferPreview p = preview;
                if (p == null) return;
                Ui.FlatButton[] confirm = new Ui.FlatButton[1];
                confirm[0] = Ui.button(x, y + 92, w, 18, Ui.tr("phone.confirm"), Ui.ACCENT, () -> {
                    confirm[0].enabled(false); // one click, one transfer
                    send(new Payloads.Transfer(p.code(), p.amount(), true));
                });
                addRenderableWidget(confirm[0]);
                addRenderableWidget(Ui.button(x, y + 114, w, 18, Ui.tr("phone.cancel"), Ui.NEUTRAL, () -> go(Page.TRANSFER)));
            }
            case HISTORY -> rows = rows(state.history(), this::row);
            case NOTES -> rows = rows(state.notes(), this::row);
            case DUELS -> rows = rows(state.duels(), this::row);
            case PROFILE -> { }
        }
        scroll = Mth.clamp(scroll, 0, maxScroll());
    }

    private int appX(int i) { return left + W / 2 + (i % 2 == 0 ? -ICON - 17 : 17); }
    private int appY(int i) { return top + 74 + i / 2 * 58; }

    // ---- lists ----

    private static <T> List<Row> rows(List<T> source, Function<T, Row> toRow) {
        return new ArrayList<>(source.stream().map(toRow).toList());
    }

    private Row row(LedgerEntry e) {
        return new Row(font.split(e.reason().text(), w() - 8), Ui.time(e.time()),
                (e.delta() > 0 ? "+" : "") + Ui.points(e.delta()), e.delta() > 0 ? Ui.GOOD : Ui.BAD);
    }

    private Row row(Note n) {
        return new Row(font.split(n.message().text(), w() - 8), Ui.time(n.time()), "", 0);
    }

    private Row row(Payloads.DuelView d) {
        boolean isA = d.codeA().equals(state.profile().map(Payloads.Profile::code).orElse(""));
        String key = switch (d.status()) {
            case ACTIVE -> "active";
            case REFUNDED -> "refunded";
            case A_WON -> isA ? "won" : "lost";
            case B_WON -> isA ? "lost" : "won";
        };
        int color = switch (key) {
            case "won" -> Ui.GOOD;
            case "lost" -> Ui.BAD;
            case "active" -> Ui.GOLD;
            default -> Ui.MUTED;
        };
        Component text = Ui.tr("phone.duel_row", d.id(), isA ? d.nameB() : d.nameA(), Ui.points(d.stake()));
        return new Row(font.split(text, w() - 8), Ui.time(d.startedAt()), Ui.tr("phone.duel_" + key).getString(), color);
    }

    private int listHeight() { return H - CONTENT - 14; }

    private double maxScroll() {
        return Math.max(0, rows.stream().mapToInt(r -> r.height() + 3).sum() - listHeight());
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll = Mth.clamp(scroll - scrollY * 14, 0, maxScroll());
        return true;
    }

    /** Escape goes back one page before closing. */
    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_ESCAPE && page.parent != null) {
            go(page.parent);
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    // ---- drawing ----

    /** The time in the game world: tick 0 of a day is 6 in the morning. */
    private String clock() {
        long ticks = minecraft == null || minecraft.level == null ? 0 : minecraft.level.getDayTime() % 24000;
        return String.format(java.util.Locale.ROOT, "%02d:%02d", (ticks / 1000 + 6) % 24, ticks % 1000 * 60 / 1000);
    }

    @Override
    protected void drawPanel(GuiGraphics g, int mouseX, int mouseY) {
        Ui.panel(g, left - 1, top - 1, W + 2, H + 2, 0xFF5B6688);
        Ui.panel(g, left, top, W, H, 0xFF05070D);
        g.fillGradient(left + BEZEL, top + BEZEL, left + W - BEZEL, top + H - BEZEL, 0xFF17264D, Ui.BG);
        g.fill(left + W / 2 - 16, top + 2, left + W / 2 + 16, top + 4, 0xFF2A3047);
        g.drawString(font, clock(), x(), top + BEZEL + 2, Ui.MUTED, false);
        String carrier = "GUNDAM 5G";
        g.drawString(font, carrier, x() + w() - font.width(carrier), top + BEZEL + 2, Ui.MUTED, false);

        int x = x(), w = w(), y = top + CONTENT;
        Payloads.Profile profile = state.profile().orElse(null);
        if (profile == null) {
            Ui.centered(g, font, Ui.tr("phone.no_profile"), x, top + H / 2 - 24, w, Ui.TEXT);
            return;
        }
        if (page != Page.HOME) {
            Component header = Ui.tr("phone.page." + page.name().toLowerCase(java.util.Locale.ROOT));
            g.drawString(font, header, x + 19, top + 21, Ui.TEXT, false);
        }
        switch (page) {
            case HOME -> {
                Ui.centered(g, font, Ui.tr("phone.hello", profile.name()), x, top + 28, w, Ui.TEXT);
                Ui.centered(g, font, Ui.tr("points", Ui.points(state.points())), x, top + 52, w, Ui.GOLD);
                Payloads.GymStatus gym = GymHud.status;
                if (gym != null) {
                    Ui.panel(g, x, top + H - 46, w, 32, 0xFF1F5C3D);
                    Ui.clipped(g, font, gym.room(), x + 5, top + H - 41, w - 10, Ui.TEXT);
                    Ui.clipped(g, font, GymHud.duration(gym.elapsed()) + "  -" + Ui.points(gym.spent()), x + 5, top + H - 29, w - 10, Ui.GOLD);
                }
            }
            case PROFILE -> {
                String[][] lines = {
                        {"name", profile.name()}, {"age", String.valueOf(profile.age())},
                        {"code", profile.code()}, {"grade", profile.grade()}};
                int cy = y;
                for (String[] line : lines) {
                    var value = font.split(Component.literal(line[1]), w - 10);
                    int h = 19 + value.size() * 10;
                    Ui.panel(g, x, cy, w, h, Ui.CARD);
                    g.drawString(font, Ui.tr("phone." + line[0]), x + 5, cy + 4, Ui.MUTED, false);
                    for (int i = 0; i < value.size(); i++) g.drawString(font, value.get(i), x + 5, cy + 16 + i * 10, Ui.TEXT, false);
                    cy += h + 3;
                }
                Ui.centered(g, font, Ui.tr("phone.profile_hint"), x, cy + 6, w, Ui.MUTED);
            }
            case WALLET -> {
                Ui.panel(g, x, y, w, 46, Ui.CARD);
                g.drawString(font, Ui.tr("phone.balance"), x + 6, y + 6, Ui.MUTED, false);
                String balance = Ui.points(state.points());
                float scale = Math.min(2F, (w - 12F) / font.width(balance));
                g.pose().pushPose();
                g.pose().translate(x + 6, y + 21, 0);
                g.pose().scale(scale, scale, 1);
                g.drawString(font, balance, 0, 0, Ui.GOLD, false);
                g.pose().popPose();
            }
            case TRANSFER -> {
                g.drawString(font, Ui.tr("points", Ui.points(state.points())), x, y + 4, Ui.GOLD, false);
                g.drawString(font, Ui.tr("phone.code"), x, y + 24, Ui.MUTED, false);
                g.drawString(font, Ui.tr("phone.amount"), x, y + 60, Ui.MUTED, false);
            }
            case CONFIRM -> {
                if (preview == null) return;
                Ui.panel(g, x, y, w, 84, Ui.CARD);
                Ui.centered(g, font, Ui.tr("phone.confirm_to"), x + 4, y + 8, w - 8, Ui.MUTED);
                Ui.centered(g, font, Component.literal(preview.name()), x + 4, y + 22, w - 8, Ui.TEXT);
                Ui.centered(g, font, Component.literal(preview.code()), x + 4, y + 46, w - 8, Ui.MUTED);
                Ui.centered(g, font, Ui.tr("points", Ui.points(preview.amount())), x + 4, y + 64, w - 8, Ui.GOLD);
            }
            case HISTORY, NOTES, DUELS -> drawRows(g, x, y, w);
        }
    }

    private void drawRows(GuiGraphics g, int x, int y, int w) {
        if (rows.isEmpty()) {
            Ui.centered(g, font, Ui.tr("phone.empty"), x, y + 60, w, Ui.MUTED);
            return;
        }
        g.enableScissor(x, y, x + w, y + listHeight());
        int ry = y - (int) scroll;
        for (Row row : rows) {
            if (ry + row.height() > y && ry < y + listHeight()) {
                Ui.panel(g, x, ry, w, row.height(), Ui.CARD);
                g.drawString(font, row.small(), x + 4, ry + 4, Ui.MUTED, false);
                g.drawString(font, row.right(), x + w - 4 - font.width(row.right()), ry + 4, row.rightColor(), false);
                for (int i = 0; i < row.text().size(); i++) g.drawString(font, row.text().get(i), x + 4, ry + 15 + i * 10, Ui.TEXT, false);
            }
            ry += row.height() + 3;
        }
        g.disableScissor();
        double max = maxScroll();
        if (max > 0) {
            int bar = Math.max(12, (int) (listHeight() * listHeight() / (listHeight() + max)));
            int by = y + (int) ((listHeight() - bar) * scroll / max);
            g.fill(x + w + 1, by, x + w + 3, by + bar, Ui.MUTED);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        drawFeedback(g, x(), top + H - BEZEL - 4, w());
    }

    private final class AppButton extends net.minecraft.client.gui.components.Button {
        private final ResourceLocation icon;
        private final Page app;

        AppButton(int x, int y, Page app) {
            super(x, y, ICON, ICON, Ui.tr("phone.app." + app.name().toLowerCase(java.util.Locale.ROOT)), b -> go(app), DEFAULT_NARRATION);
            this.app = app;
            icon = StudentPhone.id("textures/gui/app_" + app.name().toLowerCase(java.util.Locale.ROOT) + ".png");
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            g.blit(icon, getX(), getY(), 0, 0, ICON, ICON, ICON, ICON);
            if (isHoveredOrFocused()) Ui.panel(g, getX(), getY(), ICON, ICON, 0x40FFFFFF);
            int tw = font.width(getMessage());
            g.drawString(font, getMessage(), getX() + (ICON - tw) / 2, getY() + ICON + 4, Ui.TEXT, false);
            if (app == Page.NOTES && state.unread() > 0) {
                String n = String.valueOf(state.unread());
                int bw = Math.max(11, font.width(n) + 5);
                Ui.panel(g, getX() + ICON - bw + 4, getY() - 4, bw, 11, 0xFFE0353F);
                g.drawString(font, n, getX() + ICON - bw + 4 + (bw - font.width(n) + 1) / 2, getY() - 2, Ui.TEXT, false);
            }
        }
    }
}
