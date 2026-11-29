package net.lunade.copper.blocks.block_entity;

import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.lunade.copper.menu.CopperFilterMenu;
import net.lunade.copper.registry.RegisterBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

public class CopperFilterEntity extends CopperFittingEntity implements WorldlyContainer {
    public static final int FILTER_SLOTS = 9;
    private static final Direction[] DIRECTIONS = Direction.values();
    private static final int[] SLOTS = {0, 1, 2, 3, 4};

    private final SideFilter[] sideFilters = new SideFilter[DIRECTIONS.length];

    public CopperFilterEntity(BlockPos blockPos, BlockState blockState) {
        super(RegisterBlockEntities.COPPER_FILTER_ENTITY, blockPos, blockState);
        for (int i = 0; i < this.sideFilters.length; i++) {
            this.sideFilters[i] = new SideFilter();
        }
    }

    @NotNull
    public SideFilter getSideFilter(@NotNull Direction side) {
        return this.sideFilters[side.get3DDataValue()];
    }

    @Override
    public boolean canPass(@NotNull Direction side, @NotNull ItemStack itemStack) {
        return this.getSideFilter(side).allows(itemStack.getItem(), itemStack.getTag());
    }

    @Override
    public boolean canPass(@NotNull Direction side, @NotNull ItemVariant itemVariant) {
        return this.getSideFilter(side).allows(itemVariant.getItem(), itemVariant.getNbt());
    }

    @NotNull
    public MenuProvider createFilterMenuProvider(@NotNull Direction side) {
        Component title = Component.translatable("container.simple_copper_pipes.copper_filter", Component.translatable("side.simple_copper_pipes." + side.getName()));
        return new SimpleMenuProvider((containerId, inventory, player) -> new CopperFilterMenu(containerId, inventory, this, side), title);
    }

    // Hoppers and other inventory users obey the settings of the side they reach in through.

    @Override
    public int @NotNull [] getSlotsForFace(@NotNull Direction side) {
        return SLOTS;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, @NotNull ItemStack itemStack, @Nullable Direction side) {
        return side == null || this.canPass(side, itemStack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, @NotNull ItemStack itemStack, @NotNull Direction side) {
        return this.canPass(side, itemStack);
    }

    @Override
    public void load(@NotNull CompoundTag nbtCompound) {
        super.load(nbtCompound);
        for (SideFilter sideFilter : this.sideFilters) {
            sideFilter.clear();
        }
        ListTag sides = nbtCompound.getList("sideFilters", Tag.TAG_COMPOUND);
        for (int i = 0; i < sides.size(); i++) {
            CompoundTag sideTag = sides.getCompound(i);
            int side = sideTag.getByte("Side");
            if (side >= 0 && side < this.sideFilters.length) {
                this.sideFilters[side].load(sideTag);
            }
        }
    }

    @Override
    protected void saveAdditional(@NotNull CompoundTag nbtCompound) {
        super.saveAdditional(nbtCompound);
        ListTag sides = new ListTag();
        for (int side = 0; side < this.sideFilters.length; side++) {
            SideFilter sideFilter = this.sideFilters[side];
            if (!sideFilter.isDefault()) {
                CompoundTag sideTag = new CompoundTag();
                sideTag.putByte("Side", (byte) side);
                sideFilter.save(sideTag);
                sides.add(sideTag);
            }
        }
        nbtCompound.put("sideFilters", sides);
    }

    /**
     * What may pass one side of a filter: a list of sample items that is either the only thing let through or the only thing held back.
     * A fresh side holds back nothing.
     */
    public final class SideFilter {
        private final SimpleContainer samples = new SimpleContainer(FILTER_SLOTS) {
            @Override
            public int getMaxStackSize() {
                return 1;
            }
        };
        private boolean whitelist;
        private boolean matchNbt;
        private final ContainerData data = new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case CopperFilterMenu.DATA_WHITELIST -> SideFilter.this.whitelist ? 1 : 0;
                    case CopperFilterMenu.DATA_MATCH_NBT -> SideFilter.this.matchNbt ? 1 : 0;
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {
                switch (index) {
                    case CopperFilterMenu.DATA_WHITELIST -> SideFilter.this.setWhitelist(value != 0);
                    case CopperFilterMenu.DATA_MATCH_NBT -> SideFilter.this.setMatchNbt(value != 0);
                    default -> {
                    }
                }
            }

            @Override
            public int getCount() {
                return CopperFilterMenu.DATA_COUNT;
            }
        };

        private SideFilter() {
            this.samples.addListener(container -> CopperFilterEntity.this.setChanged());
        }

        public boolean allows(@NotNull Item item, @Nullable CompoundTag tag) {
            boolean listed = false;
            for (int slot = 0; slot < FILTER_SLOTS; slot++) {
                ItemStack sample = this.samples.getItem(slot);
                if (!sample.isEmpty() && sample.is(item) && (!this.matchNbt || Objects.equals(sample.getTag(), tag))) {
                    listed = true;
                    break;
                }
            }
            return listed == this.whitelist;
        }

        @NotNull
        public SimpleContainer getSamples() {
            return this.samples;
        }

        @NotNull
        public ContainerData getData() {
            return this.data;
        }

        public boolean isWhitelist() {
            return this.whitelist;
        }

        public void setWhitelist(boolean whitelist) {
            if (this.whitelist != whitelist) {
                this.whitelist = whitelist;
                CopperFilterEntity.this.setChanged();
            }
        }

        public boolean matchesNbt() {
            return this.matchNbt;
        }

        public void setMatchNbt(boolean matchNbt) {
            if (this.matchNbt != matchNbt) {
                this.matchNbt = matchNbt;
                CopperFilterEntity.this.setChanged();
            }
        }

        private boolean isDefault() {
            return !this.whitelist && !this.matchNbt && this.samples.isEmpty();
        }

        private void clear() {
            this.whitelist = false;
            this.matchNbt = false;
            for (int slot = 0; slot < FILTER_SLOTS; slot++) {
                this.samples.setItem(slot, ItemStack.EMPTY);
            }
        }

        private void load(@NotNull CompoundTag tag) {
            this.whitelist = tag.getBoolean("Whitelist");
            this.matchNbt = tag.getBoolean("MatchNbt");
            ListTag items = tag.getList("Items", Tag.TAG_COMPOUND);
            for (int i = 0; i < items.size(); i++) {
                CompoundTag itemTag = items.getCompound(i);
                int slot = itemTag.getByte("Slot") & 255;
                if (slot < FILTER_SLOTS) {
                    this.samples.setItem(slot, ItemStack.of(itemTag));
                }
            }
        }

        private void save(@NotNull CompoundTag tag) {
            tag.putBoolean("Whitelist", this.whitelist);
            tag.putBoolean("MatchNbt", this.matchNbt);
            ListTag items = new ListTag();
            for (int slot = 0; slot < FILTER_SLOTS; slot++) {
                ItemStack sample = this.samples.getItem(slot);
                if (!sample.isEmpty()) {
                    CompoundTag itemTag = new CompoundTag();
                    itemTag.putByte("Slot", (byte) slot);
                    sample.save(itemTag);
                    items.add(itemTag);
                }
            }
            tag.put("Items", items);
        }
    }
}
