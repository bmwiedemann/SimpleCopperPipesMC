package net.lunade.copper.blocks.block_entity;

import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.lunade.copper.blocks.CopperFitting;
import net.lunade.copper.blocks.block_entity.pipe_nbt.MoveablePipeDataHandler;
import net.lunade.copper.config.SimpleCopperPipesConfig;
import net.lunade.copper.registry.RegisterBlockEntities;
import net.lunade.copper.registry.RegisterPipeNbtMethods;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;

public class CopperFittingEntity extends AbstractSimpleCopperBlockEntity {

    private static final int MAX_TRANSFER_AMOUNT = 1;

    private static final byte NO_ORIGIN = -1;

    public int transferCooldown;
    /**
     * For each slot the side through which its items arrived from another fitting, or {@link #NO_ORIGIN}.
     * Items are not handed straight back to the fitting they came from while there is another way out.
     */
    private final byte[] slotOrigins;

    public CopperFittingEntity(BlockPos blockPos, BlockState blockState) {
        this(RegisterBlockEntities.COPPER_FITTING_ENTITY, blockPos, blockState);
    }

    protected CopperFittingEntity(BlockEntityType<?> blockEntityType, BlockPos blockPos, BlockState blockState) {
        super(blockEntityType, blockPos, blockState, MOVE_TYPE.FROM_FITTING);
        this.slotOrigins = new byte[this.getContainerSize()];
        Arrays.fill(this.slotOrigins, NO_ORIGIN);
    }

    public static boolean canTransfer(@NotNull Level level, BlockPos pos, Direction direction, boolean to) {
        BlockState blockState = level.getBlockState(pos);
        return level.getBlockEntity(pos) instanceof CopperPipeEntity pipe && (!to || pipe.transferCooldown <= 0) && blockState.hasProperty(BlockStateProperties.FACING) && blockState.getValue(BlockStateProperties.FACING) == direction;
    }

    @Override
    public void setItem(int i, ItemStack itemStack) {
        this.unpackLootTable(null);
        if (itemStack != null) {
            this.getItems().set(i, itemStack);
            if (itemStack.getCount() > this.getMaxStackSize()) {
                itemStack.setCount(this.getMaxStackSize());
            }
        }
    }

    @Override
    public void serverTick(@NotNull Level level, @NotNull BlockPos blockPos, @NotNull BlockState blockState) {
        super.serverTick(level, blockPos, blockState);
        if (!level.isClientSide) {
            if (this.transferCooldown > 0) {
                --this.transferCooldown;
            } else {
                this.fittingMove(level, blockPos, blockState);
            }
        }
    }

    public void fittingMove(@NotNull Level level, BlockPos blockPos, @NotNull BlockState blockState) {
        boolean bl1 = blockState.hasProperty(BlockStateProperties.POWERED) && !blockState.getValue(BlockStateProperties.POWERED) && this.moveOut(level, blockPos, level.random);
        boolean bl2 = this.moveIn(level, blockPos, level.random);
        if (bl1 || bl2) {
            setCooldown(blockState);
            setChanged(level, blockPos, blockState);
        }
    }

    private boolean moveIn(Level level, @NotNull BlockPos blockPos, RandomSource randomSource) {
        boolean result = false;
        for (Direction direction : Util.shuffledCopy(Direction.values(), randomSource)) {
            Direction opposite = direction.getOpposite();
            BlockPos offsetOppPos = blockPos.relative(opposite);
            Storage<ItemVariant> inventory = CopperPipeEntity.getStorageAt(level, offsetOppPos, direction);
            Storage<ItemVariant> fittingInventory = CopperPipeEntity.getStorageAt(level, blockPos, opposite);
            if (inventory != null && fittingInventory != null && canTransfer(level, offsetOppPos, direction, false)) {
                for (StorageView<ItemVariant> storageView : inventory) {
                    if (!storageView.isResourceBlank() && storageView.getAmount() > 0) {
                        var resource = storageView.getResource();
                        if (!this.canPass(opposite, resource)) continue;
                        Transaction transaction = Transaction.openOuter();
                        long extracted = inventory.extract(resource, MAX_TRANSFER_AMOUNT, transaction);
                        if (extracted > 0) {
                            long inserted = CopperPipeEntity.addItem(resource, fittingInventory, transaction);
                            if (inserted > 0) {
                                transaction.commit(); // applies the changes
                                result = true;
                            }
                        }
                        transaction.close(); // if it cant commit, close it.
                        // make sure to close instead of commit bc the item would be deleted
                    }
                }
            }
        }
        return result;
    }

