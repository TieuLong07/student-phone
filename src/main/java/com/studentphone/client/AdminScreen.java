package com.studentphone.client;

import com.studentphone.network.Payloads;
import com.studentphone.school.AdminAction;
import com.studentphone.school.Door;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/** The admin tablet: the list of students, one student's page, and the duels waiting for a decision. */
final class AdminScreen extends SchoolScreen {
    private static final int W = 300, H = 222, ROWS = 7, DUELS = 3, ROW = 48, MEMBERS = 5;
    private static final UUID NOBODY = new UUID(0, 0);

    private Payloads.AdminState state;
    private boolean duelTab, doorTab;
    private int doorPage, memberPage;
    /** The door whose page is open. */
    private @Nullable GlobalPos door;
    private String doorName = "", price = "", minutes = "";
    private int page, duelPage;
    /** The student whose page is open. */
    private @Nullable UUID selected;
    private String name = "", age = "", grade = "", amount = "10";
    /** A duel decision that needs a second click. */
    private int pendingDuel;
    private @Nullable AdminAction pending;

    AdminScreen(Payloads.AdminState state) {
        super(Ui.tr("admin.title"), W, H);
        this.state = state;
    }

    void update(Payloads.AdminState newState) {
        boolean hadProfile = student() != null && student().profile().isPresent();
        state = newState;
        pending = null;
        // A profile was just created: show what the school stored.
        if (!hadProfile && student() != null) load(student());
        rebuildWidgets();
    }

    private Payloads.@Nullable Student student() {
        if (selected == null) return null;
        return state.students().stream().filter(s -> s.id().equals(selected)).findFirst().orElse(null);
    }

    private void load(Payloads.Student s) {
        name = s.profile().map(Payloads.Profile::name).orElse("");
        age = s.profile().map(p -> String.valueOf(p.age())).orElse("");
        grade = s.profile().map(Payloads.Profile::grade).orElse("");
    }

    private void open(Payloads.@Nullable Student s) {
        selected = s == null ? null : s.id();
        if (s != null) load(s);
        clearFeedback();
        rebuildWidgets();
    }

    private void tab(boolean duels, boolean doors) {
        duelTab = duels;
        doorTab = doors;
        door = null;
        pending = null;
        open(null);
    }

    private void act(AdminAction action, int number) {
        send(new Payloads.AdminDo(action, selected == null ? NOBODY : selected, name, Ui.parse(age), grade, number));
    }

    private int pages(int size, int per) {
        return Math.max(1, (size + per - 1) / per);
    }

    @Override
    protected void init() {
        super.init();
        addRenderableWidget(Ui.button(left + W - 190, top + 6, 68, 15, Ui.tr("admin.students"), duelTab || doorTab ? Ui.NEUTRAL : Ui.ACCENT, () -> tab(false, false)));
        addRenderableWidget(Ui.button(left + W - 120, top + 6, 56, 15, Ui.tr("admin.duels", state.duels().size()), duelTab ? Ui.ACCENT : Ui.NEUTRAL, () -> tab(true, false)));
        addRenderableWidget(Ui.button(left + W - 62, top + 6, 52, 15, Ui.tr("admin.doors"), doorTab ? Ui.ACCENT : Ui.NEUTRAL, () -> tab(false, true)));
        if (duelTab) initDuels();
        else if (doorTab) initDoors();
        else if (student() != null) initStudent(student());
        else initList();
    }

    private void initList() {
        int pages = pages(state.students().size(), ROWS);
        page = Math.min(page, pages - 1);
        for (int i = 0; i < ROWS && page * ROWS + i < state.students().size(); i++) {
            Payloads.Student s = state.students().get(page * ROWS + i);
            Component label = s.profile().isPresent()
                    ? Ui.tr("admin.row", s.profile().get().code(), s.profile().get().name(), Ui.points(s.points()))
                    : Ui.tr("admin.row_new", s.player());
            addRenderableWidget(Ui.button(left + 10, top + 28 + i * 22, W - 20, 19, label, s.profile().isPresent() ? Ui.NEUTRAL : Ui.DANGER, () -> open(s)));
        }
        arrows(pages, page, by -> page += by);
    }

    private interface Turn { void by(int by); }

    private void arrows(int pages, int current, Turn turn) {
        if (pages < 2) return;
        addRenderableWidget(Ui.button(left + 10, top + H - 22, 20, 16, Component.literal("<"), Ui.NEUTRAL, () -> {
            turn.by(-1);
            rebuildWidgets();
        }).enabled(current > 0));
        addRenderableWidget(Ui.button(left + W - 30, top + H - 22, 20, 16, Component.literal(">"), Ui.NEUTRAL, () -> {
            turn.by(1);
            rebuildWidgets();
        }).enabled(current < pages - 1));
    }

