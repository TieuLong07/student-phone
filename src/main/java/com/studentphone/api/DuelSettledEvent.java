package com.studentphone.api;

import com.studentphone.school.Duel;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.Event;

/** Fired on {@code NeoForge.EVENT_BUS} (server side) after the points have been paid out or refunded. */
public class DuelSettledEvent extends Event {
    private final MinecraftServer server;
    private final Duel duel;

    public DuelSettledEvent(MinecraftServer server, Duel duel) {
        this.server = server;
        this.duel = duel;
    }

    public MinecraftServer getServer() { return server; }
    /** {@code duel.status()} is the outcome. */
    public Duel getDuel() { return duel; }
}
