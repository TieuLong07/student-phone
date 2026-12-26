package com.studentphone.school;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.util.StringRepresentable;

/** A challenge whose stakes have been collected. Immutable; settling replaces it. */
public record Duel(int id, UUID a, UUID b, int stake, long startedAt, Status status, String judge) {
    public enum Status implements StringRepresentable {
        ACTIVE, A_WON, B_WON, REFUNDED;

        public static final Codec<Status> CODEC = StringRepresentable.fromEnum(Status::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static final Codec<Duel> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("id").forGetter(Duel::id),
            UUIDUtil.CODEC.fieldOf("a").forGetter(Duel::a),
            UUIDUtil.CODEC.fieldOf("b").forGetter(Duel::b),
            Codec.INT.fieldOf("stake").forGetter(Duel::stake),
            Codec.LONG.fieldOf("started_at").forGetter(Duel::startedAt),
            Status.CODEC.fieldOf("status").forGetter(Duel::status),
            Codec.STRING.optionalFieldOf("judge", "").forGetter(Duel::judge)
    ).apply(i, Duel::new));

    public boolean active() { return status == Status.ACTIVE; }

    public boolean involves(UUID player) { return a.equals(player) || b.equals(player); }

    Duel settled(Status result, String judgeName) {
        return new Duel(id, a, b, stake, startedAt, result, judgeName);
    }
}
