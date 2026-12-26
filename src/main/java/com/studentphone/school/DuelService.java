package com.studentphone.school;

import com.studentphone.Config;
import com.studentphone.api.DuelSettledEvent;
import com.studentphone.api.DuelStartedEvent;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

/**
 * Challenges: a lobby at a hub (nothing held), then an active duel (both stakes held), then settled.
 * {@code now} is always the server tick count.
 */
public final class DuelService {
    /** How close both students must stand to the hub when the duel starts. */
    public static final double HUB_RANGE = 8;

    private DuelService() {}

    public static Optional<SchoolData.Lobby> lobby(School school, GlobalPos hub, long now) {
        return Optional.ofNullable(school.data().lobbies.get(hub)).filter(l -> l.expiresAt() > now);
    }

    public static Result open(School school, GlobalPos hub, Account who, int stake, long now) {
        int min = Config.MIN_STAKE.get(), max = Config.MAX_STAKE.get();
        if (stake < min || stake > max) return Result.fail("error.stake", min, max);
        if (school.data().activeDuelOf(who.id()).isPresent()) return Result.fail("error.in_duel");
        if (who.points() < stake) return Result.fail("error.not_enough", who.points());
        if (lobby(school, hub, now).isPresent()) return Result.fail("error.hub_busy");
        // One lobby per student: opening here withdraws any lobby at another hub.
        school.data().lobbies.values().removeIf(l -> l.challenger().equals(who.id()));
        school.data().lobbies.put(hub, new SchoolData.Lobby(who.id(), stake, now + Config.LOBBY_SECONDS.get() * 20L));
        return Result.ok("duel.waiting");
    }

    public static boolean withdraw(School school, GlobalPos hub, Account who) {
        SchoolData.Lobby lobby = school.data().lobbies.get(hub);
        return lobby != null && lobby.challenger().equals(who.id()) && school.data().lobbies.remove(hub, lobby);
    }

    /**
     * Starts the duel. {@code challengerCode} and {@code stake} are what the opponent saw on screen, so nobody
     * can be tricked into a different stake by a lobby that changed meanwhile.
     */
    public static Result accept(School school, GlobalPos hub, Account opponent, String challengerCode, int stake,
                                Predicate<UUID> nearHub, long now) {
        SchoolData data = school.data();
        SchoolData.Lobby lobby = lobby(school, hub, now).orElse(null);
        if (lobby == null) return Result.fail("error.lobby_gone");
        Account challenger = data.account(lobby.challenger()).orElse(null);
        if (challenger == null || lobby.stake() != stake || !challenger.code().equals(challengerCode)) return Result.fail("error.lobby_gone");
        if (challenger == opponent) return Result.fail("error.self_duel");
        if (data.activeDuelOf(opponent.id()).isPresent()) return Result.fail("error.in_duel");
        if (data.activeDuelOf(challenger.id()).isPresent()) return Result.fail("error.lobby_gone");
        if (!nearHub.test(challenger.id())) return Result.fail("error.challenger_away", challenger.name());
        if (!nearHub.test(opponent.id())) return Result.fail("error.too_far");
        if (opponent.points() < stake) return Result.fail("error.not_enough", opponent.points());
        if (challenger.points() < stake) return Result.fail("error.target_not_enough", challenger.name(), challenger.points());

        // Everything is checked, so neither debit can fail.
        Duel duel = new Duel(data.nextDuel++, challenger.id(), opponent.id(), stake, System.currentTimeMillis(), Duel.Status.ACTIVE, "");
        PointService.debit(school, challenger, stake, Msg.of("ledger.stake", duel.id(), opponent.name()));
        PointService.debit(school, opponent, stake, Msg.of("ledger.stake", duel.id(), challenger.name()));
        data.duels.add(duel);
        data.lobbies.remove(hub);
        data.lobbies.values().removeIf(l -> l.challenger().equals(opponent.id()));
        data.setDirty();
        school.notify(challenger, Msg.of("note.duel_start", duel.id(), opponent.name(), stake));
        school.notify(opponent, Msg.of("note.duel_start", duel.id(), challenger.name(), stake));
        NeoForge.EVENT_BUS.post(new DuelStartedEvent(school.server(), duel));
        return Result.ok("duel.started", duel.id());
    }

    /** @param judge the player deciding, or null for the server console */
    public static Result settle(School school, int duelId, Duel.Status outcome, @Nullable ServerPlayer judge) {
        return settle(school, duelId, outcome, judge == null ? null : judge.getUUID(),
                judge == null ? "Server" : judge.getGameProfile().getName());
    }

    public static Result settle(School school, int duelId, Duel.Status outcome, @Nullable UUID judge, String judgeName) {
        if (outcome == Duel.Status.ACTIVE) throw new IllegalArgumentException("ACTIVE is not an outcome");
        SchoolData data = school.data();
        Duel duel = data.duels.stream().filter(d -> d.id() == duelId && d.active()).findFirst().orElse(null);
        if (duel == null) return Result.fail("error.no_such_duel", duelId);
        if (judge != null && duel.involves(judge)) return Result.fail("error.own_duel");

        Duel settled = duel.settled(outcome, judgeName);
        data.duels.set(data.duels.indexOf(duel), settled);
        data.trimDuels();
        data.setDirty();

        // Profiles cannot be deleted, so both accounts exist.
        Account a = data.account(duel.a()).orElseThrow(), b = data.account(duel.b()).orElseThrow();
        Result result;
        if (outcome == Duel.Status.REFUNDED) {
            refund(school, duel, a, b);
            refund(school, duel, b, a);
            result = Result.ok("duel.refunded", duelId);
        } else {
            Account winner = outcome == Duel.Status.A_WON ? a : b, loser = winner == a ? b : a;
            long pot = 2L * duel.stake();
            PointService.credit(school, winner, pot, Msg.of("ledger.won", duelId, loser.name()));
            school.notify(winner, Msg.of("note.won", loser.name(), pot));
            school.notify(loser, Msg.of("note.lost", winner.name(), duel.stake()));
            result = Result.ok("duel.settled", duelId, winner.name());
        }
        NeoForge.EVENT_BUS.post(new DuelSettledEvent(school.server(), settled));
        return result;
    }

    private static void refund(School school, Duel duel, Account to, Account other) {
        PointService.credit(school, to, duel.stake(), Msg.of("ledger.refund", duel.id(), other.name()));
        school.notify(to, Msg.of("note.refund", other.name(), duel.stake()));
    }

    /** Removes lobbies nobody joined and tells the challenger. */
    public static void expireLobbies(School school, long now) {
        school.data().lobbies.values().removeIf(lobby -> {
            if (lobby.expiresAt() > now) return false;
            ServerPlayer player = school.server().getPlayerList().getPlayer(lobby.challenger());
            if (player != null) player.displayClientMessage(Msg.of("duel.expired").text(), true);
            return true;
        });
    }
}
