package com.studentphone.test;

import com.mojang.blaze3d.platform.InputConstants;
import com.studentphone.Registration;
import com.studentphone.StudentPhone;
import com.studentphone.block.DuelHubBlock;
import com.studentphone.block.VendingMachineBlock;
import com.studentphone.network.Payloads;
import com.studentphone.school.Account;
import com.studentphone.school.DuelService;
import com.studentphone.school.School;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.Callable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/** Two clients play through the mod with real clicks and packets. A hosts and is the teacher, B is a student. */
@EventBusSubscriber(modid = StudentPhone.MODID, value = Dist.CLIENT)
final class Demo {
    private static final String WHO = System.getProperty("studentphone.demo");
    private static final Path DIR = Path.of(System.getProperty("studentphone.demoDir", "demo"));
    private static final int PORT = 25599;
    private static final BlockPos VENDING = new BlockPos(0, -60, 0), HUB = new BlockPos(3, -60, 0);
    private static final Minecraft MC = Minecraft.getInstance();

    @SubscribeEvent
    static void onSetup(FMLClientSetupEvent event) {
        if (WHO == null) return;
        Thread t = new Thread(() -> {
            try {
                if (WHO.equals("A")) teacher(); else student();
                log("DONE");
            } catch (Throwable e) {
                StudentPhone.LOGGER.error("DEMO {} FAILED", WHO, e);
                try { shot("FAILED"); signal("failed"); } catch (Exception ignored) { }
            }
            MC.execute(MC::stop);
        }, "demo");
        t.setDaemon(true);
        t.start();
    }

    // ---- scripts ----

