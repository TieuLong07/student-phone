package com.studentphone.school;

import com.studentphone.Config;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

/** Profiles, entered by the school only. */
public final class StudentService {
    // Letters of any language plus common separators. Also keeps '@' and '§' out of messages.
    private static final Pattern NAME = Pattern.compile("[\\p{L}\\p{M}][\\p{L}\\p{M}\\p{N} .'-]{0,39}");
    private static final Pattern GRADE = Pattern.compile("[\\p{L}\\p{M}\\p{N}][\\p{L}\\p{M}\\p{N} ./-]{0,15}");

    private StudentService() {}

    private static Result validate(String name, int age, String grade) {
        if (!NAME.matcher(name).matches()) return Result.fail("error.name");
        if (age < 3 || age > 120) return Result.fail("error.age");
        if (!GRADE.matcher(grade).matches()) return Result.fail("error.grade");
        return null;
    }

    public static Result create(School school, UUID player, String rawName, int age, String rawGrade) {
        SchoolData data = school.data();
        String name = rawName.strip(), grade = rawGrade.strip();
        Account existing = data.account(player).orElse(null);
        if (existing != null) return Result.fail("error.profile_exists", existing.name(), existing.code());
        Result invalid = validate(name, age, grade);
        if (invalid != null) return invalid;

        String code = String.format(Locale.ROOT, "%s%02d%04d",
                Config.CODE_PREFIX.get().toUpperCase(Locale.ROOT), LocalDate.now().getYear() % 100, data.nextStudent++);
        Account account = new Account(player, code, name, age, grade, 0, Long.MIN_VALUE, 0, List.of(), List.of(), Long.MIN_VALUE, 0);
        data.put(account);
        data.setDirty();
        PointService.credit(school, account, Config.STARTING_POINTS.get(), Msg.of("ledger.starting"));
        school.notify(account, Msg.of("note.welcome", name, code));
        return Result.ok("command.created", name, code);
    }

    public static Result edit(School school, Account account, String rawName, int age, String rawGrade) {
        String name = rawName.strip(), grade = rawGrade.strip();
        Result invalid = validate(name, age, grade);
        if (invalid != null) return invalid;
        account.name = name;
        account.age = age;
        account.grade = grade;
        school.data().setDirty();
        school.notify(account, Msg.of("note.profile_changed"));
        return Result.ok("command.edited", name, account.code());
    }

    /** Returns false if nothing changed. */
    public static boolean setAdmin(School school, UUID player, boolean admin) {
        boolean changed = admin ? school.data().admins.add(player) : school.data().admins.remove(player);
        if (changed) school.data().setDirty();
        return changed;
    }

    /** Returns false if nothing changed. */
    public static boolean setTeacher(School school, UUID player, boolean teacher) {
        boolean changed = teacher ? school.data().teachers.add(player) : school.data().teachers.remove(player);
        if (changed) school.data().setDirty();
        return changed;
    }
}
