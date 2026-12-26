package com.studentphone.block;

import com.studentphone.Registration;
import com.studentphone.StudentPhone;
import com.studentphone.school.Msg;
import com.studentphone.school.School;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Machines belong to the school: only admins may break them, even in creative mode. */
@EventBusSubscriber(modid = StudentPhone.MODID)
public final class SchoolProperty {
    private SchoolProperty() {}

    static float destroyProgress(Player player) {
        return School.isAdmin(player) ? 0.05F : 0F;
    }

    @SubscribeEvent
    static void onBreak(BlockEvent.BreakEvent event) {
        BlockState state = event.getState();
        if (!state.is(Registration.VENDING_MACHINE) && !state.is(Registration.DUEL_HUB) && !(state.getBlock() instanceof SchoolDoorBlock)) return;
        if (School.isAdmin(event.getPlayer())) return;
        event.setCanceled(true);
        event.getPlayer().displayClientMessage(Msg.of("error.school_property").text(), true);
    }
}
