package com.studentphone.network;

import com.studentphone.Registration;
import com.studentphone.block.GymDoors;
import com.studentphone.block.VendingMachineBlockEntity;
import com.studentphone.block.VendingSlot;
import com.studentphone.client.ClientPayloads;
import com.studentphone.school.Account;
import com.studentphone.school.AdminAction;
import com.studentphone.school.AdminService;
import com.studentphone.school.Duel;
import com.studentphone.school.DuelService;
import com.studentphone.school.GymService;
import com.studentphone.school.PointService;
import com.studentphone.school.Result;
import com.studentphone.school.School;
import com.studentphone.school.SchoolData;
import java.time.LocalDate;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.jetbrains.annotations.Nullable;

/** Registers payloads and handles what clients ask for. Handlers run on the server thread and trust nothing. */
public final class Network {
    private Network() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar r = event.registrar("1");
        r.playToClient(Payloads.PhoneState.KIND.type(), Payloads.PhoneState.KIND.codec(), (p, c) -> ClientPayloads.phone(p));
        r.playToClient(Payloads.Popup.KIND.type(), Payloads.Popup.KIND.codec(), (p, c) -> ClientPayloads.popup(p));
        r.playToClient(Payloads.Feedback.KIND.type(), Payloads.Feedback.KIND.codec(), (p, c) -> ClientPayloads.feedback(p));
        r.playToClient(Payloads.TransferPreview.KIND.type(), Payloads.TransferPreview.KIND.codec(), (p, c) -> ClientPayloads.transferPreview(p));
        r.playToClient(Payloads.VendingState.KIND.type(), Payloads.VendingState.KIND.codec(), (p, c) -> ClientPayloads.vending(p));
        r.playToClient(Payloads.VendingSelected.KIND.type(), Payloads.VendingSelected.KIND.codec(), (p, c) -> ClientPayloads.vendingSelected(p));
        r.playToClient(Payloads.HubState.KIND.type(), Payloads.HubState.KIND.codec(), (p, c) -> ClientPayloads.hub(p));

        r.playToClient(Payloads.AdminState.KIND.type(), Payloads.AdminState.KIND.codec(), (p, c) -> ClientPayloads.admin(p));
        r.playToClient(Payloads.Role.KIND.type(), Payloads.Role.KIND.codec(), (p, c) -> School.clientAdmin = p.admin());