    private void initStudent(Payloads.Student s) {
        boolean has = s.profile().isPresent();
        field(left + 10, top + 52, 140, name, Ui.tr("phone.name"), 40, false).setResponder(v -> name = v);
        field(left + 156, top + 52, 40, age, Ui.tr("phone.age"), 3, true).setResponder(v -> age = v);
        field(left + 202, top + 52, 88, grade, Ui.tr("phone.grade"), 16, false).setResponder(v -> grade = v);
        addRenderableWidget(Ui.button(left + 10, top + 74, W - 20, 18, Ui.tr(has ? "admin.save" : "admin.create"), Ui.ACCENT,
                () -> act(has ? AdminAction.EDIT : AdminAction.CREATE, 0)));
        if (has) {
            field(left + 10, top + 111, 80, amount, Ui.tr("phone.amount"), 9, true).setResponder(v -> amount = v);
            addRenderableWidget(Ui.button(left + 96, top + 110, 62, 18, Ui.tr("admin.add"), 0xFF1F8A5B, () -> act(AdminAction.ADD_POINTS, Ui.parse(amount))));
            addRenderableWidget(Ui.button(left + 162, top + 110, 62, 18, Ui.tr("admin.remove"), Ui.DANGER, () -> act(AdminAction.REMOVE_POINTS, Ui.parse(amount))));
            addRenderableWidget(Ui.button(left + 228, top + 110, 62, 18, Ui.tr("admin.set"), Ui.NEUTRAL, () -> act(AdminAction.SET_POINTS, Ui.parse(amount))));
            addRenderableWidget(Ui.button(left + 10, top + 136, 137, 18, Ui.tr(s.teacher() ? "admin.teacher_off" : "admin.teacher_on"), Ui.NEUTRAL,
                    () -> act(s.teacher() ? AdminAction.TEACHER_OFF : AdminAction.TEACHER_ON, 0)));
        }
        addRenderableWidget(Ui.button(left + 153, top + 136, 137, 18, Ui.tr("admin.give_phone"), Ui.NEUTRAL,
                () -> act(AdminAction.GIVE_PHONE, 0)).enabled(!s.player().isEmpty()));
        addRenderableWidget(Ui.button(left + 10, top + H - 22, 60, 16, Ui.tr("phone.cancel"), Ui.NEUTRAL, () -> open(null)));
    }

    private @Nullable Door door() {
        return state.doors().stream().filter(d -> d.pos().equals(door)).findFirst().orElse(null);
    }

    private List<Payloads.Student> students() {
        return state.students().stream().filter(s -> s.profile().isPresent()).toList();
    }

    private void initDoors() {
        Door d = door();
        if (d == null) {
            int pages = pages(state.doors().size(), ROWS);
            doorPage = Math.min(doorPage, pages - 1);
            for (int i = 0; i < ROWS && doorPage * ROWS + i < state.doors().size(); i++) {
                Door each = state.doors().get(doorPage * ROWS + i);
                BlockPos at = each.pos().pos();
                addRenderableWidget(Ui.button(left + 10, top + 28 + i * 22, W - 20, 19,
                        Ui.tr("admin.door_row", each.name(), at.getX(), at.getY(), at.getZ()), each.vip() ? 0xFF7A5A14 : Ui.NEUTRAL, () -> {
                            door = each.pos();
                            doorName = each.name();
                            price = String.valueOf(each.price());
                            minutes = String.valueOf(each.minutes());
                            memberPage = 0;
                            clearFeedback();
                            rebuildWidgets();
                        }));
            }
            arrows(pages, doorPage, by -> doorPage += by);
            return;
        }
        field(left + 10, top + 40, 140, doorName, Ui.tr("admin.door_name"), 24, false).setResponder(v -> doorName = v);
        if (!d.vip()) {
            field(left + 156, top + 40, 60, price, Ui.tr("admin.door_price"), 7, true).setResponder(v -> price = v);
            field(left + 222, top + 40, 68, minutes, Ui.tr("admin.door_minutes"), 4, true).setResponder(v -> minutes = v);
        }
        addRenderableWidget(Ui.button(left + 10, top + 60, W - 20, 17, Ui.tr("admin.door_save"), Ui.ACCENT,
                () -> send(new Payloads.DoorEdit(d.pos(), doorName, Ui.parse(price), Ui.parse(minutes), Optional.empty()))));
        if (d.vip()) {
            List<Payloads.Student> all = students();
            int pages = pages(all.size(), MEMBERS);
            memberPage = Math.min(memberPage, pages - 1);
            for (int i = 0; i < MEMBERS && memberPage * MEMBERS + i < all.size(); i++) {
                Payloads.Student s = all.get(memberPage * MEMBERS + i);
                boolean in = d.members().contains(s.id());
                addRenderableWidget(Ui.button(left + 10, top + 92 + i * 20, W - 20, 17,
                        Ui.tr(in ? "admin.member_in" : "admin.member_out", s.profile().get().code(), s.profile().get().name()),
                        in ? 0xFF1F8A5B : Ui.NEUTRAL,
                        () -> send(new Payloads.DoorEdit(d.pos(), "", 0, 0, Optional.of(s.id())))));
            }
            arrows(pages, memberPage, by -> memberPage += by);
        }
        addRenderableWidget(Ui.button(left + 34, top + H - 22, 40, 16, Ui.tr("phone.cancel"), Ui.NEUTRAL, () -> tab(false, true)));
    }

