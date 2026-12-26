package com.studentphone.test;

import com.studentphone.StudentPhone;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/** Dev clients have no Minecraft account, so worlds they open to LAN must not ask for one. Not in the jar. */
@EventBusSubscriber(modid = StudentPhone.MODID)
final class DevLan {
    private DevLan() {}

    @SubscribeEvent
    static void onStarted(ServerStartedEvent event) {
        if (!event.getServer().isDedicatedServer()) event.getServer().setUsesAuthentication(false);
    }
}
