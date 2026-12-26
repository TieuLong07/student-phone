package com.studentphone.api;

import com.studentphone.school.Duel;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.Event;

/** Fired on {@code NeoForge.EVENT_BUS} (server side) once both stakes are held and the fight may begin. */
public class DuelStartedEvent extends Event {
    private final MinecraftServer server;
    private final Duel duel;

    public DuelStartedEvent(MinecraftServer server, Duel duel) {
        this.server = server;
        this.duel = duel;
    }

    public MinecraftServer getServer() { return server; }
    /** Player ids are {@code duel.a()} (challenger) and {@code duel.b()} (opponent). */
    public Duel getDuel() { return duel; }
}