    private void drawDoors(GuiGraphics g) {
        Door d = door();
        if (d == null) {
            if (state.doors().isEmpty()) Ui.centered(g, font, Ui.tr("admin.no_doors"), left + 14, top + 90, W - 28, Ui.MUTED);
            return;
        }
        g.drawString(font, Ui.tr("admin.door_name"), left + 10, top + 29, Ui.MUTED, false);
        if (d.vip()) {
            g.drawString(font, Ui.tr("admin.members", d.members().size()), left + 10, top + 81, Ui.MUTED, false);
        } else {
            g.drawString(font, Ui.tr("admin.door_price"), left + 156, top + 29, Ui.MUTED, false);
            g.drawString(font, Ui.tr("admin.door_minutes"), left + 222, top + 29, Ui.MUTED, false);
            Ui.centered(g, font, Ui.tr("gym.price_note"), left + 14, top + 90, W - 28, Ui.MUTED);
        }
    }

    private void initDuels() {
        int pages = pages(state.duels().size(), DUELS);
        duelPage = Math.min(duelPage, pages - 1);
        AdminAction[] actions = {AdminAction.A_WINS, AdminAction.B_WINS, AdminAction.REFUND};
        String[] keys = {"hub.a_wins", "hub.b_wins", "hub.refund"};
        int[] colors = {0xFF2C62C9, 0xFFB4483A, Ui.NEUTRAL};
        for (int i = 0; i < DUELS && duelPage * DUELS + i < state.duels().size(); i++) {
            Payloads.DuelView d = state.duels().get(duelPage * DUELS + i);
            for (int k = 0; k < actions.length; k++) {
                AdminAction action = actions[k];
                boolean sure = pending == action && pendingDuel == d.id();
                addRenderableWidget(Ui.button(left + 14 + k * 92, top + 28 + i * ROW + 26, 88, 15,
                        Ui.tr(sure ? "admin.sure" : keys[k]), sure ? 0xFF1F8A5B : colors[k], () -> {
                            if (sure) {
                                act(action, d.id());
                            } else {
                                pending = action;
                                pendingDuel = d.id();
                                rebuildWidgets();
                            }
                        }));
            }
        }
        arrows(pages, duelPage, by -> duelPage += by);
    }

    @Override
    protected void drawPanel(GuiGraphics g, int mouseX, int mouseY) {
        Ui.panel(g, left - 1, top - 1, W + 2, H + 2, Ui.LINE);
        Ui.panel(g, left, top, W, H, Ui.BG);
        g.drawString(font, title, left + 10, top + 10, Ui.TEXT, false);
        if (doorTab) {
            drawDoors(g);
            return;
        }
        if (duelTab) {
            if (state.duels().isEmpty()) Ui.centered(g, font, Ui.tr("hub.no_duels"), left + 14, top + 100, W - 28, Ui.MUTED);
            for (int i = 0; i < DUELS && duelPage * DUELS + i < state.duels().size(); i++) {
                Payloads.DuelView d = state.duels().get(duelPage * DUELS + i);
                int y = top + 28 + i * ROW;
                Ui.panel(g, left + 10, y, W - 20, ROW - 4, Ui.CARD);
                Ui.clipped(g, font, "#" + d.id() + "  A: " + d.nameA(), left + 14, y + 4, 200, 0xFF8FB4FF);
                Ui.clipped(g, font, "B: " + d.nameB(), left + 14, y + 14, 200, 0xFFFFA393);
                String stake = Ui.points(d.stake()) + " x2";
                g.drawString(font, stake, left + W - 14 - font.width(stake), y + 4, Ui.GOLD, false);
            }
            return;
        }
        Payloads.Student s = student();
        if (s == null) {
            if (state.students().size() > ROWS) Ui.centered(g, font, Component.literal((page + 1) + " / " + pages(state.students().size(), ROWS)),
                    left + 40, top + H - 18, W - 80, Ui.MUTED);
            return;
        }
        String head = s.profile().map(p -> p.code()).orElse(s.player()) + (s.player().isEmpty() || s.profile().isEmpty() ? "" : "  (" + s.player() + ")");
        Ui.clipped(g, font, head, left + 10, top + 28, 180, Ui.MUTED);
        if (s.profile().isPresent()) {
            String points = Ui.tr("points", Ui.points(s.points())).getString();
            g.drawString(font, points, left + W - 10 - font.width(points), top + 28, Ui.GOLD, false);
            g.drawString(font, Ui.tr("phone.amount"), left + 10, top + 100, Ui.MUTED, false);
        }
        g.drawString(font, Ui.tr("phone.name"), left + 10, top + 41, Ui.MUTED, false);
        g.drawString(font, Ui.tr("phone.age"), left + 156, top + 41, Ui.MUTED, false);
        g.drawString(font, Ui.tr("phone.grade"), left + 202, top + 41, Ui.MUTED, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        drawFeedback(g, left + 76, top + H - 6, W - 112);
    }
}
