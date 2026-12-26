package com.studentphone.block;

import com.studentphone.Config;
import com.studentphone.Registration;
import com.studentphone.StudentPhone;
import com.studentphone.network.Views;
import com.studentphone.school.Account;
import com.studentphone.school.Door;
import com.studentphone.school.GymService;
import com.studentphone.school.Msg;
import com.studentphone.school.Result;
import com.studentphone.school.School;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Opens and closes school doors, and watches who walks through them. */
@EventBusSubscriber(modid = StudentPhone.MODID)
public final class GymDoors {
    private static final int OPEN_TICKS = 70;
    /** A move this long in one tick is a teleport, not a walk. */
    private static final double JUMP = 8;

    public enum Step { NONE, ENTERED, LEFT, REFUSED }

    private record Near(GlobalPos door, boolean inside) {}

    private static final Map<GlobalPos, Long> OPEN = new HashMap<>();
    private static final Map<UUID, Near> NEAR = new HashMap<>();
    private static final Map<UUID, GlobalPos> LAST = new HashMap<>();
    private static final Map<UUID, Vec3> LAST_POS = new HashMap<>();

    private GymDoors() {}

    /** How far into the room a position is, measured from the door panel. */
    private static double depth(BlockPos door, Direction into, Vec3 at) {
        Vec3 panel = Vec3.atBottomCenterOf(door).subtract(into.getStepX() * 0.41, 0, into.getStepZ() * 0.41);
        return (at.x - panel.x) * into.getStepX() + (at.z - panel.z) * into.getStepZ();
    }

    private static double sideways(BlockPos door, Direction into, Vec3 at) {
        Vec3 centre = Vec3.atBottomCenterOf(door);
        return Math.abs((at.x - centre.x) * into.getStepZ() - (at.z - centre.z) * into.getStepX());
    }

    private static double ticksPerMinute(ServerPlayer player) {
        float perTick = player.server.overworld().getDayTimePerTick();
        return 24000.0 / 1440 / (perTick > 0 ? perTick : 1);
    }

    private static GlobalPos global(ServerPlayer player, BlockPos pos) {
        return GlobalPos.of(player.level().dimension(), pos.immutable());
    }

