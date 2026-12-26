package com.studentphone.school;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;

/** A student's profile and wallet. Only classes in this package may change it. */
public final class Account {
    static final int KEEP = 50;

    public static final Codec<Account> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(Account::id),
            Codec.STRING.fieldOf("code").forGetter(Account::code),
            Codec.STRING.fieldOf("name").forGetter(Account::name),
            Codec.INT.fieldOf("age").forGetter(Account::age),
            Codec.STRING.fieldOf("grade").forGetter(Account::grade),
            Codec.LONG.fieldOf("points").forGetter(Account::points),
            Codec.LONG.optionalFieldOf("last_check_in", Long.MIN_VALUE).forGetter(a -> a.lastCheckIn),
            Codec.INT.optionalFieldOf("unread", 0).forGetter(Account::unread),
            LedgerEntry.CODEC.listOf().optionalFieldOf("history", List.of()).forGetter(Account::history),
            Note.CODEC.listOf().optionalFieldOf("notes", List.of()).forGetter(Account::notes),
            Codec.LONG.optionalFieldOf("kill_day", Long.MIN_VALUE).forGetter(a -> a.killDay),
            Codec.INT.optionalFieldOf("kill_points", 0).forGetter(a -> a.killPoints)
    ).apply(i, Account::new));

    private final UUID id;
    private final String code;
    String name;
    int age;
    String grade;
    /** Changed by {@link PointService} only. */
    long points;
    /** Epoch day of the last check-in. */
    long lastCheckIn;
    int unread;
    /** Epoch day that {@link #killPoints} counts, and the points earned from defeats on it. */
    long killDay;
    int killPoints;
    private final List<LedgerEntry> history;
    private final List<Note> notes;

    Account(UUID id, String code, String name, int age, String grade, long points, long lastCheckIn, int unread,
            List<LedgerEntry> history, List<Note> notes, long killDay, int killPoints) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.age = age;
        this.grade = grade;
        this.points = points;
        this.lastCheckIn = lastCheckIn;
        this.unread = unread;
        this.killDay = killDay;
        this.killPoints = killPoints;
        this.history = new ArrayList<>(history);
        this.notes = new ArrayList<>(notes);
    }

    public UUID id() { return id; }
    public String code() { return code; }
    public String name() { return name; }
    public int age() { return age; }
    public String grade() { return grade; }
    public long points() { return points; }
    public int unread() { return unread; }
    /** Newest first. */
    public List<LedgerEntry> history() { return List.copyOf(history); }
    /** Newest first. */
    public List<Note> notes() { return List.copyOf(notes); }

    void addHistory(LedgerEntry entry) { addCapped(history, entry); }

    /** Adds to the newest line if it has the same reason, so that a fight does not push out the rest of the history. */
    void mergeHistory(LedgerEntry entry) {
        if (!history.isEmpty() && history.getFirst().reason().equals(entry.reason())) {
            LedgerEntry last = history.removeFirst();
            entry = new LedgerEntry(entry.time(), last.delta() + entry.delta(), entry.balance(), entry.reason());
        }
        addCapped(history, entry);
    }

    void addNote(Note note) {
        addCapped(notes, note);
        unread = Math.min(unread + 1, notes.size());
    }

    private static <T> void addCapped(List<T> list, T value) {
        list.addFirst(value);
        while (list.size() > KEEP) list.removeLast();
    }
}
