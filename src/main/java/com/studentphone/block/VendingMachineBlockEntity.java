package com.studentphone.block;

import com.studentphone.Config;
import com.studentphone.Registration;
import com.studentphone.school.Account;
import com.studentphone.school.Msg;
import com.studentphone.school.PointService;
import com.studentphone.school.Result;
import com.studentphone.school.School;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import com.studentphone.StudentPhone;

/** Lives in the lower half of the machine. */
public class VendingMachineBlockEntity extends BlockEntity {
    public static final int SLOTS = 12;

    /** What a student picked and has yet to pay for, exactly as it was shown. */
    private record Order(int slot, VendingSlot shown, long expiresAt) {}

    private final List<VendingSlot> slots = new ArrayList<>(Collections.nCopies(SLOTS, VendingSlot.EMPTY));
    /** Not saved: an order lasts seconds and holds no points. */
    private final Map<UUID, Order> orders = new HashMap<>();

    public VendingMachineBlockEntity(BlockPos pos, BlockState state) {
        super(Registration.VENDING_MACHINE_BE.get(), pos, state);
    }

    public List<VendingSlot> slots() { return List.copyOf(slots); }

    public void setSlot(int index, VendingSlot slot) {
        slots.set(index, slot);
        setChanged();
    }

    public Result select(UUID player, int index, long now) {
        if (index < 0 || index >= SLOTS || slots.get(index).isEmpty()) return Result.fail("error.no_item");
        VendingSlot slot = slots.get(index);
        if (!slot.available()) return Result.fail("error.sold_out");
        orders.values().removeIf(o -> o.expiresAt() <= now);
        orders.put(player, new Order(index, slot, now + Config.ORDER_SECONDS.get() * 20L));
        return Result.ok("vending.scan_now", "@" + slot.item().getDescriptionId(), slot.price());
    }

    public boolean hasOrder(UUID player, long now) {
        Order order = orders.get(player);
        return order != null && order.expiresAt() > now;
    }

    /** Pays for the current order with the player's phone. Either everything happens or nothing does. */
    public Result scan(School school, ServerPlayer player, long now) {
        Order order = orders.remove(player.getUUID());
        if (order == null || order.expiresAt() <= now) return Result.fail("error.order_expired");
        Account account = school.data().account(player.getUUID()).orElse(null);
        if (account == null) return Result.fail("error.no_profile");

        VendingSlot slot = slots.get(order.slot()), shown = order.shown();
        if (slot.price() != shown.price() || !ItemStack.matches(slot.item(), shown.item())) return Result.fail("error.product_changed");
        if (!slot.available()) return Result.fail("error.sold_out");
        String itemName = "@" + slot.item().getDescriptionId();
        if (!PointService.debit(school, account, slot.price(), Msg.of("ledger.bought", slot.item().getCount(), itemName)))
            return Result.fail("error.price", slot.price(), account.points());

        setSlot(order.slot(), slot.sold());
        ItemStack goods = slot.item().copy();
        player.getInventory().add(goods);
        if (!goods.isEmpty() && level != null)
            Block.popResourceFromFace(level, worldPosition, getBlockState().getValue(VendingMachineBlock.FACING), goods);
        return Result.ok("vending.paid", slot.price(), account.points());
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("slots", VendingSlot.CODEC.listOf()
                .encodeStart(RegistryOps.create(NbtOps.INSTANCE, registries), slots).getOrThrow());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        Collections.fill(slots, VendingSlot.EMPTY);
        var ops = RegistryOps.create(NbtOps.INSTANCE, registries);
        // Slot by slot, so a product from a removed mod does not wipe the others.
        var list = tag.getList("slots", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(SLOTS, list.size()); i++) {
            int index = i;
            VendingSlot.CODEC.parse(ops, list.get(i))
                    .resultOrPartial(e -> StudentPhone.LOGGER.warn("Vending machine {} slot {}: {}", worldPosition, index, e))
                    .ifPresent(s -> slots.set(index, s));
        }
    }
}
