package com.studentphone.item;

import com.studentphone.network.Views;
import com.studentphone.school.Msg;
import com.studentphone.school.School;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Opens the school's management screen, for admins only. */
public class AdminTabletItem extends Item {
    public AdminTabletItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer sp) {
            School school = School.of(sp);
            if (school.isSchoolAdmin(sp)) Views.sendAdmin(school, sp, true);
            else sp.displayClientMessage(Msg.of("error.not_admin").text(), true);
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }
}
