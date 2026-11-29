package net.lunade.copper.blocks;

import com.mojang.serialization.MapCodec;
import net.lunade.copper.blocks.block_entity.CopperFittingEntity;
import net.lunade.copper.blocks.properties.CopperPipeProperties;
import net.lunade.copper.blocks.properties.PipeFluid;
import net.lunade.copper.config.SimpleCopperPipesConfig;
import net.lunade.copper.registry.RegisterBlockEntities;
import net.lunade.copper.registry.RegisterStats;
import net.lunade.copper.tag.SimpleCopperPipesItemTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.stats.Stats;
import net.minecraft.util.ParticleUtils;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

public class CopperFitting extends BaseEntityBlock implements SimpleWaterloggedBlock, WeatheringCopper {

    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    public static final EnumProperty<PipeFluid> FLUID = CopperPipeProperties.FLUID;
    public static final BooleanProperty HAS_ELECTRICITY = CopperPipeProperties.HAS_ELECTRICITY;
    public static final BooleanProperty HAS_ITEM = CopperPipeProperties.HAS_ITEM;
    /**
     * One property per side, set while this fitting is joined to the block on that side.
     * Fittings join each other; see {@link #connectsTo(BlockState, Direction, BlockState)}.
     */
    public static final Map<Direction, BooleanProperty> CONNECTION_BY_DIRECTION = PipeBlock.PROPERTY_BY_DIRECTION;
    private static final Direction[] DIRECTIONS = Direction.values();
    private static final VoxelShape FITTING_SHAPE = Block.box(2.5D, 2.5D, 2.5D, 13.5D, 13.5D, 13.5D);
    private static final VoxelShape[] SHAPES = makeShapes();
    public final int cooldown;
    private final WeatherState weatherState;

    public CopperFitting(WeatherState weatherState, Properties settings, int cooldown) {
        super(settings);
        this.weatherState = weatherState;
        this.cooldown = cooldown;
        BlockState defaultState = this.stateDefinition.any().setValue(POWERED, false).setValue(WATERLOGGED, false).setValue(FLUID, PipeFluid.NONE).setValue(HAS_ELECTRICITY, false).setValue(HAS_ITEM, false);
        for (BooleanProperty property : CONNECTION_BY_DIRECTION.values()) {
            defaultState = defaultState.setValue(property, false);
        }
        this.registerDefaultState(defaultState);
    }

    public CopperFitting(Properties settings, int cooldown) {
        this(WeatherState.UNAFFECTED, settings, cooldown);
    }

    public static void updateBlockEntityValues(Level level, BlockPos pos, @NotNull BlockState state) {
        if (state.getBlock() instanceof CopperFitting) {
            BlockEntity entity = level.getBlockEntity(pos);
            if (entity instanceof CopperFittingEntity fitting) {
                fitting.canWater = state.getValue(BlockStateProperties.WATERLOGGED) && SimpleCopperPipesConfig.get().carryWater;
            }
        }
    }

    private static VoxelShape @NotNull [] makeShapes() {
        VoxelShape[] shapes = new VoxelShape[1 << DIRECTIONS.length];
        for (int mask = 0; mask < shapes.length; mask++) {
            VoxelShape shape = FITTING_SHAPE;
            for (Direction direction : DIRECTIONS) {
                if ((mask & (1 << direction.get3DDataValue())) != 0) {
                    shape = Shapes.or(shape, flangeShape(direction));
                }
            }
            shapes[mask] = shape;
        }
        return shapes;
    }

    /**
     * The flange that joins a fitting to the block on the given side.
     */
    @NotNull
    private static VoxelShape flangeShape(@NotNull Direction direction) {
        return switch (direction) {
            case DOWN -> Block.box(3D, 0D, 3D, 13D, 2.5D, 13D);
            case UP -> Block.box(3D, 13.5D, 3D, 13D, 16D, 13D);
            case NORTH -> Block.box(3D, 3D, 0D, 13D, 13D, 2.5D);
            case SOUTH -> Block.box(3D, 3D, 13.5D, 13D, 13D, 16D);
            case WEST -> Block.box(0D, 3D, 3D, 2.5D, 13D, 13D);
            case EAST -> Block.box(13.5D, 3D, 3D, 16D, 13D, 13D);
        };
    }

    /**
     * Whether this fitting joins the neighbouring block on the given side.
     */
    public boolean connectsTo(@NotNull BlockState blockState, @NotNull Direction direction, @NotNull BlockState neighborState) {
        return neighborState.getBlock() instanceof CopperFitting;
    }

