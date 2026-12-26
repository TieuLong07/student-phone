package com.studentphone.network;

import com.studentphone.Config;
import com.studentphone.block.VendingMachineBlockEntity;
import com.studentphone.school.Account;
import com.studentphone.school.Door;
import com.studentphone.school.Duel;
import com.studentphone.school.DuelService;
import com.studentphone.school.Msg;
import com.studentphone.school.PointService;
import com.studentphone.school.Result;
import com.studentphone.school.School;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/** Builds what each player is allowed to see and sends it. */
public final class Views {
    private Views() {}

    private static void send(ServerPlayer player, CustomPacketPayload payload) {
        PacketDistributor.sendToPlayer(player, payload);
    }

    public static void feedback(ServerPlayer player, Result result) {
        send(player, new Payloads.Feedback(result.ok(), result.message()));
    }

    public static void sendPhone(School school, ServerPlayer player, boolean open) {
        Account account = school.data().account(player.getUUID()).orElse(null);
        send(player, account == null
                ? new Payloads.PhoneState(open, Optional.empty(), 0, 0, false, 0, List.of(), List.of(), List.of())
                : new Payloads.PhoneState(open,
                        Optional.of(new Payloads.Profile(account.name(), account.age(), account.code(), account.grade())),
                        account.points(), Config.DAILY_CHECK_IN.get(),
                        PointService.canCheckIn(account, LocalDate.now().toEpochDay()), account.unread(),
                        account.history(), account.notes(),
                        school.data().duelsOf(account.id(), 30).stream().map(d -> duel(school, d)).toList()));
    }

    /** Shows a popup and refreshes the phone if it is open. */
    public static void pushNotification(School school, ServerPlayer player, Msg message) {
        send(player, new Payloads.Popup(message));
        sendPhone(school, player, false);
    }

    public static void sendRole(School school, ServerPlayer player) {
        send(player, new Payloads.Role(school.isSchoolAdmin(player)));
    }

    public static void sendAdmin(School school, ServerPlayer player, boolean open) {
        var online = school.server().getPlayerList().getPlayers();
        List<Payloads.Student> students = new ArrayList<>();
        for (ServerPlayer p : online) {
            if (school.data().account(p.getUUID()).isEmpty()) students.add(new Payloads.Student(p.getUUID(),
                    p.getGameProfile().getName(), Optional.empty(), 0, school.data().isTeacher(p.getUUID())));
        }
        for (Account a : school.data().accounts()) {
            ServerPlayer p = school.server().getPlayerList().getPlayer(a.id());
            students.add(new Payloads.Student(a.id(), p == null ? "" : p.getGameProfile().getName(),
                    Optional.of(new Payloads.Profile(a.name(), a.age(), a.code(), a.grade())),
                    a.points(), school.data().isTeacher(a.id())));
        }
        send(player, new Payloads.AdminState(open, students,
                school.data().activeDuels().stream().map(d -> duel(school, d)).toList(),
                List.copyOf(school.data().doors())));
    }

    public static void gymOffer(ServerPlayer player, Door door, Account account) {
        send(player, new Payloads.GymOffer(door.pos().pos(), door.name(), door.price(), door.minutes(), account.points()));
    }

    public static void sendGym(School school, ServerPlayer player) {
        long points = school.data().account(player.getUUID()).map(Account::points).orElse(0L);
        long now = school.server().getTickCount();
        send(player, school.data().session(player.getUUID())
                .map(s -> new Payloads.GymStatus(true, s.room(), s.elapsed(now), s.spent(), points, s.price(), s.minutes()))
                .orElseGet(() -> new Payloads.GymStatus(false, "", 0, 0, points, 0, 0)));
    }

    public static void popup(ServerPlayer player, Msg message) {
        send(player, new Payloads.Popup(message));
    }

    public static void transferPreview(ServerPlayer player, Account to, int amount) {
        send(player, new Payloads.TransferPreview(to.code(), to.name(), amount));
    }

    public static void sendVending(School school, ServerPlayer player, VendingMachineBlockEntity machine, boolean edit, boolean open) {
        long points = school.data().account(player.getUUID()).map(Account::points).orElse(0L);
        send(player, new Payloads.VendingState(machine.getBlockPos(), open, edit, points, Config.ORDER_SECONDS.get(), machine.slots()));
    }

    public static void vendingSelected(ServerPlayer player, BlockPos pos, int slot) {
        send(player, new Payloads.VendingSelected(pos, slot));
    }

    public static void sendHub(School school, ServerPlayer player, BlockPos pos, Payloads.HubMode mode, boolean open) {
        long now = school.server().getTickCount();
        UUID viewer = player.getUUID();
        long points = school.data().account(viewer).map(Account::points).orElse(0L);
        Optional<Payloads.LobbyView> lobby = DuelService.lobby(school, GlobalPos.of(player.level().dimension(), pos), now)
                .flatMap(l -> school.data().account(l.challenger()).map(a -> new Payloads.LobbyView(
                        a.name(), a.code(), l.stake(), (int) ((l.expiresAt() - now + 19) / 20), a.id().equals(viewer))));
        List<Duel> duels = mode == Payloads.HubMode.JUDGE ? school.data().activeDuels()
                : school.data().activeDuelOf(viewer).map(List::of).orElse(List.of());
        send(player, new Payloads.HubState(pos, open, mode, points, Config.MIN_STAKE.get(), Config.MAX_STAKE.get(), lobby,
                duels.stream().map(d -> duel(school, d)).toList()));
    }

    private static Payloads.DuelView duel(School school, Duel duel) {
        Account a = school.data().account(duel.a()).orElseThrow(), b = school.data().account(duel.b()).orElseThrow();
        return new Payloads.DuelView(duel.id(), a.name(), a.code(), b.name(), b.code(), duel.stake(), duel.startedAt(), duel.status());
    }
}
