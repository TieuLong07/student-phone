package com.studentphone.item;

import com.studentphone.school.Msg;
import com.studentphone.school.School;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;

/** A machine only school admins may place. */
public class SchoolBlockItem extends BlockItem {
    public SchoolBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        if (context.getPlayer() == null || !School.isAdmin(context.getPlayer())) {
            if (context.getPlayer() != null && !context.getLevel().isClientSide)
                context.getPlayer().displayClientMessage(Msg.of("error.school_property").text(), true);
            return InteractionResult.FAIL;
        }
        return super.place(context);
    }
}
