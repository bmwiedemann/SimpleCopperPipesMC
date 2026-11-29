package net.lunade.copper.blocks;

import net.lunade.copper.blocks.block_entity.CopperFilterEntity;
import net.lunade.copper.blocks.block_entity.CopperFittingEntity;
import net.lunade.copper.registry.RegisterBlockEntities;
import net.lunade.copper.tag.SimpleCopperPipesItemTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/**
 * A fitting that decides, side by side, which items may pass.
 * Right-clicking a side that is joined to a pipe, fitting or filter opens the settings of that side.
 */
public class CopperFilter extends CopperFitting {
    private static final double CORE_MIN = 2.5D / 16D;
    private static final double CORE_MAX = 13.5D / 16D;
    private static final double EPSILON = 1.0E-4D;

    public CopperFilter(WeatherState weatherState, Properties settings, int cooldown) {
        super(weatherState, settings, cooldown);
    }

    /**
     * The side a click belongs to: the flange it landed on, otherwise the face that was hit.
     */
    @NotNull
    public static Direction getClickedSide(@NotNull BlockPos blockPos, @NotNull BlockHitResult hitResult) {
        Vec3 location = hitResult.getLocation();
        double x = location.x() - blockPos.getX();
        double y = location.y() - blockPos.getY();
        double z = location.z() - blockPos.getZ();
        if (x < CORE_MIN - EPSILON) return Direction.WEST;
        if (x > CORE_MAX + EPSILON) return Direction.EAST;
        if (y < CORE_MIN - EPSILON) return Direction.DOWN;
        if (y > CORE_MAX + EPSILON) return Direction.UP;
        if (z < CORE_MIN - EPSILON) return Direction.NORTH;
        if (z > CORE_MAX + EPSILON) return Direction.SOUTH;
        return hitResult.getDirection();
    }

    @Override
    public boolean connectsTo(@NotNull BlockState blockState, @NotNull Direction direction, @NotNull BlockState neighborState) {
        if (neighborState.getBlock() instanceof CopperPipe) {
            // A pipe that points into the filter or leads away from it.
            return neighborState.getValue(CopperPipe.FACING).getAxis() == direction.getAxis();
        }
        return super.connectsTo(blockState, direction, neighborState);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos blockPos, BlockState blockState) {
        return new CopperFilterEntity(blockPos, blockState);
    }

    @Override
    @NotNull
    protected BlockEntityType<? extends CopperFittingEntity> getFittingEntityType() {
        return RegisterBlockEntities.COPPER_FILTER_ENTITY;
    }

    @Override
    @NotNull
    public InteractionResult use(BlockState blockState, Level level, BlockPos blockPos, @NotNull Player player, InteractionHand hand, BlockHitResult blockHitResult) {
        Direction side = getClickedSide(blockPos, blockHitResult);
        if (isConnected(blockState, side) && !player.getItemInHand(hand).is(SimpleCopperPipesItemTags.IGNORES_COPPER_PIPE_MENU)) {
            if (level.isClientSide) return InteractionResult.SUCCESS;
            if (level.getBlockEntity(blockPos) instanceof CopperFilterEntity filterEntity) {
                player.openMenu(filterEntity.createFilterMenuProvider(side));
            }
            return InteractionResult.CONSUME;
        }
        return super.use(blockState, level, blockPos, player, hand, blockHitResult);
    }
}