    public static boolean isConnected(@NotNull BlockState blockState, @NotNull Direction direction) {
        BooleanProperty property = CONNECTION_BY_DIRECTION.get(direction);
        return blockState.hasProperty(property) && blockState.getValue(property);
    }

    @NotNull
    private static VoxelShape getFittingShape(@NotNull BlockState blockState) {
        int mask = 0;
        for (Direction direction : DIRECTIONS) {
            if (blockState.getValue(CONNECTION_BY_DIRECTION.get(direction))) {
                mask |= 1 << direction.get3DDataValue();
            }
        }
        return SHAPES[mask];
    }

    @Override
    @NotNull
    public VoxelShape getShape(BlockState blockState, BlockGetter blockView, BlockPos blockPos, CollisionContext shapeContext) {
        return getFittingShape(blockState);
    }

    @Override
    @NotNull
    public VoxelShape getInteractionShape(BlockState blockState, BlockGetter blockView, BlockPos blockPos) {
        return getFittingShape(blockState);
    }

    @Override
    public BlockState getStateForPlacement(@NotNull BlockPlaceContext itemPlacementContext) {
        Level level = itemPlacementContext.getLevel();
        BlockPos blockPos = itemPlacementContext.getClickedPos();
        BlockState blockState = this.defaultBlockState()
                .setValue(WATERLOGGED, level.getFluidState(blockPos).getType() == Fluids.WATER)
                .setValue(POWERED, level.hasNeighborSignal(blockPos));
        for (Direction direction : DIRECTIONS) {
            blockState = blockState.setValue(CONNECTION_BY_DIRECTION.get(direction), this.connectsTo(blockState, direction, level.getBlockState(blockPos.relative(direction))));
        }
        return blockState;
    }

    @Override
    @NotNull
    public BlockState updateShape(@NotNull BlockState blockState, Direction direction, BlockState blockState2, LevelAccessor levelAccessor, BlockPos blockPos, BlockPos blockPos2) {
        if (blockState.getValue(WATERLOGGED)) {
            levelAccessor.scheduleTick(blockPos, Fluids.WATER, Fluids.WATER.getTickDelay(levelAccessor));
        }
        boolean electricity = blockState.getValue(HAS_ELECTRICITY);
        if (levelAccessor.getBlockState(blockPos2).getBlock() instanceof LightningRodBlock) {
            if (levelAccessor.getBlockState(blockPos2).getValue(POWERED)) {
                electricity = true;
            }
        }
        return blockState
                .setValue(CONNECTION_BY_DIRECTION.get(direction), this.connectsTo(blockState, direction, blockState2))
                .setValue(HAS_ELECTRICITY, electricity);
    }

    @Override
    @NotNull
    public BlockState rotate(@NotNull BlockState blockState, @NotNull Rotation rotation) {
        BlockState rotated = blockState;
        for (Direction direction : DIRECTIONS) {
            rotated = rotated.setValue(CONNECTION_BY_DIRECTION.get(rotation.rotate(direction)), blockState.getValue(CONNECTION_BY_DIRECTION.get(direction)));
        }
        return rotated;
    }

    @Override
    @NotNull
    public BlockState mirror(@NotNull BlockState blockState, @NotNull Mirror mirror) {
        BlockState mirrored = blockState;
        for (Direction direction : DIRECTIONS) {
            mirrored = mirrored.setValue(CONNECTION_BY_DIRECTION.get(mirror.mirror(direction)), blockState.getValue(CONNECTION_BY_DIRECTION.get(direction)));
        }
        return mirrored;
    }

    @Override
    public void neighborChanged(BlockState blockState, @NotNull Level level, BlockPos blockPos, Block block, BlockPos blockPos2, boolean bl) {
        if (level.hasNeighborSignal(blockPos)) {
            level.setBlockAndUpdate(blockPos, blockState.setValue(CopperFitting.POWERED, true));
        } else {
            level.setBlockAndUpdate(blockPos, blockState.setValue(CopperFitting.POWERED, false));
        }
        updateBlockEntityValues(level, blockPos, blockState);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos blockPos, BlockState blockState) {
        return new CopperFittingEntity(blockPos, blockState);
    }

