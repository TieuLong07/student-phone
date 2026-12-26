package com.studentphone.client;

import com.studentphone.network.Payloads;
import net.minecraft.client.Minecraft;

/** Client side of the S2C payloads. Runs on the client thread. */
public final class ClientPayloads {
    private ClientPayloads() {}

    public static void phone(Payloads.PhoneState p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof PhoneScreen screen) screen.update(p);
        else if (p.open()) mc.setScreen(new PhoneScreen(p));
    }

    public static void admin(Payloads.AdminState p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof AdminScreen screen) screen.update(p);
        else if (p.open()) mc.setScreen(new AdminScreen(p));
    }

    public static void gymOffer(Payloads.GymOffer p) {
        Minecraft.getInstance().setScreen(new GymScreen(p));
    }

    public static void gymStatus(Payloads.GymStatus p) {
        GymHud.status = p.active() ? p : null;
    }

    public static void popup(Payloads.Popup p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof PhoneScreen) return; // the open phone already shows it
        mc.getToasts().addToast(new PhoneToast(mc.font, p.message().text()));
    }

    public static void feedback(Payloads.Feedback p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof SchoolScreen screen) screen.showFeedback(p.ok(), p.message().text());
        else if (mc.player != null) mc.player.displayClientMessage(p.message().text(), true);
    }

    public static void transferPreview(Payloads.TransferPreview p) {
        if (Minecraft.getInstance().screen instanceof PhoneScreen screen) screen.confirmTransfer(p);
    }

    public static void vending(Payloads.VendingState p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof VendingScreen screen && !p.edit() && screen.shows(p.pos())) screen.update(p);
        else if (mc.screen instanceof VendingEditScreen screen && p.edit() && screen.shows(p.pos())) screen.update(p);
        else if (p.open()) mc.setScreen(p.edit() ? new VendingEditScreen(p) : new VendingScreen(p));
    }

    public static void vendingSelected(Payloads.VendingSelected p) {
        if (Minecraft.getInstance().screen instanceof VendingScreen screen && screen.shows(p.pos())) screen.awaitScan(p.slot());
    }

    public static void hub(Payloads.HubState p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof HubScreen screen && screen.shows(p.pos(), p.mode())) screen.update(p);
        else if (p.open()) mc.setScreen(new HubScreen(p));
    }
}
