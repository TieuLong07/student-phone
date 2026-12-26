package com.studentphone.school;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** One line of a wallet's history. {@code time} is epoch milliseconds. */
public record LedgerEntry(long time, long delta, long balance, Msg reason) {
    public static final Codec<LedgerEntry> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.fieldOf("time").forGetter(LedgerEntry::time),
            Codec.LONG.fieldOf("delta").forGetter(LedgerEntry::delta),
            Codec.LONG.fieldOf("balance").forGetter(LedgerEntry::balance),
            Msg.CODEC.fieldOf("reason").forGetter(LedgerEntry::reason)
    ).apply(i, LedgerEntry::new));
}
