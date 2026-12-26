package com.studentphone.client;

import com.studentphone.network.Payloads;
import com.studentphone.school.Duel;
import java.util.Optional;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/** The school's challenge hub: registration for students, decisions for staff. */
final class HubScreen extends SchoolScreen {
    private static final int W = 230, H = 206, PER_PAGE = 3, ROW = 48;

    private Payloads.HubState state;
    private long receivedAt;
    private String stake;
    private int page;
    /** Decision waiting for confirmation. */
    private Payloads.@Nullable DuelView judged;
    private Duel.@Nullable Status outcome;

    HubScreen(Payloads.HubState state) {
        super(Ui.tr(state.mode() == Payloads.HubMode.JUDGE ? "hub.judge_title" : "hub.title"), W, H);
        stake = String.valueOf(state.minStake());
        accept(state);
    }

    boolean shows(BlockPos pos, Payloads.HubMode mode) { return state.pos().equals(pos) && state.mode() == mode; }

    void update(Payloads.HubState newState) {
        // The duel began: "waiting for an opponent" no longer applies.
        if (state.mode() == Payloads.HubMode.REGISTER && state.duels().isEmpty() && !newState.duels().isEmpty()) clearFeedback();
        accept(newState);
        rebuildWidgets();
    }

    private void accept(Payloads.HubState newState) {
        state = newState;
        receivedAt = Util.getMillis();
        judged = null;
        outcome = null;
        page = Math.min(page, Math.max(0, (state.duels().size() - 1) / PER_PAGE));
    }

    private int secondsLeft() {
        return state.lobby().map(l -> l.secondsLeft() - (int) ((Util.getMillis() - receivedAt) / 1000)).orElse(0);
    }

    @Override
    public void tick() {
        if (state.lobby().isPresent() && secondsLeft() <= 0) {
            boolean mine = state.lobby().get().mine();
            state = new Payloads.HubState(state.pos(), false, state.mode(), state.points(), state.minStake(), state.maxStake(), Optional.empty(), state.duels());
            rebuildWidgets();
            if (mine) showFeedback(false, Ui.tr("duel.expired"));
        }
    }

    @Override
    protected void init() {
        super.init();
        if (state.mode() == Payloads.HubMode.JUDGE) initJudge();
        else if (state.duels().isEmpty()) initRegister();
    }

    private void initRegister() {
        int x = left + 45, w = W - 90;
        Payloads.LobbyView lobby = state.lobby().orElse(null);
        if (lobby == null) {
            EditBox box = field(x, top + 90, w, stake, Ui.tr("hub.stake"), 7, true);
            Ui.FlatButton open = Ui.button(x, top + 116, w, 20, Ui.tr("hub.open"), Ui.ACCENT, () -> send(new Payloads.HubOpen(state.pos(), Ui.parse(stake))));
            box.setResponder(s -> {
                stake = s;
                open.enabled(Ui.parse(s) > 0);
            });
            open.enabled(Ui.parse(stake) > 0);
            addRenderableWidget(open);
        } else if (lobby.mine()) {
            addRenderableWidget(Ui.button(x, top + 130, w, 20, Ui.tr("hub.withdraw"), Ui.NEUTRAL, () -> send(new Payloads.HubWithdraw(state.pos()))));
        } else {
            addRenderableWidget(Ui.button(x, top + 130, w, 20, Ui.tr("hub.accept", Ui.points(lobby.stake())), Ui.DANGER,
                    () -> send(new Payloads.HubAccept(state.pos(), lobby.code(), lobby.stake()))).enabled(state.points() >= lobby.stake()));
        }
    }

    private void initJudge() {
        Payloads.DuelView duel = judged;
        Duel.Status result = outcome;
        if (duel != null && result != null) {
            addRenderableWidget(Ui.button(left + 14, top + 140, 96, 20, Ui.tr("phone.cancel"), Ui.NEUTRAL, () -> choose(null, null)));
            addRenderableWidget(Ui.button(left + 120, top + 140, 96, 20, Ui.tr("phone.confirm"), Ui.ACCENT,
                    () -> send(new Payloads.HubJudge(state.pos(), duel.id(), result))));
            return;
        }
        for (int i = 0; i < PER_PAGE && page * PER_PAGE + i < state.duels().size(); i++) {
            Payloads.DuelView d = state.duels().get(page * PER_PAGE + i);
            int y = top + 24 + i * ROW + 26, w = 66;
            addRenderableWidget(Ui.button(left + 14, y, w, 15, Ui.tr("hub.a_wins"), 0xFF2C62C9, () -> choose(d, Duel.Status.A_WON)));
            addRenderableWidget(Ui.button(left + 14 + w + 2, y, w, 15, Ui.tr("hub.b_wins"), 0xFFB4483A, () -> choose(d, Duel.Status.B_WON)));
            addRenderableWidget(Ui.button(left + 14 + 2 * (w + 2), y, w, 15, Ui.tr("hub.refund"), Ui.NEUTRAL, () -> choose(d, Duel.Status.REFUNDED)));
        }
        int pages = (state.duels().size() + PER_PAGE - 1) / PER_PAGE;
        if (pages > 1) {
            addRenderableWidget(Ui.button(left + 10, top + H - 24, 20, 16, Component.literal("<"), Ui.NEUTRAL, () -> turn(-1)).enabled(page > 0));
            addRenderableWidget(Ui.button(left + W - 30, top + H - 24, 20, 16, Component.literal(">"), Ui.NEUTRAL, () -> turn(1)).enabled(page < pages - 1));
        }
    }

