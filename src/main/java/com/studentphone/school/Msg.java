package com.studentphone.school;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Arrays;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * A translatable message that can be stored and shown later in each reader's own language.
 * An argument starting with '@' is itself a translation key (used for item names).
 */
public record Msg(String key, List<String> args) {
    public static final Codec<Msg> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("key").forGetter(Msg::key),
            Codec.STRING.listOf().optionalFieldOf("args", List.of()).forGetter(Msg::args)
    ).apply(i, Msg::new));

    public static Msg of(String key, Object... args) {
        return new Msg("studentphone." + key, Arrays.stream(args).map(String::valueOf).toList());
    }

    public MutableComponent text() {
        return Component.translatable(key, args.stream()
                .map(a -> a.startsWith("@") ? Component.translatable(a.substring(1)) : (Object) a).toArray());
    }
}
