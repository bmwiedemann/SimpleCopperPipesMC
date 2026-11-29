package net.lunade.copper.menu;

import net.lunade.copper.blocks.block_entity.CopperFilterEntity;
import net.lunade.copper.registry.RegisterMenus;
import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The settings of one side of a copper filter: nine sample items and two switches.
 * The sample slots only remember what an item looks like; nothing is taken from the player.
 */
public class CopperFilterMenu extends AbstractContainerMenu {
    public static final int DATA_WHITELIST = 0;
    public static final int DATA_MATCH_NBT = 1;
    public static final int DATA_COUNT = 2;
    public static final int BUTTON_TOGGLE_MODE = 0;
    public static final int BUTTON_TOGGLE_NBT = 1;
    private static final int SAMPLE_SLOTS = CopperFilterEntity.FILTER_SLOTS;

    private final Container samples;
    private final ContainerData data;
    @Nullable
    private final CopperFilterEntity filterEntity;

    /**
     * Client side.
     */
    public CopperFilterMenu(int containerId, @NotNull Inventory inventory) {
        this(containerId, inventory, new SimpleContainer(SAMPLE_SLOTS), new SimpleContainerData(DATA_COUNT), null);
    }

    public CopperFilterMenu(int containerId, @NotNull Inventory inventory, @NotNull CopperFilterEntity filterEntity, @NotNull Direction side) {
        this(containerId, inventory, filterEntity.getSideFilter(side).getSamples(), filterEntity.getSideFilter(side).getData(), filterEntity);
    }

    private CopperFilterMenu(int containerId, @NotNull Inventory inventory, @NotNull Container samples, @NotNull ContainerData data, @Nullable CopperFilterEntity filterEntity) {
        super(RegisterMenus.COPPER_FILTER, containerId);
        checkContainerSize(samples, SAMPLE_SLOTS);
        checkContainerDataCount(data, DATA_COUNT);
        this.samples = samples;
        this.data = data;
        this.filterEntity = filterEntity;

        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 3; column++) {
                this.addSlot(new SampleSlot(samples, column + row * 3, 62 + column * 18, 17 + row * 18));
            }
        }
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                this.addSlot(new Slot(inventory, column + row * 9 + 9, 8 + column * 18, 84 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            this.addSlot(new Slot(inventory, column, 8 + column * 18, 142));
        }
        this.addDataSlots(data);
    }

    public boolean isWhitelist() {
        return this.data.get(DATA_WHITELIST) != 0;
    }

    public boolean matchesNbt() {
        return this.data.get(DATA_MATCH_NBT) != 0;
    }

    @Override
    public boolean clickMenuButton(@NotNull Player player, int id) {
        switch (id) {
            case BUTTON_TOGGLE_MODE -> this.data.set(DATA_WHITELIST, this.isWhitelist() ? 0 : 1);
            case BUTTON_TOGGLE_NBT -> this.data.set(DATA_MATCH_NBT, this.matchesNbt() ? 0 : 1);
            default -> {
                return false;
            }
        }
        this.broadcastChanges();
        return true;
    }

    @Override
    public void clicked(int slotId, int button, @NotNull ClickType clickType, @NotNull Player player) {
        if (slotId >= 0 && slotId < SAMPLE_SLOTS && clickType != ClickType.QUICK_CRAFT) {
            if (clickType == ClickType.PICKUP || clickType == ClickType.QUICK_MOVE) {
                ItemStack carried = this.getCarried();
                boolean clear = carried.isEmpty() || button != 0 || clickType == ClickType.QUICK_MOVE;
                this.samples.setItem(slotId, clear ? ItemStack.EMPTY : carried.copyWithCount(1));
            }
            return;
        }
        super.clicked(slotId, button, clickType, player);
    }

    /**
     * Shift-clicking an item of the player adds it as a sample.
     */
    @Override
    @NotNull
    public ItemStack quickMoveStack(@NotNull Player player, int index) {
        if (index >= SAMPLE_SLOTS && index < this.slots.size()) {
            ItemStack itemStack = this.slots.get(index).getItem();
            if (!itemStack.isEmpty()) {
                int free = -1;
                for (int slot = 0; slot < SAMPLE_SLOTS; slot++) {
                    ItemStack sample = this.samples.getItem(slot);
                    if (ItemStack.isSameItemSameTags(sample, itemStack)) {
                        return ItemStack.EMPTY;
                    }
                    if (sample.isEmpty() && free < 0) {
                        free = slot;
                    }
                }
                if (free >= 0) {
                    this.samples.setItem(free, itemStack.copyWithCount(1));
                }
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canTakeItemForPickAll(@NotNull ItemStack itemStack, @NotNull Slot slot) {
        return slot.container != this.samples && super.canTakeItemForPickAll(itemStack, slot);
    }

    @Override
    public boolean canDragTo(@NotNull Slot slot) {
        return slot.container != this.samples && super.canDragTo(slot);
    }

    @Override
    public boolean stillValid(@NotNull Player player) {
        return this.filterEntity == null || Container.stillValidBlockEntity(this.filterEntity, player);
    }

    private static class SampleSlot extends Slot {
        SampleSlot(Container container, int slot, int x, int y) {
            super(container, slot, x, y);
        }

        @Override
        public boolean mayPlace(@NotNull ItemStack itemStack) {
            return false;
        }

        @Override
        public boolean mayPickup(@NotNull Player player) {
            return false;
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }
}