    @Override
    public boolean propagatesSkylightDown(@NotNull BlockState blockState, BlockGetter blockView, BlockPos blockPos) {
        return blockState.getFluidState().isEmpty();
    }

    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(@NotNull Level level, BlockState blockState, BlockEntityType<T> blockEntityType) {
        if (!level.isClientSide) {
            return createTickerHelper(blockEntityType, this.getFittingEntityType(), (level1, blockPos, blockState1, copperFittingEntity) ->
                    copperFittingEntity.serverTick(level1, blockPos, blockState1)
            );
        }
        return null;
    }

    @NotNull
    protected BlockEntityType<? extends CopperFittingEntity> getFittingEntityType() {
        return RegisterBlockEntities.COPPER_FITTING_ENTITY;
    }

    @Override
    public void setPlacedBy(@NotNull Level level, @NotNull BlockPos blockPos, @NotNull BlockState blockState, LivingEntity livingEntity, @NotNull ItemStack itemStack) {
        super.setPlacedBy(level, blockPos, blockState, livingEntity, itemStack);
        updateBlockEntityValues(level, blockPos, blockState);
    }

    @Override
    @NotNull
    public FluidState getFluidState(@NotNull BlockState blockState) {
        if (blockState.getValue(WATERLOGGED)) {
            return Fluids.WATER.getSource(false);
        }
        return super.getFluidState(blockState);
    }

    @Override
    @NotNull
    public InteractionResult use(BlockState blockState, Level level, BlockPos blockPos, @NotNull Player player, InteractionHand hand, BlockHitResult blockHitResult) {
        if (!SimpleCopperPipesConfig.get().openableFittings) return super.use(blockState, level, blockPos, player, hand, blockHitResult);

        ItemStack stack = player.getItemInHand(hand);
        if (stack.is(SimpleCopperPipesItemTags.IGNORES_COPPER_PIPE_MENU)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) return InteractionResult.SUCCESS;

        BlockEntity blockEntity = level.getBlockEntity(blockPos);
        if (blockEntity instanceof CopperFittingEntity fittingEntity) {
            player.openMenu(fittingEntity);
            player.awardStat(Stats.CUSTOM.get(RegisterStats.INSPECT_FITTING));
        }
        return InteractionResult.CONSUME;
    }

    @Override
    @NotNull
    public RenderShape getRenderShape(BlockState blockState) {
        return RenderShape.MODEL;
    }

    @Override
    public boolean hasAnalogOutputSignal(BlockState blockState) {
        return true;
    }

    @Override
    public int getAnalogOutputSignal(BlockState blockState, @NotNull Level level, BlockPos blockPos) {
        return AbstractContainerMenu.getRedstoneSignalFromBlockEntity(level.getBlockEntity(blockPos));
    }

    @Override
    protected void createBlockStateDefinition(@NotNull StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WATERLOGGED, POWERED, FLUID, HAS_ELECTRICITY, HAS_ITEM);
        CONNECTION_BY_DIRECTION.values().forEach(builder::add);
    }

    @Override
    public boolean isPathfindable(BlockState blockState, BlockGetter blockGetter, BlockPos blockPos, PathComputationType pathComputationType) {
        return false;
    }


    @Override
    public void randomTick(BlockState blockState, ServerLevel serverLevel, BlockPos blockPos, RandomSource random) {
        this.applyChangeOverTime(blockState, serverLevel, blockPos, random);
    }

    @Override
    public boolean isRandomlyTicking(@NotNull BlockState blockState) {
        return WeatheringCopper.getNext(blockState.getBlock()).isPresent();
    }

    @Override
    public void onRemove(BlockState blockState, Level level, BlockPos blockPos, BlockState blockState2, boolean bl) {
        updateBlockEntityValues(level, blockPos, blockState);
        if (blockState.hasBlockEntity() && !(blockState2.getBlock() instanceof CopperFitting)) {
            BlockEntity blockEntity = level.getBlockEntity(blockPos);
            if (blockEntity instanceof CopperFittingEntity) {
                Containers.dropContents(level, blockPos, (CopperFittingEntity) blockEntity);
                level.updateNeighbourForOutputSignal(blockPos, this);
            }
            level.removeBlockEntity(blockPos);
        }
    }

    @Override
    public void animateTick(@NotNull BlockState blockState, Level level, BlockPos blockPos, RandomSource random) {
        if (blockState.getValue(HAS_ELECTRICITY)) {
            ParticleUtils.spawnParticlesAlongAxis(Direction.UP.getAxis(), level, blockPos, 0.55D, ParticleTypes.ELECTRIC_SPARK, UniformInt.of(1, 2));
        }
    }

    @Override
    public WeatherState getAge() {
        return this.weatherState;
    }
}