    private void turn(int by) {
        page += by;
        rebuildWidgets();
    }

    private void choose(Payloads.@Nullable DuelView duel, Duel.@Nullable Status result) {
        judged = duel;
        outcome = result;
        clearFeedback();
        rebuildWidgets();
    }

    @Override
    protected void drawPanel(GuiGraphics g, int mouseX, int mouseY) {
        Ui.panel(g, left - 1, top - 1, W + 2, H + 2, Ui.LINE);
        Ui.panel(g, left, top, W, H, Ui.BG);
        g.drawString(font, title, left + 10, top + 9, Ui.TEXT, false);
        if (state.mode() == Payloads.HubMode.JUDGE) {
            drawJudge(g);
            return;
        }
        Component balance = Ui.tr("points", Ui.points(state.points()));
        g.drawString(font, balance, left + W - 10 - font.width(balance), top + 9, Ui.GOLD, false);
        int x = left + 14, w = W - 28;
        Payloads.LobbyView lobby = state.lobby().orElse(null);
        if (!state.duels().isEmpty()) {
            Payloads.DuelView d = state.duels().getFirst();
            drawVersus(g, d.nameA(), d.nameB(), top + 40);
            Ui.centered(g, font, Ui.tr("hub.pot", Ui.points(2L * d.stake())), x, top + 92, w, Ui.GOLD);
            Ui.centered(g, font, Ui.tr("hub.in_progress", d.id()), x, top + 112, w, Ui.TEXT);
        } else if (lobby == null) {
            Ui.centered(g, font, Ui.tr("hub.intro"), x, top + 34, w, Ui.TEXT);
            g.drawString(font, Ui.tr("hub.stake_range", Ui.points(state.minStake()), Ui.points(state.maxStake())), left + 45, top + 78, Ui.MUTED, false);
        } else {
            drawVersus(g, lobby.name(), lobby.mine() ? "?" : Ui.tr("hub.you").getString(), top + 34);
            Ui.centered(g, font, Ui.tr("hub.stake_is", Ui.points(lobby.stake())), x, top + 84, w, Ui.GOLD);
            Ui.centered(g, font, lobby.mine() ? Ui.tr("hub.waiting", secondsLeft()) : Ui.tr("hub.challenges_you", lobby.name(), secondsLeft()),
                    x, top + 99, w, Ui.TEXT);
        }
    }

    private void drawVersus(GuiGraphics g, String a, String b, int y) {
        int w = 88;
        Ui.panel(g, left + 14, y, w, 42, 0xFF24468C);
        Ui.panel(g, left + W - 14 - w, y, w, 42, 0xFF7E342B);
        Ui.centered(g, font, Component.literal(a), left + 17, y + 11, w - 6, Ui.TEXT);
        Ui.centered(g, font, Component.literal(b), left + W - 11 - w, y + 11, w - 6, Ui.TEXT);
        g.drawString(font, "VS", left + (W - font.width("VS")) / 2, y + 17, Ui.GOLD, false);
    }

    private void drawJudge(GuiGraphics g) {
        int x = left + 14, w = W - 28;
        if (judged != null && outcome != null) {
            drawVersus(g, judged.nameA(), judged.nameB(), top + 30);
            Component text = switch (outcome) {
                case A_WON -> Ui.tr("hub.confirm_win", judged.nameA(), Ui.points(2L * judged.stake()));
                case B_WON -> Ui.tr("hub.confirm_win", judged.nameB(), Ui.points(2L * judged.stake()));
                default -> Ui.tr("hub.confirm_refund", Ui.points(judged.stake()));
            };
            Ui.centered(g, font, text, x, top + 86, w, Ui.TEXT);
            return;
        }
        if (state.duels().isEmpty()) {
            Ui.centered(g, font, Ui.tr("hub.no_duels"), x, top + 90, w, Ui.MUTED);
            return;
        }
        for (int i = 0; i < PER_PAGE && page * PER_PAGE + i < state.duels().size(); i++) {
            Payloads.DuelView d = state.duels().get(page * PER_PAGE + i);
            int y = top + 24 + i * ROW;
            Ui.panel(g, left + 10, y, W - 20, ROW - 4, Ui.CARD);
            Ui.clipped(g, font, "#" + d.id() + "  A: " + d.nameA(), x, y + 4, 140, 0xFF8FB4FF);
            Ui.clipped(g, font, "B: " + d.nameB(), x + font.width("#" + d.id() + "  "), y + 14, 180, 0xFFFFA393);
            String s = Ui.points(d.stake()) + " x2";
            g.drawString(font, s, left + W - 14 - font.width(s), y + 4, Ui.GOLD, false);
        }
        int pages = (state.duels().size() + PER_PAGE - 1) / PER_PAGE;
        if (pages > 1) Ui.centered(g, font, Component.literal((page + 1) + " / " + pages), x, top + H - 20, w, Ui.MUTED);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        drawFeedback(g, left + 34, top + H - 8, W - 68);
    }
}
