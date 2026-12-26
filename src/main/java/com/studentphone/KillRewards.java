package com.studentphone;

import com.studentphone.school.Msg;
import com.studentphone.school.PointService;
import com.studentphone.school.School;
import java.time.LocalDate;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/** Points for defeating the enemies listed in the config, such as the soldiers of the Zaku mod. */
@EventBusSubscriber(modid = StudentPhone.MODID)
public final class KillRewards {
    private KillRewards() {}

    /** Lowest priority, so that a death another mod cancels pays nothing. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide) return;
        ServerPlayer player = killer(event.getSource().getEntity(), victim);
        if (player == null || player == victim || player.isCreative() || player.isSpectator()) return;
        int reward = reward(BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType()).toString(), Config.KILL_REWARDS.get());
        if (reward <= 0) return;
        School school = School.of(player);
        school.data().account(player.getUUID()).ifPresent(account -> {
            int paid = PointService.killReward(school, account, reward, LocalDate.now().toEpochDay());
            if (paid > 0) player.displayClientMessage(Msg.of("kill.reward", paid).text(), true);
        });
    }

    /** The player behind an attack, who may be steering or riding the machine that dealt it. */
    static ServerPlayer killer(Entity attacker, LivingEntity victim) {
        if (attacker instanceof ServerPlayer player) return player;
        if (attacker != null) {
            if (attacker.getControllingPassenger() instanceof ServerPlayer player) return player;
            for (Entity rider : attacker.getPassengers()) {
                if (rider instanceof ServerPlayer player) return player;
            }
        }
        return victim.getKillCredit() instanceof ServerPlayer player ? player : null;
    }

    public static int reward(String entityId, List<? extends String> rewards) {
        for (String entry : rewards) {
            int split = entry.indexOf('=');
            if (split > 0 && entry.substring(0, split).equals(entityId)) return Integer.parseInt(entry.substring(split + 1));
        }
        return 0;
    }
}