        r.playToClient(Payloads.GymOffer.KIND.type(), Payloads.GymOffer.KIND.codec(), (p, c) -> ClientPayloads.gymOffer(p));
        r.playToClient(Payloads.GymStatus.KIND.type(), Payloads.GymStatus.KIND.codec(), (p, c) -> ClientPayloads.gymStatus(p));
        toServer(r, Payloads.GymEnter.KIND, Network::gymEnter);
        toServer(r, Payloads.DoorEdit.KIND, Network::doorEdit);
        toServer(r, Payloads.AdminDo.KIND, Network::adminDo);
        toServer(r, Payloads.CheckIn.KIND, Network::checkIn);
        toServer(r, Payloads.ReadNotes.KIND, Network::readNotes);
        toServer(r, Payloads.Transfer.KIND, Network::transfer);
        toServer(r, Payloads.VendingSelect.KIND, Network::vendingSelect);
        toServer(r, Payloads.VendingEdit.KIND, Network::vendingEdit);
        toServer(r, Payloads.HubOpen.KIND, Network::hubOpen);
        toServer(r, Payloads.HubWithdraw.KIND, Network::hubWithdraw);
        toServer(r, Payloads.HubAccept.KIND, Network::hubAccept);
        toServer(r, Payloads.HubJudge.KIND, Network::hubJudge);
    }

    private static <T extends CustomPacketPayload> void toServer(PayloadRegistrar r, Payloads.Kind<T> kind, BiConsumer<ServerPlayer, T> handler) {
        r.playToServer(kind.type(), kind.codec(), (payload, context) -> {
            if (context.player() instanceof ServerPlayer player && player.isAlive()) handler.accept(player, payload);
        });
    }

    /** The player's account, if they are holding a phone. */
    private static @Nullable Account phoneUser(ServerPlayer player) {
        if (!player.isHolding(Registration.PHONE.get())) return null;
        return School.of(player).data().account(player.getUUID()).orElse(null);
    }

    // ---- phone ----

    private static void checkIn(ServerPlayer player, Payloads.CheckIn p) {
        Account account = phoneUser(player);
        if (account == null) return;
        School school = School.of(player);
        Views.feedback(player, PointService.checkIn(school, account, LocalDate.now().toEpochDay()));
        Views.sendPhone(school, player, false);
    }

    private static void readNotes(ServerPlayer player, Payloads.ReadNotes p) {
        Account account = phoneUser(player);
        if (account != null) School.of(player).markRead(account);
    }

    private static void transfer(ServerPlayer player, Payloads.Transfer p) {
        Account account = phoneUser(player);
        if (account == null) return;
        School school = School.of(player);
        if (p.confirmed()) {
            Views.feedback(player, PointService.transfer(school, account, p.code(), p.amount()));
            Views.sendPhone(school, player, false);
            return;
        }
        Result check = PointService.checkTransfer(school, account, p.code(), p.amount());
        if (check.ok()) Views.transferPreview(player, school.data().byCode(p.code()).orElseThrow(), p.amount());
        else Views.feedback(player, check);
    }

    // ---- admin tablet ----

    private static void adminDo(ServerPlayer player, Payloads.AdminDo p) {
        School school = School.of(player);
        if (!player.isHolding(Registration.ADMIN_TABLET.get()) || !school.isSchoolAdmin(player)) return;
        ServerPlayer target = player.server.getPlayerList().getPlayer(p.target());
        Result result;
        if (p.action() == AdminAction.GIVE_PHONE) {
            if (target == null) {
                result = Result.fail("error.offline");
            } else {
                ItemStack phone = new ItemStack(Registration.PHONE.get());
                if (!target.getInventory().add(phone)) target.drop(phone, false);
                result = Result.ok("admin.phone_given", target.getGameProfile().getName());
            }
        } else if (p.action() == AdminAction.CREATE && target == null) {
            result = Result.fail("error.offline");
        } else {
            result = AdminService.run(school, player.getUUID(), player.getGameProfile().getName(),
                    p.action(), p.target(), p.name(), p.age(), p.grade(), p.number());
            // A new teacher gets the /school commands right away.
            if (target != null && (p.action() == AdminAction.TEACHER_ON || p.action() == AdminAction.TEACHER_OFF))
                player.server.getCommands().sendCommands(target);
        }
        Views.feedback(player, result);
        Views.sendAdmin(school, player, false);
    }

    private static void doorEdit(ServerPlayer player, Payloads.DoorEdit p) {
        School school = School.of(player);
        if (!player.isHolding(Registration.ADMIN_TABLET.get()) || !school.isSchoolAdmin(player)) return;
        Views.feedback(player, p.member().isPresent() ? GymService.toggleMember(school, p.door(), p.member().get())
                : GymService.editDoor(school, p.door(), p.name(), p.price(), p.minutes()));
        Views.sendAdmin(school, player, false);
    }

    private static void gymEnter(ServerPlayer player, Payloads.GymEnter p) {
        if (player.canInteractWithBlock(p.pos(), 4)) GymDoors.enter(School.of(player), player, p.pos());
    }

    // ---- vending machine ----

    private static @Nullable VendingMachineBlockEntity machine(ServerPlayer player, BlockPos pos) {
        // The reach check comes first, so a client cannot make the server load far away chunks.
        return player.canInteractWithBlock(pos, 4) && player.level().getBlockEntity(pos) instanceof VendingMachineBlockEntity m ? m : null;
    }

    private static void vendingSelect(ServerPlayer player, Payloads.VendingSelect p) {
        VendingMachineBlockEntity machine = machine(player, p.pos());
        if (machine == null) return;
        Result result = machine.select(player.getUUID(), p.slot(), player.server.getTickCount());
        Views.feedback(player, result);
        if (result.ok()) Views.vendingSelected(player, p.pos(), p.slot());
        else Views.sendVending(School.of(player), player, machine, false, false);
    }

    private static void vendingEdit(ServerPlayer player, Payloads.VendingEdit p) {
        VendingMachineBlockEntity machine = machine(player, p.pos());
        School school = School.of(player);
        if (machine == null || !school.isStaff(player) || p.slot() < 0 || p.slot() >= VendingMachineBlockEntity.SLOTS) return;
        if (p.source() == Payloads.VendingEdit.CLEAR) {
            machine.setSlot(p.slot(), VendingSlot.EMPTY);
            Views.feedback(player, Result.ok("vending.cleared"));
        } else {
            ItemStack item = p.source() == Payloads.VendingEdit.KEEP ? machine.slots().get(p.slot()).item()
                    : p.source() >= 0 && p.source() < player.getInventory().items.size() ? player.getInventory().getItem(p.source()).copy()
                    : ItemStack.EMPTY;
            if (item.isEmpty()) {
                Views.feedback(player, Result.fail("error.pick_item"));
            } else if (p.price() < 1 || p.price() > VendingSlot.MAX_PRICE || p.stock() < 0 || p.stock() > VendingSlot.MAX_STOCK) {
                Views.feedback(player, Result.fail("error.price_or_stock", VendingSlot.MAX_PRICE, VendingSlot.MAX_STOCK));
            } else {
                machine.setSlot(p.slot(), new VendingSlot(item, p.price(), p.stock(), p.infinite()));
                Views.feedback(player, Result.ok("vending.saved"));
            }
        }
        Views.sendVending(school, player, machine, true, false);
    }

    // ---- duel hub ----

    private static boolean atHub(ServerPlayer player, BlockPos pos) {
        return player.canInteractWithBlock(pos, 4) && player.level().getBlockState(pos).is(Registration.DUEL_HUB);
    }

    private static GlobalPos global(ServerPlayer player, BlockPos pos) {
        return GlobalPos.of(player.level().dimension(), pos);
    }

    private static void hubOpen(ServerPlayer player, Payloads.HubOpen p) {
        Account account = phoneUser(player);
        if (account == null || !atHub(player, p.pos())) return;
        School school = School.of(player);
        Views.feedback(player, DuelService.open(school, global(player, p.pos()), account, p.stake(), player.server.getTickCount()));
        Views.sendHub(school, player, p.pos(), Payloads.HubMode.REGISTER, false);
    }

    private static void hubWithdraw(ServerPlayer player, Payloads.HubWithdraw p) {
        School school = School.of(player);
        school.data().account(player.getUUID()).ifPresent(a -> DuelService.withdraw(school, global(player, p.pos()), a));
        Views.sendHub(school, player, p.pos(), Payloads.HubMode.REGISTER, false);
    }

    private static void hubAccept(ServerPlayer player, Payloads.HubAccept p) {
        Account account = phoneUser(player);
        if (account == null || !atHub(player, p.pos())) return;
        School school = School.of(player);
        GlobalPos hub = global(player, p.pos());
        long now = player.server.getTickCount();
        UUID challenger = DuelService.lobby(school, hub, now).map(SchoolData.Lobby::challenger).orElse(null);
        Result result = DuelService.accept(school, hub, account, p.challengerCode(), p.stake(), id -> isNear(school, id, hub), now);
        Views.feedback(player, result);
        Views.sendHub(school, player, p.pos(), Payloads.HubMode.REGISTER, false);
        if (!result.ok()) return;
        player.level().playSound(null, p.pos(), SoundEvents.RAID_HORN.value(), SoundSource.BLOCKS, 8F, 1.2F);
        ServerPlayer other = challenger == null ? null : player.server.getPlayerList().getPlayer(challenger);
        if (other != null) Views.sendHub(school, other, p.pos(), Payloads.HubMode.REGISTER, false);
    }

    private static boolean isNear(School school, UUID id, GlobalPos hub) {
        ServerPlayer player = school.server().getPlayerList().getPlayer(id);
        return player != null && player.isAlive() && player.level().dimension() == hub.dimension()
                && player.position().closerThan(Vec3.atCenterOf(hub.pos()), DuelService.HUB_RANGE);
    }

    private static void hubJudge(ServerPlayer player, Payloads.HubJudge p) {
        School school = School.of(player);
        if (!school.isStaff(player) || !atHub(player, p.pos()) || p.outcome() == Duel.Status.ACTIVE) return;
        Views.feedback(player, DuelService.settle(school, p.duel(), p.outcome(), player));
        Views.sendHub(school, player, p.pos(), Payloads.HubMode.JUDGE, false);
    }
}
