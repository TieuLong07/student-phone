package com.studentphone;

import com.studentphone.block.DuelHubBlock;
import com.studentphone.block.SchoolDoorBlock;
import com.studentphone.block.VendingMachineBlock;
import com.studentphone.block.VendingMachineBlockEntity;
import com.studentphone.item.AdminTabletItem;
import com.studentphone.item.PhoneItem;
import com.studentphone.item.SchoolBlockItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class Registration {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(StudentPhone.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(StudentPhone.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, StudentPhone.MODID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, StudentPhone.MODID);

    public static final DeferredBlock<VendingMachineBlock> VENDING_MACHINE =
            BLOCKS.registerBlock("vending_machine", VendingMachineBlock::new, machine().lightLevel(s -> 7));
    public static final DeferredBlock<DuelHubBlock> DUEL_HUB =
            BLOCKS.registerBlock("duel_hub", DuelHubBlock::new, machine().lightLevel(s -> 5).noOcclusion());

    public static final DeferredBlock<SchoolDoorBlock> GYM_DOOR =
            BLOCKS.registerBlock("gym_door", p -> new SchoolDoorBlock(false, p), machine().noOcclusion());
    public static final DeferredBlock<SchoolDoorBlock> VIP_DOOR =
            BLOCKS.registerBlock("vip_door", p -> new SchoolDoorBlock(true, p), machine().noOcclusion());
    public static final DeferredItem<SchoolBlockItem> GYM_DOOR_ITEM =
            ITEMS.registerItem("gym_door", p -> new SchoolBlockItem(GYM_DOOR.get(), p));
    public static final DeferredItem<SchoolBlockItem> VIP_DOOR_ITEM =
            ITEMS.registerItem("vip_door", p -> new SchoolBlockItem(VIP_DOOR.get(), p));

    public static final DeferredItem<PhoneItem> PHONE =
            ITEMS.registerItem("phone", PhoneItem::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<AdminTabletItem> ADMIN_TABLET =
            ITEMS.registerItem("admin_tablet", AdminTabletItem::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<SchoolBlockItem> VENDING_MACHINE_ITEM =
            ITEMS.registerItem("vending_machine", p -> new SchoolBlockItem(VENDING_MACHINE.get(), p));
    public static final DeferredItem<SchoolBlockItem> DUEL_HUB_ITEM =
            ITEMS.registerItem("duel_hub", p -> new SchoolBlockItem(DUEL_HUB.get(), p));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<VendingMachineBlockEntity>> VENDING_MACHINE_BE =
            BLOCK_ENTITIES.register("vending_machine",
                    () -> BlockEntityType.Builder.of(VendingMachineBlockEntity::new, VENDING_MACHINE.get()).build(null));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.studentphone"))
            .icon(() -> PHONE.get().getDefaultInstance())
            .displayItems((params, out) -> {
                out.accept(PHONE.get());
                out.accept(ADMIN_TABLET.get());
                out.accept(VENDING_MACHINE_ITEM.get());
                out.accept(DUEL_HUB_ITEM.get());
                out.accept(GYM_DOOR_ITEM.get());
                out.accept(VIP_DOOR_ITEM.get());
            }).build());

    private Registration() {}

    /** School property: blast proof and immovable; who may break it is decided in {@code SchoolProperty}. */
    private static BlockBehaviour.Properties machine() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).sound(SoundType.METAL)
                .strength(-1.0F, 3_600_000.0F).pushReaction(PushReaction.BLOCK);
    }

    static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        TABS.register(bus);
    }
}
