package com.studentphone.block;

import com.mojang.serialization.MapCodec;
import com.studentphone.Registration;
import com.studentphone.network.Payloads;
import com.studentphone.network.Views;
import com.studentphone.school.Msg;
import com.studentphone.school.School;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class DuelHubBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<DuelHubBlock> CODEC = simpleCodec(DuelHubBlock::new);
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 16, 15);

    public DuelHubBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }

    /** A phone registers a challenge. Staff without a phone in hand get the referee screen. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        School school = School.of(sp);
        boolean phone = sp.isHolding(Registration.PHONE.get());
        boolean student = school.data().account(sp.getUUID()).isPresent();
        if (phone && student) {
            level.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.5F, 1.4F);
            Views.sendHub(school, sp, pos, Payloads.HubMode.REGISTER, true);
        } else if (school.isStaff(sp)) {
            Views.sendHub(school, sp, pos, Payloads.HubMode.JUDGE, true);
        } else {
            sp.displayClientMessage(Msg.of(phone ? "error.no_profile" : "duel.scan_first").text(), true);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return SchoolProperty.destroyProgress(player);
    }
}
