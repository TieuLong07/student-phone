package com.studentphone.block;

import com.studentphone.school.GymService;
import com.studentphone.school.School;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A door that only the school's system opens: no hands, no redstone. Its facing points into the room,
 * so it is placed while standing outside and looking in.
 */
public class SchoolDoorBlock extends DoorBlock {
    public final boolean vip;

    public SchoolDoorBlock(boolean vip, Properties properties) {
        super(BlockSetType.IRON, properties);
        this.vip = vip;
    }

    public static BlockPos lower(BlockState state, BlockPos pos) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos : pos.below();
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp) GymDoors.scan(School.of(sp), sp, lower(state, pos));
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos, boolean isMoving) {}

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (level instanceof ServerLevel server && !newState.is(this) && state.getValue(HALF) == DoubleBlockHalf.LOWER)
            GymService.removeDoor(School.of(server.getServer()), GlobalPos.of(level.dimension(), pos));
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return SchoolProperty.destroyProgress(player);
    }
}