    private static void teacher() throws Exception {
        until("title", () -> MC.screen instanceof TitleScreen);
        main(() -> MC.createWorldOpenFlows().createFreshLevel("demo" + System.currentTimeMillis(),
                new LevelSettings("Demo", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
                new WorldOptions(1, false, false),
                r -> r.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), MC.screen));
        until("world", () -> MC.player != null && MC.screen == null);
        IntegratedServer server = MC.getSingleplayerServer();
        server.submit(() -> {
            var level = server.overworld();
            level.setDayTime(6000);
            for (int x = -4; x < 8; x++) for (int z = 0; z < 8; z++) level.setBlockAndUpdate(new BlockPos(x, -61, z), Blocks.SMOOTH_QUARTZ.defaultBlockState());
            var machine = Registration.VENDING_MACHINE.get().defaultBlockState().setValue(VendingMachineBlock.FACING, Direction.SOUTH);
            level.setBlockAndUpdate(VENDING, machine);
            level.setBlockAndUpdate(VENDING.above(), machine.setValue(VendingMachineBlock.HALF, DoubleBlockHalf.UPPER));
            level.setBlockAndUpdate(HUB, Registration.DUEL_HUB.get().defaultBlockState().setValue(DuelHubBlock.FACING, Direction.SOUTH));
            server.setUsesAuthentication(false);
            command(server, "gamerule sendCommandFeedback true");
        }).join();
        server.submit(() -> server.publishServer(GameType.SURVIVAL, false, PORT)).join();
        at(server, 1.5, 4.2, 180, 12);
        signal("ready");
        until("B joined", () -> server.getPlayerList().getPlayerCount() == 2);
        Thread.sleep(2000);
        shot("a01_world");

        // Phone before registration, then profiles by command.
        main(() -> MC.player.getInventory().setItem(0, new ItemStack(Registration.PHONE.get())));
        server.submit(() -> {
            var a = server.getPlayerList().getPlayers().getFirst();
            a.getInventory().setItem(0, new ItemStack(Registration.PHONE.get()));
            a.getInventory().setItem(1, new ItemStack(Items.BREAD, 2));
            a.getInventory().setItem(2, new ItemStack(Items.GOLDEN_APPLE));
            a.getInventory().setItem(3, new ItemStack(Items.IRON_SWORD));
            ServerPlayer b = b(server);
            b.getInventory().setItem(0, new ItemStack(Registration.PHONE.get()));
            b.teleportTo(server.overworld(), 2.5, -60, 2.5, 180, 20);
        }).join();
        signal("b_unregistered");
        await("b_unregistered_done");
        server.submit(() -> {
            command(server, "school student create GiaoVien 17 \"12A1\" Trần Minh Khôi");
            command(server, "school student create HocVienB 16 \"10A3\" Nguyễn Thị Phương Quỳnh");
            command(server, "school student create OfflineC 16 \"10A3\" Lê Chí Dũng");
            command(server, "school points add HocVienB 1250");
        }).join();
        School school = School.of(server);
        UUID bId = b(server).getUUID();
        Account a = school.data().account(MC.player.getUUID()).orElseThrow(), b = school.data().account(bId).orElseThrow();
        check(a.points() == 100 && b.points() == 1350, "starting points");

        // Stock the machine through the editor (needs an empty hand while sneaking).
        select(8);
        main(() -> MC.options.keyShift.setDown(true));
        Thread.sleep(400);
        useBlock(VENDING.above());
        main(() -> MC.options.keyShift.setDown(false));
        screen("VendingEditScreen");
        editSlot(0, 1, "15", "20");
        editSlot(1, 2, "120", "1");
        shot("a02_edit");
        editSlot(5, 3, "2500", "5");
        clickAt(MC.screen.width / 2.0 - 100 + 49, MC.screen.height / 2.0 - 116 + 49); // slot 7 is empty: saving must fail
        click("Lưu ô");
        Thread.sleep(500);
        shot("a03_edit_error");
        close();
        signal("machine_ready");
        await("b_bought");
        check(b.points() == 1350 - 15 - 120, "B paid 135, has " + b.points());

        // A opens a challenge; B accepts.
        select(0);
        at(server, 4.5, 3.0, 160, 25);
        useBlock(HUB);
        screen("HubScreen");
        shot("a04_hub_open");
        type(0, "60");
        click("Mở khiêu chiến");
        Thread.sleep(700);
        shot("a05_hub_waiting");
        signal("challenge");
        await("b_accepted");
        Thread.sleep(700);
        shot("a06_hub_started");
        check(a.points() == 40 && b.points() == 1155, "stakes held");
        close();
        // A holds no phone now: referee. Own duel must be refused, B against C is decided.
        server.submit(() -> {
            Account c = school.data().accounts().stream().filter(x -> x.name().equals("Lê Chí Dũng")).findFirst().orElseThrow();
            command(server, "school duel settle 1 b");
            GlobalPos hub = GlobalPos.of(server.overworld().dimension(), HUB);
            DuelService.open(school, hub, c, 100, server.getTickCount());
            DuelService.accept(school, hub, b, c.code(), 100, id -> true, server.getTickCount());
        }).join();
        check(a.points() == 40 && b.points() == 1155 + 120 - 100, "B won duel 1");
        select(8);
        useBlock(HUB);
        screen("HubScreen");
        shot("a07_judge");
        click("B thắng");
        Thread.sleep(200);
        shot("a08_judge_confirm");
        click("Xác nhận");
        Thread.sleep(700);
        shot("a09_judge_done");
        check(b.points() == 1175 + 200 && school.data().activeDuels().isEmpty(), "B won duel 2, has " + b.points());
        close();
        signal("judged");
        await("b_transferred");
        check(a.points() == 65 && b.points() == 1375 - 25 + 10, "transfer 25 and check-in 10");
        Thread.sleep(500);
        shot("a10_toast");
        signal("a_done");
        await("b_left");
        // Notified while offline, shown at the next login.
        server.submit(() -> command(server, "school points add HocVienB 5")).join();
        signal("rejoin");
        await("b_rejoined");
    }

