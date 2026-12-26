package com.studentphone.school;

import com.studentphone.Config;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.GlobalPos;
import org.jetbrains.annotations.Nullable;

/** School doors and the billing of training rooms. {@code now} is always the server tick count. */
public final class GymService {
    /** Warn when the balance covers less than this much more training: one real minute. */
    public static final long WARN_TICKS = 20 * 60;

    private GymService() {}

    /** One student's stay in a training room. */
    public static final class Session {
        private final int number, price, minutes;
        private final GlobalPos door;
        private final String room;
        private final long start;
        private final double ticksPerMinute;
        private long paidBlocks, spent;
        private boolean warned;

        private Session(int number, Door door, long start, double ticksPerMinute) {
            this.number = number;
            this.door = door.pos();
            this.room = door.name();
            this.price = door.price();
            this.minutes = door.minutes();
            this.start = start;
            this.ticksPerMinute = ticksPerMinute;
        }

        public GlobalPos door() { return door; }
        public String room() { return room; }
        public int price() { return price; }
        public int minutes() { return minutes; }
        public long spent() { return spent; }
        /** In-game minutes since the scan. */
        public long elapsed(long now) { return (long) ((now - start) / ticksPerMinute); }
        private long blockTicks() { return Math.max(1, Math.round(minutes * ticksPerMinute)); }
    }

    public enum Charge { NOTHING, PAID, LOW, OUT_OF_POINTS }

    // ---- doors ----

    /** The settings of the door at this place, created with the defaults the first time. */
    public static Door door(School school, GlobalPos pos, boolean vip) {
        Door door = school.data().doors.get(pos);
        if (door != null && door.vip() == vip) return door;
        int number = school.data().doors.values().stream().mapToInt(Door::number).max().orElse(0) + 1;
        door = new Door(pos, vip, number, (vip ? "VIP " : "Phòng tập ") + number,
                Config.GYM_PRICE.get(), Config.GYM_MINUTES.get(), List.of());
        school.data().doors.put(pos, door);
        school.data().setDirty();
        return door;
    }

    public static void removeDoor(School school, GlobalPos pos) {
        if (school.data().doors.remove(pos) != null) school.data().setDirty();
    }

    public static Result editDoor(School school, GlobalPos pos, String rawName, int price, int minutes) {
        Door door = school.data().doors.get(pos);
        if (door == null) return Result.fail("error.no_door");
        String name = rawName.strip();
        if (name.isEmpty() || name.length() > 24 || name.startsWith("@")) return Result.fail("error.door_name");
        if (price < 1 || price > 1_000_000 || minutes < 1 || minutes > 1440) return Result.fail("error.door_price");
        school.data().doors.put(pos, new Door(pos, door.vip(), door.number(), name, price, minutes, door.members()));
        school.data().setDirty();
        return Result.ok("door.saved", name);
    }

    public static Result toggleMember(School school, GlobalPos pos, UUID student) {
        Door door = school.data().doors.get(pos);
        Account account = school.data().account(student).orElse(null);
        if (door == null) return Result.fail("error.no_door");
        if (account == null) return Result.fail("error.admin_no_profile");
        List<UUID> members = new ArrayList<>(door.members());
        boolean added = !members.remove(student);
        if (added) members.add(student);
        school.data().doors.put(pos, new Door(pos, door.vip(), door.number(), door.name(), door.price(), door.minutes(), List.copyOf(members)));
        school.data().setDirty();
        return Result.ok(added ? "door.member_added" : "door.member_removed", account.name(), door.name());
    }

    // ---- training visits ----

    /** Checks whether a student may start training here, without starting. */
    public static Result check(School school, Door door, Account account) {
        if (school.data().sessions.containsKey(account.id())) return Result.fail("error.in_gym");
        if (account.points() < door.price()) return Result.fail("error.price", door.price(), account.points());
        return Result.ok("gym.welcome", door.name());
    }

    /** @param ticksPerMinute server ticks in one in-game minute */
    public static Result start(School school, Door door, Account account, long now, double ticksPerMinute) {
        Result check = check(school, door, account);
        if (check.ok()) school.data().sessions.put(account.id(), new Session(school.data().nextSession++, door, now, ticksPerMinute));
        return check;
    }

    /** Charges every completed block of time. {@code LOW} is reported once. */
    public static Charge charge(School school, Account account, long now) {
        Session s = school.data().sessions.get(account.id());
        if (s == null) return Charge.NOTHING;
        long block = s.blockTicks(), due = (now - s.start) / block;
        Charge result = Charge.NOTHING;
        while (s.paidBlocks < due) {
            if (!PointService.payGym(school, account, s.price, Msg.of("ledger.gym", s.room, s.number))) return Charge.OUT_OF_POINTS;
            s.paidBlocks++;
            s.spent += s.price;
            result = Charge.PAID;
            // Nothing left for another block: the visit ends here, so no time is given away.
            if (account.points() < s.price) return Charge.OUT_OF_POINTS;
        }
        if (!s.warned && account.points() / s.price * block - (now - s.start) % block <= WARN_TICKS) {
            s.warned = true;
            return Charge.LOW;
        }
        return result;
    }

    /** Ends the visit, if any. The unfinished block is free. */
    public static @Nullable Session end(School school, Account account, long now) {
        Session s = school.data().sessions.remove(account.id());
        if (s != null) school.notify(account, Msg.of("note.gym_end", s.room, s.elapsed(now), s.spent));
        return s;
    }
}
