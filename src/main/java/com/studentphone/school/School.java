package com.studentphone.school;

import com.studentphone.network.Views;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** The school's data together with the server it runs on. All use is on the server thread. */
public record School(MinecraftServer server, SchoolData data) {
    public static final int ADMIN_LEVEL = 2;

    public static School of(MinecraftServer server) {
        return new School(server, SchoolData.get(server));
    }

    public static School of(ServerPlayer player) {
        return of(player.server);
    }

    /** On a client, what the server last said about the local player. Needed to predict breaking a machine. */
    public static boolean clientAdmin;

    /** A server operator or a registered admin. */
    public static boolean isAdmin(Player player) {
        if (player.hasPermissions(ADMIN_LEVEL)) return true;
        return player instanceof ServerPlayer sp ? of(sp).data.isRegisteredAdmin(sp.getUUID()) : clientAdmin;
    }

    public static boolean isAdmin(CommandSourceStack source) {
        return source.hasPermission(ADMIN_LEVEL)
                || source.getPlayer() != null && of(source.getServer()).data.isRegisteredAdmin(source.getPlayer().getUUID());
    }

    public boolean isSchoolAdmin(ServerPlayer player) {
        return player.hasPermissions(ADMIN_LEVEL) || data.isRegisteredAdmin(player.getUUID());
    }

    public boolean isStaff(ServerPlayer player) {
        return isSchoolAdmin(player) || data.isTeacher(player.getUUID());
    }

    public static boolean isStaff(CommandSourceStack source) {
        return isAdmin(source)
                || source.getPlayer() != null && of(source.getServer()).data.isTeacher(source.getPlayer().getUUID());
    }

    /** Stores a notification and, if the student is online, shows it right away. */
    void notify(Account account, Msg message) {
        account.addNote(new Note(System.currentTimeMillis(), message));
        data.setDirty();
        ServerPlayer player = server.getPlayerList().getPlayer(account.id());
        if (player != null) Views.pushNotification(this, player, message);
    }


    public void markRead(Account account) {
        if (account.unread != 0) {
            account.unread = 0;
            data.setDirty();
        }
    }
}
