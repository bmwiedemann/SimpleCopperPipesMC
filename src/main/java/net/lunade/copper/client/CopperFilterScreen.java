package net.lunade.copper.client;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.lunade.copper.menu.CopperFilterMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.NotNull;

@Environment(EnvType.CLIENT)
public class CopperFilterScreen extends AbstractContainerScreen<CopperFilterMenu> {
    // The 3x3 grid of the dispenser is exactly what the nine sample slots need.
    private static final ResourceLocation TEXTURE = new ResourceLocation("textures/gui/container/dispenser.png");
    private static final String KEY = "container.simple_copper_pipes.copper_filter.";

    private Button modeButton;
    private Button nbtButton;
    private boolean shownWhitelist;
    private boolean shownMatchNbt;

    public CopperFilterScreen(CopperFilterMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected void init() {
        super.init();
        this.titleLabelX = (this.imageWidth - this.font.width(this.title)) / 2;
        this.modeButton = this.addRenderableWidget(Button.builder(Component.empty(), button -> this.pressMenuButton(CopperFilterMenu.BUTTON_TOGGLE_MODE))
                .bounds(this.leftPos + 5, this.topPos + 34, 54, 20).build());
        this.nbtButton = this.addRenderableWidget(Button.builder(Component.empty(), button -> this.pressMenuButton(CopperFilterMenu.BUTTON_TOGGLE_NBT))
                .bounds(this.leftPos + 117, this.topPos + 34, 54, 20).build());
        this.updateButtons(true);
    }

    private void pressMenuButton(int id) {
        if (this.minecraft != null && this.minecraft.gameMode != null) {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, id);
        }
    }

    private void updateButtons(boolean force) {
        boolean whitelist = this.menu.isWhitelist();
        boolean matchNbt = this.menu.matchesNbt();
        if (force || whitelist != this.shownWhitelist) {
            this.shownWhitelist = whitelist;
            String mode = whitelist ? "whitelist" : "blacklist";
            this.modeButton.setMessage(Component.translatable(KEY + mode));
            this.modeButton.setTooltip(Tooltip.create(Component.translatable(KEY + mode + ".tooltip")));
        }
        if (force || matchNbt != this.shownMatchNbt) {
            this.shownMatchNbt = matchNbt;
            String nbt = matchNbt ? "nbt_on" : "nbt_off";
            this.nbtButton.setMessage(Component.translatable(KEY + nbt));
            this.nbtButton.setTooltip(Tooltip.create(Component.translatable(KEY + nbt + ".tooltip")));
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        this.updateButtons(false);
    }

    @Override
    public void render(@NotNull GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(guiGraphics);
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        this.renderTooltip(guiGraphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(@NotNull GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        guiGraphics.blit(TEXTURE, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight);
    }
}
