package com.studentphone.school;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;

/**
 * A school door, identified by its lower half. A training room door charges {@code price} points per {@code minutes}
 * in-game minutes; a VIP door only lets its members in.
 */
public record Door(GlobalPos pos, boolean vip, int number, String name, int price, int minutes, List<UUID> members) {
    public static final Codec<Door> CODEC = RecordCodecBuilder.create(i -> i.group(
            GlobalPos.CODEC.fieldOf("pos").forGetter(Door::pos),
            Codec.BOOL.fieldOf("vip").forGetter(Door::vip),
            Codec.INT.fieldOf("number").forGetter(Door::number),
            Codec.STRING.fieldOf("name").forGetter(Door::name),
            Codec.INT.fieldOf("price").forGetter(Door::price),
            Codec.INT.fieldOf("minutes").forGetter(Door::minutes),
            UUIDUtil.CODEC.listOf().fieldOf("members").forGetter(Door::members)
    ).apply(i, Door::new));
}
