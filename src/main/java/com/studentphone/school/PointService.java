package com.studentphone.school;

import com.studentphone.Config;

/** The only place that changes a balance. */
public final class PointService {
    private PointService() {}

    private static void apply(School school, Account account, long delta, Msg reason) {
        long balance = Math.addExact(account.points, delta);
        if (balance < 0) throw new IllegalStateException("Balance of " + account.code() + " would become negative");
        account.points = balance;
        account.addHistory(new LedgerEntry(System.currentTimeMillis(), delta, balance, reason));
        school.data().setDirty();
    }

    static void credit(School school, Account account, long amount, Msg reason) {
        if (amount < 0) throw new IllegalArgumentException("Negative credit");
        if (amount > 0) apply(school, account, amount, reason);
    }

    /** Returns false, changing nothing, if the balance is too small. */
    public static boolean debit(School school, Account account, long amount, Msg reason) {
        if (amount < 0) throw new IllegalArgumentException("Negative debit");
        if (account.points < amount) return false;
        if (amount > 0) apply(school, account, -amount, reason);
        return true;
    }

    /** Checks a transfer without performing it. */
    public static Result checkTransfer(School school, Account from, String toCode, int amount) {
        Account to = school.data().byCode(toCode).orElse(null);
        if (amount <= 0) return Result.fail("error.amount");
        if (to == null) return Result.fail("error.no_such_code", toCode);
        if (to == from) return Result.fail("error.self_transfer");
        if (from.points < amount) return Result.fail("error.not_enough", from.points);
        return Result.ok("transfer.done", amount, to.name());
    }

    public static Result transfer(School school, Account from, String toCode, int amount) {
        Result check = checkTransfer(school, from, toCode, amount);
        if (!check.ok()) return check;
        Account to = school.data().byCode(toCode).orElseThrow();
        debit(school, from, amount, Msg.of("ledger.sent", to.name(), to.code()));
        credit(school, to, amount, Msg.of("ledger.received", from.name(), from.code()));
        school.notify(to, Msg.of("note.received", amount, from.name(), from.code()));
        return check;
    }

    /**
     * Pays for a defeated enemy, up to the daily cap.
     * @param today epoch day, in the server's time zone
     * @return the points actually paid
     */
    public static int killReward(School school, Account account, int amount, long today) {
        if (account.killDay != today) {
            account.killDay = today;
            account.killPoints = 0;
        }
        int cap = Config.KILL_DAILY_CAP.get();
        int paid = cap == 0 ? amount : Math.min(amount, Math.max(0, cap - account.killPoints));
        if (paid <= 0) return 0;
        account.killPoints = Math.addExact(account.killPoints, paid);
        account.points = Math.addExact(account.points, paid);
        account.mergeHistory(new LedgerEntry(System.currentTimeMillis(), paid, account.points, Msg.of("ledger.kill")));
        school.data().setDirty();
        return paid;
    }

    /** One block of training time. The blocks of one visit share a line of history. */
    static boolean payGym(School school, Account account, int amount, Msg reason) {
        if (account.points < amount) return false;
        account.points -= amount;
        account.mergeHistory(new LedgerEntry(System.currentTimeMillis(), -amount, account.points, reason));
        school.data().setDirty();
        return true;
    }

    public static boolean canCheckIn(Account account, long today) {
        return Config.DAILY_CHECK_IN.get() > 0 && account.lastCheckIn < today;
    }

    /** @param today epoch day, in the server's time zone */
    public static Result checkIn(School school, Account account, long today) {
        if (!canCheckIn(account, today)) return Result.fail("error.checked_in");
        int reward = Config.DAILY_CHECK_IN.get();
        account.lastCheckIn = today;
        credit(school, account, reward, Msg.of("ledger.check_in"));
        return Result.ok("checkin.done", reward);
    }

    public static Result adminAdd(School school, Account account, int amount) {
        credit(school, account, amount, Msg.of("ledger.school"));
        school.notify(account, Msg.of("note.school_add", amount));
        return Result.ok("command.points", account.name(), account.points);
    }

    public static Result adminRemove(School school, Account account, int amount) {
        if (!debit(school, account, amount, Msg.of("ledger.school"))) return Result.fail("error.target_not_enough", account.name(), account.points);
        school.notify(account, Msg.of("note.school_remove", amount));
        return Result.ok("command.points", account.name(), account.points);
    }

    public static Result adminSet(School school, Account account, int value) {
        if (value != account.points) {
            apply(school, account, value - account.points, Msg.of("ledger.school"));
            school.notify(account, Msg.of("note.school_set", value));
        }
        return Result.ok("command.points", account.name(), account.points);
    }
}
