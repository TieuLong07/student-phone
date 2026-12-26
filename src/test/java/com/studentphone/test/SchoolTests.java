package com.studentphone.test;

import com.mojang.authlib.GameProfile;
import com.studentphone.Config;
import com.studentphone.KillRewards;
import com.studentphone.Registration;
import com.studentphone.StudentPhone;
import com.studentphone.block.GymDoors;
import com.studentphone.block.SchoolDoorBlock;
import com.studentphone.block.VendingMachineBlock;
import com.studentphone.school.Door;
import com.studentphone.school.GymService;
import net.minecraft.world.level.block.state.BlockState;
import com.studentphone.block.VendingMachineBlockEntity;
import com.studentphone.block.VendingSlot;
import com.studentphone.school.Account;
import com.studentphone.school.AdminAction;
import com.studentphone.school.AdminService;
import com.studentphone.school.Duel;
import com.studentphone.school.DuelService;
import com.studentphone.school.PointService;
import com.studentphone.school.Result;
import com.studentphone.school.School;
import com.studentphone.school.SchoolData;
import com.studentphone.school.StudentService;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(StudentPhone.MODID)
@PrefixGameTestTemplate(false)
public class SchoolTests {
    private static final String EMPTY = "empty";
    private static final BlockPos POS = new BlockPos(2, 1, 2);

    /** A school of its own per test, so tests cannot influence each other. */
    private static School school(GameTestHelper h) {
        return new School(h.getLevel().getServer(), new SchoolData());
    }

    private static Account student(School school, String name) {
        return student(school, UUID.randomUUID(), name);
    }

    private static Account student(School school, UUID id, String name) {
        Result r = StudentService.create(school, id, name, 16, "10A1");
        if (!r.ok()) throw new IllegalStateException(r.message().key());
        return school.data().account(id).orElseThrow();
    }

    private static void ok(GameTestHelper h, Result r) {
        h.assertTrue(r.ok(), "expected success, got " + r.message().key());
    }

    private static void fails(GameTestHelper h, Result r, String key) {
        h.assertTrue(!r.ok() && r.message().key().equals("studentphone.error." + key), "expected " + key + ", got " + r.message().key());
    }

    private static void points(GameTestHelper h, Account a, long expected) {
        h.assertValueEqual(a.points(), expected, "points of " + a.name());
    }

    private static GlobalPos hub(GameTestHelper h, int n) {
        return GlobalPos.of(h.getLevel().dimension(), new BlockPos(n, 0, 0));
    }

    private static int start(GameTestHelper h, School s, Account a, Account b, int stake) {
        ok(h, DuelService.open(s, hub(h, 1), a, stake, 0));
        ok(h, DuelService.accept(s, hub(h, 1), b, a.code(), stake, id -> true, 1));
        return s.data().activeDuelOf(a.id()).orElseThrow().id();
    }

    @GameTest(template = EMPTY)
    public static void profiles(GameTestHelper h) {
        School s = school(h);
        Account a = student(s, "Nguyễn Văn Ánh");
        points(h, a, Config.STARTING_POINTS.get());
        h.assertTrue(a.code().matches("HV\\d{6}"), "code " + a.code());
        h.assertFalse(a.code().equals(student(s, "Bình").code()), "codes must be unique");
        fails(h, StudentService.create(s, a.id(), "Lần Hai", 16, "10"), "profile_exists");
        fails(h, StudentService.create(s, UUID.randomUUID(), "@item.key", 16, "10"), "name");
        fails(h, StudentService.create(s, UUID.randomUUID(), "An", 2, "10"), "age");
        fails(h, StudentService.create(s, UUID.randomUUID(), "An", 16, "§c10"), "grade");
        ok(h, StudentService.edit(s, a, "Ánh", 17, "11A2"));
        h.assertTrue(a.name().equals("Ánh") && a.age() == 17 && a.grade().equals("11A2"), "edited");
        h.succeed();
    }

