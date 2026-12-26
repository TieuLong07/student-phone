package com.studentphone.school;

/** Outcome of an action, with the message to show the person who asked for it. */
public record Result(boolean ok, Msg message) {
    public static Result ok(String key, Object... args) {
        return new Result(true, Msg.of(key, args));
    }

    public static Result fail(String key, Object... args) {
        return new Result(false, Msg.of(key, args));
    }
}
