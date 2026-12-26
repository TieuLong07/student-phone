package com.studentphone;

import com.studentphone.command.SchoolCommand;
import com.studentphone.network.Views;
import com.studentphone.school.DuelService;
import com.studentphone.school.Msg;
import com.studentphone.school.School;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = StudentPhone.MODID)
final class ServerEvents {
    private ServerEvents() {}

    @SubscribeEvent
    static void onCommands(RegisterCommandsEvent event) {
        SchoolCommand.register(event.getDispatcher());
    }

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        int now = event.getServer().getTickCount();
        if (now % 20 == 0) DuelService.expireLobbies(School.of(event.getServer()), now);
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Views.sendRole(School.of(player), player);
        School.of(player).data().account(player.getUUID()).filter(a -> a.unread() > 0)
                .ifPresent(a -> Views.popup(player, Msg.of("note.unread", a.unread())));
    }
}