    private boolean moveOut(Level level, @NotNull BlockPos blockPos, RandomSource random) {
        boolean result = false;
        this.forgetOriginsOfEmptySlots();
        for (Direction direction : Util.shuffledCopy(Direction.values(), random)) {
            BlockPos offsetPos = blockPos.relative(direction);
            Direction opposite = direction.getOpposite();
            if (level.getBlockEntity(offsetPos) instanceof CopperFittingEntity otherFitting) {
                result |= this.moveToFitting(level, blockPos, otherFitting, direction);
                continue;
            }
            Storage<ItemVariant> inventory = ItemStorage.SIDED.find(level, offsetPos, level.getBlockState(offsetPos), level.getBlockEntity(offsetPos), opposite);
            Storage<ItemVariant> fittingInventory = ItemStorage.SIDED.find(level, blockPos, level.getBlockState(blockPos), level.getBlockEntity(blockPos), direction);
            if (inventory != null && fittingInventory != null && canTransfer(level, offsetPos, direction, true)) {
                for (StorageView<ItemVariant> storageView : fittingInventory) {
                    if (!storageView.isResourceBlank() && storageView.getAmount() > 0) {
                        var resource = storageView.getResource();
                        if (!this.canPass(direction, resource)) continue;
                        Transaction transaction = Transaction.openOuter();
                        long inserted = inventory.insert(resource, MAX_TRANSFER_AMOUNT, transaction);
                        if (inserted > 0) { // successfully inserted item
                            long extracted = fittingInventory.extract(resource, MAX_TRANSFER_AMOUNT, transaction);
                            if (extracted > 0) {
                                transaction.commit(); // applies the changes
                                result = true;
                            }
                        }
                        transaction.close(); // if it can't commit, close it.
                        // make sure to close instead of commit bc the item would be deleted
                    }
                }
            }
        }
        return result;
    }

    /**
     * Whether the given item may pass through the given side of this fitting, in either direction.
     */
    public boolean canPass(@NotNull Direction side, @NotNull ItemStack itemStack) {
        return true;
    }

    public boolean canPass(@NotNull Direction side, @NotNull ItemVariant itemVariant) {
        return true;
    }

    /**
     * Hands one item of each stack to the fitting on the given side.
     */
    private boolean moveToFitting(@NotNull Level level, @NotNull BlockPos blockPos, @NotNull CopperFittingEntity otherFitting, @NotNull Direction direction) {
        Direction entrySide = direction.getOpposite();
        boolean result = false;
        for (int slot = 0; slot < this.getContainerSize(); slot++) {
            ItemStack itemStack = this.getItem(slot);
            if (itemStack.isEmpty() || !this.canPass(direction, itemStack) || !otherFitting.canPass(entrySide, itemStack)) {
                continue;
            }
            if (this.slotOrigins[slot] == direction.get3DDataValue() && this.hasOtherWayOut(level, blockPos, direction, itemStack)) {
                continue;
            }
            if (otherFitting.acceptFromFitting(itemStack, entrySide)) {
                itemStack.shrink(1);
                if (itemStack.isEmpty()) {
                    this.setItem(slot, ItemStack.EMPTY);
                    this.slotOrigins[slot] = NO_ORIGIN;
                }
                result = true;
            }
        }
        if (result) {
            otherFitting.setChanged();
        }
        return result;
    }

