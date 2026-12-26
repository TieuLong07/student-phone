package com.studentphone.school;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** A phone notification. {@code time} is epoch milliseconds. */
public record Note(long time, Msg message) {
    public static final Codec<Note> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.fieldOf("time").forGetter(Note::time),
            Msg.CODEC.fieldOf("message").forGetter(Note::message)
    ).apply(i, Note::new));
}