    private static void student() throws Exception {
        until("title", () -> MC.screen instanceof TitleScreen);
        await("ready");
        connect();
        await("b_unregistered");
        Thread.sleep(1000);
        usePhone();
        screen("PhoneScreen");
        shot("b01_unregistered");
        close();
        signal("b_unregistered_done");
        await("machine_ready");
        Thread.sleep(300);
        shot("b02_toasts");

        useBlock(VENDING);
        screen("VendingScreen");
        clickAt(MC.screen.width / 2.0 - 106 + 30, MC.screen.height / 2.0 - 109 + 40);
        Thread.sleep(200);
        shot("b03_vending");
        click("Chọn món");
        Thread.sleep(500);
        shot("b04_scan");
        click("Đi quét");
        Thread.sleep(200);
        useBlock(VENDING);
        Thread.sleep(500);
        shot("b05_paid");
        check(MC.player.getInventory().countItem(Items.BREAD) == 2, "bread bought");
        useBlock(VENDING);
        screen("VendingScreen");
        clickAt(MC.screen.width / 2.0 - 106 + 78, MC.screen.height / 2.0 - 109 + 40);
        click("Chọn món");
        Thread.sleep(500);
        click("Đi quét");
        useBlock(VENDING);
        Thread.sleep(500);
        check(MC.player.getInventory().countItem(Items.GOLDEN_APPLE) == 1, "apple bought");
        useBlock(VENDING);
        screen("VendingScreen");
        Thread.sleep(200);
        shot("b06_sold_out");
        close();
        signal("b_bought");

        await("challenge");
        useBlock(HUB);
        screen("HubScreen");
        shot("b07_hub_invited");
        click("Nhận kèo");
        Thread.sleep(500);
        shot("b08_hub_started");
        close();
        signal("b_accepted");
        await("judged");

        usePhone();
        screen("PhoneScreen");
        shot("b09_home");
        click("Hồ sơ");
        shot("b10_profile");
        back();
        click("Thông báo");
        Thread.sleep(400);
        shot("b11_notes");
        back();
        click("Khiêu chiến");
        shot("b12_duels");
        back();
        click("Ví");
        shot("b13_wallet");
        click("Điểm danh");
        Thread.sleep(500);
        click("Chuyển điểm");
        type(0, "HV269999");
        type(1, "25");
        click("Tiếp tục");
        Thread.sleep(500);
        shot("b14_transfer_error");
        String year = String.format("%02d", java.time.LocalDate.now().getYear() % 100);
        type(0, "HV" + year + "0001");
        click("Tiếp tục");
        Thread.sleep(500);
        shot("b15_confirm");
        click("Xác nhận");
        Thread.sleep(500);
        shot("b16_transferred");
        click("Lịch sử giao dịch");
        shot("b17_history");
        // A student may not use staff packets even with a modified client.
        main(() -> {
            var send = MC.getConnection();
            send.send(new Payloads.VendingEdit(VENDING, 0, Payloads.VendingEdit.CLEAR, 1, 0, false));
            send.send(new Payloads.HubJudge(HUB, 1, com.studentphone.school.Duel.Status.A_WON));
            send.send(new Payloads.Transfer("HV" + year + "0001", -500, true));
        });
        Thread.sleep(500);
        close();
        useBlock(VENDING);
        screen("VendingScreen");
        Thread.sleep(200);
        shot("b18_machine_untouched");
        close();
        signal("b_transferred");
        await("a_done");
        main(() -> { MC.level.disconnect(); MC.disconnect(new TitleScreen()); });
        until("left", () -> MC.level == null && MC.screen instanceof TitleScreen);
        Thread.sleep(1000);
        signal("b_left");
        await("rejoin");
        connect();
        Thread.sleep(1500);
        shot("b19_unread_toast");
        signal("b_rejoined");
    }

    // ---- helpers ----

    private static void connect() throws Exception {
        String address = "127.0.0.1:" + PORT;
        main(() -> ConnectScreen.startConnecting(MC.screen, MC, ServerAddress.parseString(address),
                new ServerData("Demo", address, ServerData.Type.OTHER), false, null));
        until("joined", () -> MC.player != null && MC.level != null && MC.screen == null);
    }

    private static ServerPlayer b(IntegratedServer server) { return server.getPlayerList().getPlayerByName("HocVienB"); }