    @GameTest(template = EMPTY)
    public static void killRewards(GameTestHelper h) {
        School s = school(h);
        Account a = student(s, "An");
        int cap = Config.KILL_DAILY_CAP.get();
        h.assertValueEqual(KillRewards.reward("zaku:zeon_pilot", Config.KILL_REWARDS.get()), 10, "pilot reward");
        h.assertValueEqual(KillRewards.reward("minecraft:pig", Config.KILL_REWARDS.get()), 0, "unlisted");
        int lines = a.history().size();
        h.assertValueEqual(PointService.killReward(s, a, 5, 100), 5, "paid");
        h.assertValueEqual(PointService.killReward(s, a, 10, 100), 10, "paid");
        h.assertValueEqual(a.history().size(), lines + 1, "defeats share one line");
        h.assertValueEqual(a.history().getFirst().delta(), 15L, "summed");
        h.assertValueEqual(PointService.killReward(s, a, cap, 100), cap - 15, "capped");
        h.assertValueEqual(PointService.killReward(s, a, 5, 100), 0, "cap reached");
        h.assertValueEqual(PointService.killReward(s, a, 5, 101), 5, "new day");
        points(h, a, Config.STARTING_POINTS.get() + cap + 5);
        h.succeed();
    }

    @GameTest(template = EMPTY)
    public static void adminTablet(GameTestHelper h) {
        School s = school(h);
        UUID boss = UUID.randomUUID(), id = UUID.randomUUID();
        h.assertTrue(StudentService.setAdmin(s, boss, true) && s.data().isRegisteredAdmin(boss), "registered");
        SchoolData reloaded = SchoolData.load(s.data().save(new CompoundTag(), h.getLevel().registryAccess()), h.getLevel().registryAccess());
        h.assertTrue(reloaded.isRegisteredAdmin(boss), "admins are saved");
        fails(h, run(s, boss, AdminAction.ADD_POINTS, id, 5), "admin_no_profile");
        ok(h, run(s, boss, AdminAction.CREATE, id, 0));
        Account a = s.data().account(id).orElseThrow();
        long start = a.points();
        ok(h, run(s, boss, AdminAction.ADD_POINTS, id, 50));
        ok(h, run(s, boss, AdminAction.REMOVE_POINTS, id, 20));
        points(h, a, start + 30);
        fails(h, run(s, boss, AdminAction.ADD_POINTS, id, -1), "amount");
        fails(h, run(s, boss, AdminAction.SET_POINTS, id, -1), "amount");
        ok(h, run(s, boss, AdminAction.SET_POINTS, id, 0));
        points(h, a, 0);
        ok(h, run(s, boss, AdminAction.TEACHER_ON, id, 0));
        h.assertTrue(s.data().isTeacher(id), "teacher");
        h.succeed();
    }

    private static Result run(School s, UUID actor, AdminAction action, UUID target, int number) {
        return AdminService.run(s, actor, "Quản trị", action, target, "Lê Chi", 16, "10A2", number);
    }

    @GameTest(template = EMPTY)
    public static void gymBilling(GameTestHelper h) {
        School s = school(h);
        Account a = student(s, "An");
        Door door = GymService.door(s, hub(h, 9), false);
        ok(h, GymService.editDoor(s, door.pos(), "Phòng A", 30, 10));
        door = GymService.door(s, door.pos(), false);
        // 50 ticks per in-game minute, so one block of 10 minutes is 500 ticks.
        ok(h, GymService.start(s, door, a, 1000, 50));
        fails(h, GymService.start(s, door, a, 1000, 50), "in_gym");
        GymService.charge(s, a, 1499);
        points(h, a, 100);
        h.assertTrue(GymService.charge(s, a, 1500) != GymService.Charge.NOTHING, "first block");
        points(h, a, 70);
        GymService.charge(s, a, 2000);
        points(h, a, 40);
        h.assertValueEqual(GymService.charge(s, a, 2500), GymService.Charge.OUT_OF_POINTS, "no points for another block");
        points(h, a, 10);
        h.assertValueEqual(a.history().getFirst().delta(), -90L, "one line per visit");
        h.assertValueEqual(GymService.end(s, a, 2500).spent(), 90L, "spent");
        fails(h, GymService.start(s, door, a, 3000, 50), "price");
        h.succeed();
    }

