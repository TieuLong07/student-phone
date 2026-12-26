package com.studentphone.block;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.item.ItemStack;

/** One product. The stack's count is how many items a single purchase gives. Never mutate {@code item}. */
public record VendingSlot(ItemStack item, int price, int stock, boolean infinite) {
    public static final int MAX_PRICE = 1_000_000;
    public static final int MAX_STOCK = 9999;
    public static final VendingSlot EMPTY = new VendingSlot(ItemStack.EMPTY, 1, 0, false);

    public static final Codec<VendingSlot> CODEC = RecordCodecBuilder.create(i -> i.group(
            ItemStack.OPTIONAL_CODEC.fieldOf("item").forGetter(VendingSlot::item),
            Codec.intRange(1, MAX_PRICE).fieldOf("price").forGetter(VendingSlot::price),
            Codec.intRange(0, MAX_STOCK).fieldOf("stock").forGetter(VendingSlot::stock),
            Codec.BOOL.fieldOf("infinite").forGetter(VendingSlot::infinite)
    ).apply(i, VendingSlot::new));

    public boolean isEmpty() { return item.isEmpty(); }

    public boolean available() { return !isEmpty() && (infinite || stock > 0); }

    VendingSlot sold() { return infinite ? this : new VendingSlot(item, price, stock - 1, false); }
}