    /**
     * Whether the item could leave this fitting on a side other than the given one.
     */
    private boolean hasOtherWayOut(@NotNull Level level, @NotNull BlockPos blockPos, @NotNull Direction excluded, @NotNull ItemStack itemStack) {
        for (Direction direction : Direction.values()) {
            if (direction == excluded || !this.canPass(direction, itemStack)) {
                continue;
            }
            BlockPos offsetPos = blockPos.relative(direction);
            if (level.getBlockEntity(offsetPos) instanceof CopperFittingEntity otherFitting) {
                if (otherFitting.canPass(direction.getOpposite(), itemStack)) {
                    return true;
                }
            } else if (canTransfer(level, offsetPos, direction, false)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Takes one item that another fitting pushes in through the given side.
     */
    private boolean acceptFromFitting(@NotNull ItemStack itemStack, @NotNull Direction entrySide) {
        this.unpackLootTable(null);
        byte origin = (byte) entrySide.get3DDataValue();
        for (int slot = 0; slot < this.getContainerSize(); slot++) {
            ItemStack present = this.getItems().get(slot);
            if (!present.isEmpty() && this.slotOrigins[slot] == origin
                    && present.getCount() < Math.min(present.getMaxStackSize(), this.getMaxStackSize())
                    && ItemStack.isSameItemSameTags(present, itemStack)) {
                present.grow(1);
                return true;
            }
        }
        for (int slot = 0; slot < this.getContainerSize(); slot++) {
            if (this.getItems().get(slot).isEmpty()) {
                this.getItems().set(slot, itemStack.copyWithCount(1));
                this.slotOrigins[slot] = origin;
                return true;
            }
        }
        return false;
    }

    private void forgetOriginsOfEmptySlots() {
        for (int slot = 0; slot < this.slotOrigins.length; slot++) {
            if (this.slotOrigins[slot] != NO_ORIGIN && this.getItems().get(slot).isEmpty()) {
                this.slotOrigins[slot] = NO_ORIGIN;
            }
        }
    }

    public void setCooldown(@NotNull BlockState state) {
        int i = 2;
        if (state.getBlock() instanceof CopperFitting fitting) {
            i = fitting.cooldown;
        }
        this.transferCooldown = i;
    }

    @Override
    public boolean canAcceptMoveableNbt(MOVE_TYPE moveType, Direction moveDirection, BlockState fromState) {
        if (moveType == MOVE_TYPE.FROM_FITTING) {
            return false;
        } else if (moveType == MOVE_TYPE.FROM_PIPE) {
            return moveDirection == fromState.getValue(BlockStateProperties.FACING);
        }
        return false;
    }

    @Override
    public boolean canAcceptMoveableNbt(MOVE_TYPE moveType, Direction moveDirection, BlockState fromState, MoveablePipeDataHandler.SaveableMovablePipeNbt nbt) {
        if (moveType == MOVE_TYPE.FROM_FITTING) {
            // Joined fittings share what they carry. Only fluids: these weaken with every block and so cannot bounce forever.
            ResourceLocation id = nbt.getNbtID();
            return RegisterPipeNbtMethods.WATER.equals(id) || RegisterPipeNbtMethods.LAVA.equals(id) || RegisterPipeNbtMethods.SMOKE.equals(id);
        }
        return super.canAcceptMoveableNbt(moveType, moveDirection, fromState, nbt);
    }

    @Override
    public void updateBlockEntityValues(Level level, BlockPos pos, @NotNull BlockState state) {
        if (state.getBlock() instanceof CopperFitting) {
            this.canWater = state.getValue(BlockStateProperties.WATERLOGGED) && SimpleCopperPipesConfig.get().carryWater;
        }
    }

    @Override
    public void load(@NotNull CompoundTag nbtCompound) {
        super.load(nbtCompound);
        this.transferCooldown = nbtCompound.getInt("transferCooldown");
        Arrays.fill(this.slotOrigins, NO_ORIGIN);
        if (nbtCompound.contains("slotOrigins", Tag.TAG_BYTE_ARRAY)) {
            byte[] saved = nbtCompound.getByteArray("slotOrigins");
            for (int slot = 0; slot < Math.min(saved.length, this.slotOrigins.length); slot++) {
                this.slotOrigins[slot] = saved[slot] >= 0 && saved[slot] < Direction.values().length ? saved[slot] : NO_ORIGIN;
            }
        }
    }

    @Override
    protected void saveAdditional(@NotNull CompoundTag nbtCompound) {
        super.saveAdditional(nbtCompound);
        nbtCompound.putInt("transferCooldown", this.transferCooldown);
        nbtCompound.putByteArray("slotOrigins", this.slotOrigins.clone());
    }

}