    private static void command(IntegratedServer server, String command) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
    }

    private static void at(IntegratedServer server, double x, double z, float yaw, float pitch) throws Exception {
        server.submit(() -> server.getPlayerList().getPlayerByName("GiaoVien").teleportTo(server.overworld(), x, -60, z, yaw, pitch)).join();
        Thread.sleep(500);
    }

    private static void select(int slot) throws Exception {
        main(() -> MC.player.getInventory().selected = slot);
        Thread.sleep(200);
    }

    private static void usePhone() {
        main(() -> MC.gameMode.useItem(MC.player, InteractionHand.MAIN_HAND));
    }

    private static void useBlock(BlockPos pos) {
        main(() -> MC.gameMode.useItemOn(MC.player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0, 0.5), Direction.SOUTH, pos, false)));
    }

    private static void editSlot(int slot, int inventory, String price, String stock) throws Exception {
        double left = MC.screen.width / 2.0 - 100, top = MC.screen.height / 2.0 - 116;
        clickAt(left + 40 + slot % 6 * 20 + 9, top + 20 + slot / 6 * 20 + 9);
        clickAt(left + 19 + inventory * 18 + 9, top + 153 + 57 + 9);
        type(0, price);
        type(1, stock);
        click("Lưu ô");
        Thread.sleep(500);
    }

    private static void screen(String name) throws Exception {
        until(name, () -> MC.screen != null && MC.screen.getClass().getSimpleName().equals(name));
        Thread.sleep(300);
    }

    private static void close() throws Exception {
        main(() -> { if (MC.screen != null) MC.screen.onClose(); });
        Thread.sleep(200);
    }

    private static void back() {
        main(() -> MC.screen.keyPressed(InputConstants.KEY_ESCAPE, 0, 0));
    }

    private static void clickAt(double x, double y) { main(() -> MC.screen.mouseClicked(x, y, 0)); }

    private static void click(String label) {
        main(() -> {
            AbstractWidget w = MC.screen.children().stream().filter(c -> c instanceof AbstractWidget a && !(c instanceof EditBox) && a.active
                    && a.getMessage().getString().startsWith(label)).map(c -> (AbstractWidget) c).findFirst()
                    .orElseThrow(() -> new IllegalStateException("No enabled button " + label));
            MC.screen.mouseClicked(w.getX() + w.getWidth() / 2.0, w.getY() + w.getHeight() / 2.0, 0);
        });
    }

    private static void type(int box, String text) {
        main(() -> {
            EditBox e = MC.screen.children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast).skip(box).findFirst().orElseThrow();
            MC.screen.mouseClicked(e.getX() + 3, e.getY() + 3, 0);
            e.setValue("");
            for (char c : text.toCharArray()) MC.screen.charTyped(c, 0);
            if (!e.getValue().equals(text)) throw new IllegalStateException("Typed " + text + ", box has " + e.getValue());
        });
    }

    private static void main(Runnable r) { MC.submit(r).join(); }

    private static void until(String what, Callable<Boolean> condition) throws Exception {
        long end = System.currentTimeMillis() + 90_000;
        while (!MC.submit(() -> { try { return condition.call(); } catch (Exception e) { throw new RuntimeException(e); } }).join()) {
            if (System.currentTimeMillis() > end) throw new IllegalStateException("Timed out: " + what + ", screen " + MC.screen);
            Thread.sleep(50);
        }
        log("ok " + what);
    }

    private static void signal(String name) throws Exception {
        Files.createDirectories(DIR);
        Files.writeString(DIR.resolve(name + ".signal"), "");
        log("signal " + name);
    }

    private static void await(String name) throws Exception {
        long end = System.currentTimeMillis() + 120_000;
        while (!Files.exists(DIR.resolve(name + ".signal"))) {
            if (Files.exists(DIR.resolve("failed.signal"))) throw new IllegalStateException("The other client failed");
            if (System.currentTimeMillis() > end) throw new IllegalStateException("Timed out waiting for " + name);
            Thread.sleep(50);
        }
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new IllegalStateException("CHECK FAILED: " + what);
        log("check " + what);
    }

    private static void shot(String name) throws Exception {
        Thread.sleep(150); // let a frame with the new state be drawn
        main(() -> {
            try (var image = Screenshot.takeScreenshot(MC.getMainRenderTarget())) {
                Files.createDirectories(DIR);
                image.writeToFile(DIR.resolve(name + ".png"));
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        });
    }

    private static void log(String text) { StudentPhone.LOGGER.info("DEMO {} {}", WHO, text); }
}