    private static void open(ServerPlayer player, BlockPos pos) {
        ServerLevel level = player.serverLevel();
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof SchoolDoorBlock block) {
            block.setOpen(null, level, state, pos, true);
            OPEN.put(global(player, pos), (long) player.server.getTickCount() + OPEN_TICKS);
        }
    }

    /**
     * A right click on a door. Only a scanned phone opens it, from either side; somebody inside who has
     * no phone at all can still get out. An admin's tablet instead marks which side is outside.
     */
    public static void scan(School school, ServerPlayer player, BlockPos pos) {
        BlockState state = player.level().getBlockState(pos);
        if (!(state.getBlock() instanceof SchoolDoorBlock block)) return;
        Door door = GymService.door(school, global(player, pos), block.vip);
        Direction into = state.getValue(SchoolDoorBlock.FACING);
        boolean inside = depth(pos, into, player.position()) > 0;
        if (player.isHolding(Registration.ADMIN_TABLET.get()) && school.isSchoolAdmin(player)) {
            if (inside) turn(player, pos, into.getOpposite());
            NEAR.clear();
            player.displayClientMessage(Msg.of("door.outside_here", door.name()).text(), true);
            return;
        }
        boolean phone = player.isHolding(Registration.PHONE.get());
        if (inside) {
            if (phone || !player.getInventory().contains(stack -> stack.is(Registration.PHONE.get()))) open(player, pos);
            else deny(player, Msg.of("duel.scan_first"));
            return;
        }
        Account account = school.data().account(player.getUUID()).orElse(null);
        if (!phone) {
            deny(player, Msg.of("duel.scan_first"));
        } else if (account == null) {
            deny(player, Msg.of("error.no_profile"));
        } else if (block.vip) {
            if (door.members().contains(player.getUUID())) {
                open(player, pos);
                player.displayClientMessage(Msg.of("door.welcome", account.name(), door.name()).text(), true);
                player.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.6F, 1.4F);
            } else {
                deny(player, Msg.of("error.not_vip"));
            }
        } else if (school.data().session(player.getUUID()).isPresent()) {
            open(player, pos);
        } else {
            Views.gymOffer(player, door, account);
        }
    }

    /** Points the door's facing, both halves, into the room. */
    private static void turn(ServerPlayer player, BlockPos pos, Direction into) {
        for (BlockPos half : new BlockPos[] {pos, pos.above()}) {
            BlockState state = player.level().getBlockState(half);
            if (state.getBlock() instanceof SchoolDoorBlock)
                player.level().setBlock(half, state.setValue(SchoolDoorBlock.FACING, into), 2 | 16);
        }
    }

    /** The student accepted the price. */
    public static void enter(School school, ServerPlayer player, BlockPos pos) {
        BlockState state = player.level().getBlockState(pos);
        if (!(state.getBlock() instanceof SchoolDoorBlock block) || block.vip || !player.isHolding(Registration.PHONE.get())) return;
        Account account = school.data().account(player.getUUID()).orElse(null);
        if (account == null || depth(pos, state.getValue(SchoolDoorBlock.FACING), player.position()) > 0) return;
        Result result = GymService.start(school, GymService.door(school, global(player, pos), false), account,
                player.server.getTickCount(), ticksPerMinute(player));
        if (!result.ok()) {
            Views.feedback(player, result);
            return;
        }
        open(player, pos);
        player.displayClientMessage(result.message().text(), true);
        Views.sendGym(school, player);
    }

    private static void deny(ServerPlayer player, Msg why) {
        player.displayClientMessage(why.text(), true);
        player.playNotifySound(SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.8F, 0.7F);
    }

    private static void leave(School school, ServerPlayer player) {
        school.data().account(player.getUUID()).ifPresent(account -> {
            if (GymService.end(school, account, player.server.getTickCount()) != null) {
                Views.sendGym(school, player);
                Views.sendPhone(school, player, false);
            }
        });
    }

    private static void putOutside(ServerPlayer player, BlockPos door, Direction into) {
        Vec3 out = Vec3.atBottomCenterOf(door).subtract(into.getStepX() * 1.3, 0, into.getStepZ() * 1.3);
        player.stopRiding();
        player.teleportTo(out.x, out.y, out.z);
        LAST_POS.put(player.getUUID(), out);
    }

    /** Notices a student crossing a door since the last call. */
    public static Step track(School school, ServerPlayer player) {
        UUID id = player.getUUID();
        Vec3 at = player.position();
        for (Door door : school.data().doors()) {
            if (door.pos().dimension() != player.level().dimension()) continue;
            BlockPos pos = door.pos().pos();
            if (Math.abs(at.y - pos.getY()) > 1.5 || at.distanceToSqr(Vec3.atBottomCenterOf(pos)) > 6) continue;
            BlockState state = player.level().getBlockState(pos);
            if (!(state.getBlock() instanceof SchoolDoorBlock)) continue;
            Direction into = state.getValue(SchoolDoorBlock.FACING);
            if (sideways(pos, into, at) > 0.8) continue;
            boolean inside = depth(pos, into, at) > 0;
            Near before = NEAR.put(id, new Near(door.pos(), inside));
            if (before == null || !before.door().equals(door.pos()) || before.inside() == inside) return Step.NONE;
            if (!inside) {
                if (!door.vip()) leave(school, player);
                return Step.LEFT;
            }
            boolean allowed = player.isSpectator()
                    || (door.vip() ? door.members().contains(id) : school.data().session(id).isPresent());
            if (allowed) return Step.ENTERED;
            // Slipped in behind somebody else.
            NEAR.put(id, new Near(door.pos(), false));
            putOutside(player, pos, into);
            deny(player, Msg.of(door.vip() ? "error.not_vip" : "duel.scan_first"));
            return Step.REFUSED;
        }
        NEAR.remove(id);
        return Step.NONE;
    }

    private static void bill(School school, ServerPlayer player) {
        GymService.Session session = school.data().session(player.getUUID()).orElse(null);
        Account account = school.data().account(player.getUUID()).orElse(null);
        if (session == null || account == null) return;
        long now = player.server.getTickCount();
        GymService.Charge charge = GymService.charge(school, account, now);
        if (charge == GymService.Charge.OUT_OF_POINTS) {
            BlockPos pos = session.door().pos();
            ServerLevel level = player.server.getLevel(session.door().dimension());
            leave(school, player);
            if (level == player.serverLevel() && level.getBlockState(pos).getBlock() instanceof SchoolDoorBlock) {
                NEAR.remove(player.getUUID());
                putOutside(player, pos, level.getBlockState(pos).getValue(SchoolDoorBlock.FACING));
            }
            deny(player, Msg.of("gym.out"));
            return;
        }
        if (charge == GymService.Charge.LOW) Views.popup(player, Msg.of("gym.low"));
        if (charge != GymService.Charge.NOTHING) Views.sendPhone(school, player, false);
        if (now % 10 == 0 || charge != GymService.Charge.NOTHING) Views.sendGym(school, player);
    }

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        School school = School.of(event.getServer());
        long now = event.getServer().getTickCount();
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            Vec3 at = player.position();
            GlobalPos world = global(player, BlockPos.ZERO);
            GlobalPos lastWorld = LAST.put(player.getUUID(), world);
            Vec3 lastPos = LAST_POS.put(player.getUUID(), at);
            boolean jumped = lastPos != null && (!world.equals(lastWorld) || lastPos.distanceToSqr(at) > JUMP * JUMP);
            if (jumped || !player.isAlive()) {
                NEAR.remove(player.getUUID());
                leave(school, player);
                continue;
            }
            track(school, player);
            bill(school, player);
        }
        for (var it = OPEN.entrySet().iterator(); it.hasNext(); ) {
            var entry = it.next();
            ServerLevel level = event.getServer().getLevel(entry.getKey().dimension());
            BlockPos pos = entry.getKey().pos();
            if (entry.getValue() > now) continue;
            BlockState state = level == null || !level.isLoaded(pos) ? null : level.getBlockState(pos);
            if (state != null && state.getBlock() instanceof SchoolDoorBlock block) {
                // Never shut the door on somebody standing in it.
                if (level.players().stream().anyMatch(p -> p.getBoundingBox().intersects(new net.minecraft.world.phys.AABB(pos).expandTowards(0, 1, 0).deflate(0.05)))) continue;
                block.setOpen(null, level, state, pos, false);
            }
            it.remove();
        }
    }

    /** Doors left open when the server stopped are shut again. */
    @SubscribeEvent
    static void onStarted(ServerStartedEvent event) {
        for (Door door : School.of(event.getServer()).data().doors()) OPEN.put(door.pos(), 0L);
        int minutes = Config.DAY_MINUTES.get();
        if (minutes > 0) event.getServer().overworld().setDayTimePerTick(20F / minutes);
    }

    @SubscribeEvent
    static void onStopped(ServerStoppedEvent event) {
        OPEN.clear();
        NEAR.clear();
        LAST.clear();
        LAST_POS.clear();
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        leave(School.of(player), player);
        NEAR.remove(player.getUUID());
        LAST.remove(player.getUUID());
        LAST_POS.remove(player.getUUID());
    }

    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) leave(School.of(player), player);
    }
}