    @GameTest(template = EMPTY)
    public static void schoolDoors(GameTestHelper h) {
        School s = School.of(h.getLevel().getServer());
        h.setBlock(POS.below(), Blocks.STONE);
        BlockPos pos = h.absolutePos(POS);
        BlockState door = Registration.VIP_DOOR.get().defaultBlockState().setValue(SchoolDoorBlock.FACING, Direction.SOUTH);
        h.getLevel().setBlock(pos, door, 3);
        h.getLevel().setBlock(pos.above(), door.setValue(SchoolDoorBlock.HALF, DoubleBlockHalf.UPPER), 3);
        FakePlayer player = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "DoorTester"));
        Account a = student(s, player.getUUID(), "Chi");
        GlobalPos at = GlobalPos.of(h.getLevel().dimension(), pos);
        GymService.door(s, at, true);
        Vec3 outside = new Vec3(pos.getX() + 0.5, pos.getY(), pos.getZ() - 0.4), inside = outside.add(0, 0, 1);

        player.setPos(outside);
        GymDoors.track(s, player);
        player.setPos(inside);
        h.assertValueEqual(GymDoors.track(s, player), GymDoors.Step.REFUSED, "a stranger is put out");
        ok(h, GymService.toggleMember(s, at, a.id()));
        player.setPos(outside);
        GymDoors.track(s, player);
        player.setPos(inside);
        h.assertValueEqual(GymDoors.track(s, player), GymDoors.Step.ENTERED, "a member walks in");
        player.setPos(outside);
        h.assertValueEqual(GymDoors.track(s, player), GymDoors.Step.LEFT, "and out again");

        BlockState closed = h.getLevel().getBlockState(pos);
        player.setPos(outside);
        GymDoors.scan(s, player, pos);
        h.assertFalse(h.getLevel().getBlockState(pos).getValue(SchoolDoorBlock.OPEN), "a bare hand opens nothing from outside");
        player.getInventory().setItem(20, new ItemStack(Registration.PHONE.get()));
        player.setPos(inside);
        GymDoors.scan(s, player, pos);
        h.assertFalse(h.getLevel().getBlockState(pos).getValue(SchoolDoorBlock.OPEN), "nor from inside with a phone put away");
        player.getInventory().setItem(20, ItemStack.EMPTY);
        GymDoors.scan(s, player, pos);
        h.assertTrue(h.getLevel().getBlockState(pos).getValue(SchoolDoorBlock.OPEN), "without any phone nobody is locked in");
        h.getLevel().setBlock(pos, closed, 3);
        player.setPos(outside);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Registration.PHONE.get()));
        GymDoors.scan(s, player, pos);
        h.assertTrue(h.getLevel().getBlockState(pos).getValue(SchoolDoorBlock.OPEN), "the member's phone opens the door");
        h.getLevel().removeBlock(pos, false);
        h.assertTrue(s.data().doors().stream().noneMatch(d -> d.pos().equals(at)), "a removed door is forgotten");
        h.succeed();
    }

    @GameTest(template = EMPTY)
    public static void transfers(GameTestHelper h) {
        School s = school(h);
        Account a = student(s, "An"), b = student(s, "Bình");
        int unread = b.unread();
        ok(h, PointService.transfer(s, a, " " + b.code().toLowerCase() + " ", 30));
        points(h, a, 70);
        points(h, b, 130);
        h.assertValueEqual(b.unread(), unread + 1, "receiver is notified");
        h.assertValueEqual(a.history().getFirst().delta(), -30L, "sender history");
        fails(h, PointService.transfer(s, a, b.code(), 71), "not_enough");
        fails(h, PointService.transfer(s, a, b.code(), 0), "amount");
        fails(h, PointService.transfer(s, a, b.code(), -5), "amount");
        fails(h, PointService.transfer(s, a, a.code(), 5), "self_transfer");
        fails(h, PointService.transfer(s, a, "HV999999", 5), "no_such_code");
        points(h, a, 70);
        points(h, b, 130);
        h.succeed();
    }

    @GameTest(template = EMPTY)
    public static void adminPoints(GameTestHelper h) {
        School s = school(h);
        Account a = student(s, "An");
        ok(h, PointService.adminAdd(s, a, 50));
        points(h, a, 150);
        fails(h, PointService.adminRemove(s, a, 151), "target_not_enough");
        ok(h, PointService.adminSet(s, a, 7));
        points(h, a, 7);
        for (int i = 0; i < 80; i++) PointService.adminAdd(s, a, 1);
        h.assertTrue(a.history().size() == 50 && a.notes().size() == 50 && a.unread() == 50, "lists are capped");
        h.succeed();
    }

    @GameTest(template = EMPTY)
    public static void checkInOncePerDay(GameTestHelper h) {
        School s = school(h);
        Account a = student(s, "An");
        ok(h, PointService.checkIn(s, a, 1000));
        fails(h, PointService.checkIn(s, a, 1000), "checked_in");
        fails(h, PointService.checkIn(s, a, 999), "checked_in");
        ok(h, PointService.checkIn(s, a, 1001));
        points(h, a, 100 + 2L * Config.DAILY_CHECK_IN.get());
        h.succeed();
    }

    @GameTest(template = EMPTY)
    public static void duelPaysWinnerOnce(GameTestHelper h) {
        School s = school(h);
        Account a = student(s, "An"), b = student(s, "Bình");
        int id = start(h, s, a, b, 40);
        points(h, a, 60);
        points(h, b, 60);
        fails(h, DuelService.open(s, hub(h, 2), a, 10, 5), "in_duel");
        fails(h, DuelService.settle(s, id, Duel.Status.A_WON, a.id(), "An"), "own_duel");
        ok(h, DuelService.settle(s, id, Duel.Status.B_WON, UUID.randomUUID(), "Giáo viên"));
        points(h, a, 60);
        points(h, b, 140);
        fails(h, DuelService.settle(s, id, Duel.Status.B_WON, null, "Server"), "no_such_duel");
        fails(h, DuelService.settle(s, id, Duel.Status.REFUNDED, null, "Server"), "no_such_duel");
        points(h, b, 140);
        h.succeed();
    }

    @GameTest(template = EMPTY)
    public static void duelRefund(GameTestHelper h) {
        School s = school(h);
        Account a = student(s, "An"), b = student(s, "Bình");
        ok(h, DuelService.settle(s, start(h, s, a, b, 100), Duel.Status.REFUNDED, null, "Server"));
        points(h, a, 100);
        points(h, b, 100);
        h.assertTrue(s.data().activeDuels().isEmpty(), "no active duel left");
        h.succeed();
    }

    @GameTest(template = EMPTY)
    public static void duelRules(GameTestHelper h) {
        School s = school(h);
        Account a = student(s, "An"), b = student(s, "Bình"), c = student(s, "Chi");
        GlobalPos hub = hub(h, 1);
        long expiry = Config.LOBBY_SECONDS.get() * 20L;
        fails(h, DuelService.open(s, hub, a, 0, 0), "stake");
        fails(h, DuelService.open(s, hub, a, Config.MAX_STAKE.get() + 1, 0), "stake");
        fails(h, DuelService.open(s, hub, a, 101, 0), "not_enough");
        ok(h, DuelService.open(s, hub, a, 50, 0));
        fails(h, DuelService.open(s, hub, b, 50, 1), "hub_busy");
        fails(h, DuelService.accept(s, hub, a, a.code(), 50, id -> true, 1), "self_duel");
        fails(h, DuelService.accept(s, hub, b, a.code(), 5, id -> true, 1), "lobby_gone");
        fails(h, DuelService.accept(s, hub, b, a.code(), 50, id -> !id.equals(a.id()), 1), "challenger_away");
        fails(h, DuelService.accept(s, hub, b, a.code(), 50, id -> true, expiry), "lobby_gone");
        // The challenger spends the points while waiting: neither side may be charged.
        ok(h, PointService.transfer(s, a, c.code(), 80));
        fails(h, DuelService.accept(s, hub, b, a.code(), 50, id -> true, 1), "target_not_enough");
        points(h, a, 20);
        points(h, b, 100);
        h.assertTrue(DuelService.withdraw(s, hub, a) && !DuelService.withdraw(s, hub, a), "withdraw once");
        // Opening at a second hub withdraws the first lobby.
        ok(h, DuelService.open(s, hub, b, 10, 2));
        ok(h, DuelService.open(s, hub(h, 2), b, 10, 2));
        h.assertTrue(DuelService.lobby(s, hub, 3).isEmpty(), "only one lobby per student");
        h.succeed();
    }

    @GameTest(template = EMPTY)
    public static void saveAndLoad(GameTestHelper h) {
        School s = school(h);
        Account a = student(s, "Nguyễn Văn Ánh"), b = student(s, "Bình");
        UUID teacher = UUID.randomUUID();
        StudentService.setTeacher(s, teacher, true);
        int id = start(h, s, a, b, 40);
        var registries = h.getLevel().registryAccess();
        SchoolData loaded = SchoolData.load(s.data().save(new CompoundTag(), registries), registries);
        School s2 = new School(s.server(), loaded);
        Account a2 = loaded.byCode(a.code()).orElseThrow();
        h.assertTrue(a2.name().equals(a.name()) && a2.history().equals(a.history()) && a2.notes().equals(a.notes()), "profile survives");
        h.assertTrue(loaded.isTeacher(teacher), "teacher survives");
        ok(h, DuelService.settle(s2, id, Duel.Status.A_WON, teacher, "GV"));
        points(h, a2, 140);
        h.assertFalse(student(s2, "Chi").code().equals(b.code()), "codes keep counting after a reload");
        h.succeed();
    }

    private static VendingMachineBlockEntity machine(GameTestHelper h, VendingSlot slot) {
        var state = Registration.VENDING_MACHINE.get().defaultBlockState();
        h.setBlock(POS, state);
        h.setBlock(POS.above(), state.setValue(VendingMachineBlock.HALF, DoubleBlockHalf.UPPER));
        VendingMachineBlockEntity machine = h.getBlockEntity(POS);
        machine.setSlot(0, slot);
        return machine;
    }

    private static VendingSlot bread(int price, int stock) {
        return new VendingSlot(new ItemStack(Items.BREAD, 2), price, stock, false);
    }

    @GameTest(template = EMPTY)
    public static void vendingMachine(GameTestHelper h) {
        School s = school(h);
        ServerPlayer player = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "tester"));
        player.getInventory().clearContent();
        VendingMachineBlockEntity m = machine(h, bread(30, 2));
        UUID id = player.getUUID();
        fails(h, m.select(id, 5, 0), "no_item");
        fails(h, m.select(id, 99, 0), "no_item");
        ok(h, m.select(id, 0, 0));
        fails(h, m.scan(s, player, 1), "no_profile");

        Account a = student(s, id, "An");
        ok(h, m.select(id, 0, 0));
        ok(h, m.scan(s, player, 1));
        points(h, a, 70);
        h.assertValueEqual(player.getInventory().countItem(Items.BREAD), 2, "bread received");
        h.assertValueEqual(m.slots().getFirst().stock(), 1, "stock");
        fails(h, m.scan(s, player, 2), "order_expired"); // one selection pays once

        ok(h, m.select(id, 0, 0));
        fails(h, m.scan(s, player, Config.ORDER_SECONDS.get() * 20L), "order_expired");
        ok(h, m.select(id, 0, 0));
        m.setSlot(0, bread(31, 1));
        fails(h, m.scan(s, player, 1), "product_changed");
        m.setSlot(0, bread(71, 1));
        ok(h, m.select(id, 0, 0));
        fails(h, m.scan(s, player, 1), "price");
        m.setSlot(0, bread(10, 1));
        ok(h, m.select(id, 0, 0));
        m.setSlot(0, bread(10, 0)); // someone else took the last one
        fails(h, m.scan(s, player, 1), "sold_out");
        fails(h, m.select(id, 0, 0), "sold_out");
        points(h, a, 70);
        h.assertValueEqual(player.getInventory().countItem(Items.BREAD), 2, "nothing more received");
        h.succeed();
    }

    @GameTest(template = EMPTY)
    public static void vendingMachineSavesAndBreaks(GameTestHelper h) {
        VendingMachineBlockEntity m = machine(h, bread(30, 2));
        var registries = h.getLevel().registryAccess();
        var copy = new VendingMachineBlockEntity(m.getBlockPos(), m.getBlockState());
        copy.loadWithComponents(m.saveWithoutMetadata(registries), registries);
        VendingSlot slot = copy.slots().getFirst();
        h.assertTrue(slot.price() == 30 && slot.stock() == 2 && slot.item().is(Items.BREAD) && slot.item().getCount() == 2, "slot survives");
        h.assertTrue(copy.slots().size() == 12 && copy.slots().get(1).isEmpty(), "other slots stay empty");
        h.destroyBlock(POS.above());
        h.assertBlockNotPresent(Registration.VENDING_MACHINE.get(), POS);
        h.succeed();
    }

    @GameTest(template = EMPTY)
    public static void permissions(GameTestHelper h) {
        machine(h, bread(30, 2));
        LeveledPlayer player = new LeveledPlayer(h.getLevel());
        player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
        BlockPos pos = h.absolutePos(POS);
        School s = School.of(player);
        var command = player.server.getCommands().getDispatcher().getRoot().getChild("school");
        var source = player.createCommandSourceStack();

        h.assertFalse(s.isStaff(player) || command.canUse(source), "a student is not staff");
        player.gameMode.destroyBlock(pos);
        h.assertBlockPresent(Registration.VENDING_MACHINE.get(), POS);
        h.assertFalse(place(h, player), "a student cannot place a hub");

        StudentService.setTeacher(s, player.getUUID(), true);
        h.assertTrue(s.isStaff(player) && command.canUse(source), "a teacher is staff");
        h.assertFalse(command.getChild("points").canUse(source) || command.getChild("teacher").canUse(source), "points and teachers are for admins");
        player.gameMode.destroyBlock(pos);
        h.assertBlockPresent(Registration.VENDING_MACHINE.get(), POS);
        StudentService.setTeacher(s, player.getUUID(), false);

        player.level = School.ADMIN_LEVEL;
        h.assertTrue(command.getChild("points").canUse(player.createCommandSourceStack()), "an admin manages points");
        h.assertTrue(place(h, player), "an admin places a hub");
        player.gameMode.destroyBlock(pos);
        h.assertBlockNotPresent(Registration.VENDING_MACHINE.get(), POS);
        h.assertBlockNotPresent(Registration.VENDING_MACHINE.get(), POS.above());
        h.succeed();
    }

    /** The game test server gives every op level 0, so the level is set directly. */
    private static final class LeveledPlayer extends FakePlayer {
        int level;

        LeveledPlayer(ServerLevel world) { super(world, new GameProfile(UUID.randomUUID(), "staff")); }

        @Override
        protected int getPermissionLevel() { return level; }

        @Override
        public boolean hasPermissions(int wanted) { return level >= wanted; }
    }

    private static boolean place(GameTestHelper h, ServerPlayer player) {
        BlockPos ground = new BlockPos(0, 1, 0);
        h.setBlock(ground, Blocks.STONE);
        ItemStack stack = new ItemStack(Registration.DUEL_HUB_ITEM.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos on = h.absolutePos(ground);
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(on), Direction.UP, on, false)));
        return h.getBlockState(ground.above()).is(Registration.DUEL_HUB);
    }
}
