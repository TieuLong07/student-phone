package com.studentphone.school;

import java.util.UUID;

/** Carries out what an admin asked for on the tablet. The caller has already checked that they are one. */
public final class AdminService {
    private static final int MAX_AMOUNT = 1_000_000_000;

    private AdminService() {}

    /**
     * @param actor  the admin, who may not decide a duel of their own
     * @param target the student the action is about
     * @param number points for the point actions, the duel id for the duel actions
     */
    public static Result run(School school, UUID actor, String actorName, AdminAction action, UUID target,
                             String name, int age, String grade, int number) {
        switch (action) {
            case A_WINS:
                return DuelService.settle(school, number, Duel.Status.A_WON, actor, actorName);
            case B_WINS:
                return DuelService.settle(school, number, Duel.Status.B_WON, actor, actorName);
            case REFUND:
                return DuelService.settle(school, number, Duel.Status.REFUNDED, actor, actorName);
            case CREATE:
                return StudentService.create(school, target, name, age, grade);
            default:
        }
        Account account = school.data().account(target).orElse(null);
        if (account == null) return Result.fail("error.admin_no_profile");
        boolean points = action == AdminAction.ADD_POINTS || action == AdminAction.REMOVE_POINTS || action == AdminAction.SET_POINTS;
        if (points && (number < (action == AdminAction.SET_POINTS ? 0 : 1) || number > MAX_AMOUNT)) return Result.fail("error.amount");
        return switch (action) {
            case EDIT -> StudentService.edit(school, account, name, age, grade);
            case ADD_POINTS -> PointService.adminAdd(school, account, number);
            case REMOVE_POINTS -> PointService.adminRemove(school, account, number);
            case SET_POINTS -> PointService.adminSet(school, account, number);
            case TEACHER_ON, TEACHER_OFF -> {
                boolean on = action == AdminAction.TEACHER_ON;
                StudentService.setTeacher(school, target, on);
                yield Result.ok(on ? "command.teacher_added" : "command.teacher_removed", account.name());
            }
            default -> throw new IllegalStateException("Not handled here: " + action);
        };
    }
}
