package net.lunade.copper.gametest;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.lunade.copper.blocks.CopperFilter;
import net.lunade.copper.blocks.CopperFitting;
import net.lunade.copper.blocks.CopperPipe;
import net.lunade.copper.blocks.block_entity.CopperFilterEntity;
import net.lunade.copper.blocks.properties.CopperPipeProperties;
import net.lunade.copper.blocks.properties.PipeFluid;
import net.lunade.copper.menu.CopperFilterMenu;
import net.lunade.copper.registry.RegisterBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Tests for fittings that join each other and for copper filters.
 * All of them build their own setup inside the empty template.
 */
public class CopperFilterGameTest implements FabricGameTest {

    private static BlockState pipe(Direction facing) {
        return RegisterBlocks.WAXED_COPPER_PIPE.defaultBlockState().setValue(CopperPipe.FACING, facing);
    }

    /**
     * Places a block the way a player would, so that it joins its neighbours.
     */
    private static void place(GameTestHelper helper, BlockPos pos, Block block) {
        BlockPos absolute = helper.absolutePos(pos);
        helper.getLevel().setBlockAndUpdate(absolute, Block.updateFromNeighbourShapes(block.defaultBlockState(), helper.getLevel(), absolute));
    }

    private static Container barrel(GameTestHelper helper, BlockPos pos, ItemStack... contents) {
        helper.setBlock(pos, Blocks.BARREL);
        Container container = (Container) helper.getBlockEntity(pos);
        for (int i = 0; i < contents.length; i++) {
            container.setItem(i, contents[i]);
        }
        return container;
    }

    private static int count(Container container, Item item) {
        return container.countItem(item);
    }

    private static CopperFilterEntity filter(GameTestHelper helper, BlockPos pos) {
        return (CopperFilterEntity) helper.getBlockEntity(pos);
    }

    private static void allowOnly(CopperFilterEntity filter, Direction side, Item item) {
        CopperFilterEntity.SideFilter sideFilter = filter.getSideFilter(side);
        sideFilter.getSamples().setItem(0, new ItemStack(item));
        sideFilter.setWhitelist(true);
    }

    private static void holdBack(CopperFilterEntity filter, Direction side, Item item) {
        CopperFilterEntity.SideFilter sideFilter = filter.getSideFilter(side);
        sideFilter.getSamples().setItem(0, new ItemStack(item));
        sideFilter.setWhitelist(false);
    }

    /**
     * barrel -> pipe -> fitting -> fitting -> fitting -> pipe -> barrel
     */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
    public void joinedFittingsPassItemsOn(GameTestHelper helper) {
        barrel(helper, new BlockPos(0, 2, 1), new ItemStack(Items.DIAMOND, 8));
        helper.setBlock(new BlockPos(1, 2, 1), pipe(Direction.EAST));
        place(helper, new BlockPos(2, 2, 1), RegisterBlocks.COPPER_FITTING);
        place(helper, new BlockPos(3, 2, 1), RegisterBlocks.EXPOSED_COPPER_FITTING);
        place(helper, new BlockPos(4, 2, 1), RegisterBlocks.WAXED_COPPER_FITTING);
        helper.setBlock(new BlockPos(5, 2, 1), pipe(Direction.EAST));
        Container target = barrel(helper, new BlockPos(6, 2, 1));

        BlockState first = helper.getBlockState(new BlockPos(2, 2, 1));
        BlockState middle = helper.getBlockState(new BlockPos(3, 2, 1));
        helper.assertTrue(CopperFitting.isConnected(first, Direction.EAST), "The first fitting should join the one east of it");
        helper.assertTrue(!CopperFitting.isConnected(first, Direction.WEST), "A fitting should not show a joint towards a pipe");
        helper.assertTrue(CopperFitting.isConnected(middle, Direction.EAST) && CopperFitting.isConnected(middle, Direction.WEST), "The middle fitting should join both neighbours");

        helper.succeedWhen(() -> helper.assertTrue(count(target, Items.DIAMOND) == 8, "Not all diamonds arrived: " + count(target, Items.DIAMOND)));
    }

    /**
     * A fitting with nothing behind it hands its items back instead of keeping them.
     */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void deadEndFittingReturnsItems(GameTestHelper helper) {
        barrel(helper, new BlockPos(0, 2, 1), new ItemStack(Items.DIAMOND, 8));
        helper.setBlock(new BlockPos(1, 2, 1), pipe(Direction.EAST));
        place(helper, new BlockPos(2, 2, 1), RegisterBlocks.WAXED_COPPER_FITTING);
        place(helper, new BlockPos(2, 2, 2), RegisterBlocks.WAXED_COPPER_FITTING);
        place(helper, new BlockPos(2, 2, 3), RegisterBlocks.WAXED_COPPER_FITTING);
        helper.setBlock(new BlockPos(3, 2, 1), pipe(Direction.EAST));
        Container target = barrel(helper, new BlockPos(4, 2, 1));

        helper.succeedWhen(() -> helper.assertTrue(count(target, Items.DIAMOND) == 8, "Not all diamonds arrived: " + count(target, Items.DIAMOND)));
    }

    /**
     * One input, two outputs: diamonds east, everything else south.
     */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void filterSortsBySide(GameTestHelper helper) {
        barrel(helper, new BlockPos(0, 2, 1), new ItemStack(Items.DIAMOND, 6), new ItemStack(Items.COBBLESTONE, 6), new ItemStack(Items.DIAMOND_SWORD));
        helper.setBlock(new BlockPos(1, 2, 1), pipe(Direction.EAST));
        place(helper, new BlockPos(2, 2, 1), RegisterBlocks.COPPER_FILTER);
        helper.setBlock(new BlockPos(3, 2, 1), pipe(Direction.EAST));
        Container diamonds = barrel(helper, new BlockPos(4, 2, 1));
        helper.setBlock(new BlockPos(2, 2, 2), pipe(Direction.SOUTH));
        Container rest = barrel(helper, new BlockPos(2, 2, 3));

        BlockState state = helper.getBlockState(new BlockPos(2, 2, 1));
        helper.assertTrue(CopperFitting.isConnected(state, Direction.WEST), "A filter should join the pipe that feeds it");
        helper.assertTrue(CopperFitting.isConnected(state, Direction.EAST) && CopperFitting.isConnected(state, Direction.SOUTH), "A filter should join the pipes that lead away");
        helper.assertTrue(!CopperFitting.isConnected(state, Direction.UP) && !CopperFitting.isConnected(state, Direction.NORTH), "A filter should not join air");

        CopperFilterEntity filter = filter(helper, new BlockPos(2, 2, 1));
        allowOnly(filter, Direction.EAST, Items.DIAMOND);
        holdBack(filter, Direction.SOUTH, Items.DIAMOND);

        helper.succeedWhen(() -> {
            helper.assertTrue(count(diamonds, Items.DIAMOND) == 6, "Diamonds east: " + count(diamonds, Items.DIAMOND));
            helper.assertTrue(count(rest, Items.COBBLESTONE) == 6, "Cobblestone south: " + count(rest, Items.COBBLESTONE));
            helper.assertTrue(count(rest, Items.DIAMOND_SWORD) == 1, "The sword should go south");
            helper.assertTrue(count(diamonds, Items.COBBLESTONE) == 0 && count(rest, Items.DIAMOND) == 0, "Items went through the wrong side");
        });
    }

    /**
     * The side a pipe feeds into only lets in what it is set to.
     */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
    public void filterHoldsBackOnTheWayIn(GameTestHelper helper) {
        Container source = barrel(helper, new BlockPos(0, 2, 1), new ItemStack(Items.COBBLESTONE, 4), new ItemStack(Items.DIAMOND, 4));
        helper.setBlock(new BlockPos(1, 2, 1), pipe(Direction.EAST));
        place(helper, new BlockPos(2, 2, 1), RegisterBlocks.WAXED_COPPER_FILTER);
        helper.setBlock(new BlockPos(3, 2, 1), pipe(Direction.EAST));
        Container target = barrel(helper, new BlockPos(4, 2, 1));

        allowOnly(filter(helper, new BlockPos(2, 2, 1)), Direction.WEST, Items.DIAMOND);

        helper.runAfterDelay(200, () -> {
            Container pipe = (Container) helper.getBlockEntity(new BlockPos(1, 2, 1));
            helper.assertTrue(count(target, Items.DIAMOND) == 4, "Diamonds that arrived: " + count(target, Items.DIAMOND));
            helper.assertTrue(count(target, Items.COBBLESTONE) == 0, "Cobblestone got past the filter");
            helper.assertTrue(count(source, Items.COBBLESTONE) + count(pipe, Items.COBBLESTONE) == 4, "Cobblestone went missing");
            helper.succeed();
        });
    }

    /**
     * A filter next to a line of fittings only takes what its side towards the line allows.
     */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 800)
    public void filterBranchesOffFittingLine(GameTestHelper helper) {
        barrel(helper, new BlockPos(0, 2, 1), new ItemStack(Items.DIAMOND, 6), new ItemStack(Items.COBBLESTONE, 6));
        helper.setBlock(new BlockPos(1, 2, 1), pipe(Direction.EAST));
        place(helper, new BlockPos(2, 2, 1), RegisterBlocks.WAXED_COPPER_FITTING);
        helper.setBlock(new BlockPos(4, 2, 1), pipe(Direction.EAST));
        Container rest = barrel(helper, new BlockPos(5, 2, 1));

        place(helper, new BlockPos(2, 2, 2), RegisterBlocks.WAXED_COPPER_FILTER);
        helper.setBlock(new BlockPos(2, 2, 3), pipe(Direction.SOUTH));
        Container diamonds = barrel(helper, new BlockPos(2, 2, 4));

        helper.assertTrue(CopperFitting.isConnected(helper.getBlockState(new BlockPos(2, 2, 1)), Direction.SOUTH), "A fitting should join a filter");
        CopperFilterEntity filter = filter(helper, new BlockPos(2, 2, 2));
        allowOnly(filter, Direction.NORTH, Items.DIAMOND);
        // keep diamonds out of the main line, so that the result does not depend on chance
        place(helper, new BlockPos(3, 2, 1), RegisterBlocks.WAXED_COPPER_FILTER);
        holdBack(filter(helper, new BlockPos(3, 2, 1)), Direction.WEST, Items.DIAMOND);

        helper.succeedWhen(() -> {
            helper.assertTrue(count(diamonds, Items.DIAMOND) == 6, "Diamonds in the branch: " + count(diamonds, Items.DIAMOND));
            helper.assertTrue(count(rest, Items.COBBLESTONE) == 6, "Cobblestone at the end of the line: " + count(rest, Items.COBBLESTONE));
            helper.assertTrue(count(diamonds, Items.COBBLESTONE) == 0 && count(rest, Items.DIAMOND) == 0, "Items went the wrong way");
        });
    }

    /**
     * Water passes from fitting to fitting and stops when the source is gone.
     */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
    public void joinedFittingsCarryWater(GameTestHelper helper) {
        BlockPos source = new BlockPos(1, 2, 1);
        BlockPos second = new BlockPos(2, 2, 1);
        BlockPos third = new BlockPos(3, 2, 1);
        BlockPos pipe = new BlockPos(4, 2, 1);
        place(helper, source, RegisterBlocks.WAXED_COPPER_FITTING);
        place(helper, second, RegisterBlocks.WAXED_COPPER_FITTING);
        place(helper, third, RegisterBlocks.WAXED_COPPER_FITTING);
        helper.setBlock(pipe, pipe(Direction.EAST));
        helper.setBlock(source, helper.getBlockState(source).setValue(BlockStateProperties.WATERLOGGED, true));

        helper.runAfterDelay(60, () -> {
            helper.assertTrue(helper.getBlockState(third).getValue(CopperPipeProperties.FLUID) == PipeFluid.WATER, "Water should reach the last fitting");
            helper.assertTrue(helper.getBlockState(pipe).getValue(CopperPipeProperties.FLUID) == PipeFluid.WATER, "Water should reach the pipe behind the fittings");
            helper.setBlock(source, helper.getBlockState(source).setValue(BlockStateProperties.WATERLOGGED, false));
            CopperFitting.updateBlockEntityValues(helper.getLevel(), helper.absolutePos(source), helper.getBlockState(source));
            helper.runAfterDelay(100, () -> {
                for (BlockPos pos : new BlockPos[]{source, second, third, pipe}) {
                    helper.assertTrue(helper.getBlockState(pos).getValue(CopperPipeProperties.FLUID) == PipeFluid.NONE, "Water should be gone at " + pos);
                }
                helper.succeed();
            });
        });
    }

    /**
     * Right-clicking a joined side opens its settings; the sample slots never take the player's items.
     */
    @GameTest(template = EMPTY_STRUCTURE)
    public void joinedSideOpensFilterSettings(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 1);
        place(helper, pos, RegisterBlocks.COPPER_FILTER);
        helper.setBlock(new BlockPos(3, 2, 1), pipe(Direction.EAST));
        BlockPos absolute = helper.absolutePos(pos);
        BlockState state = helper.getBlockState(pos);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setPos(Vec3.atCenterOf(absolute.above()));

        // a side with nothing attached behaves like a plain fitting
        BlockHitResult freeSide = new BlockHitResult(Vec3.atCenterOf(absolute).add(-0.34375, 0, 0), Direction.WEST, absolute, false);
        state.use(helper.getLevel(), player, InteractionHand.MAIN_HAND, freeSide);
        helper.assertTrue(!(player.containerMenu instanceof CopperFilterMenu), "A side with nothing attached should not open the filter settings");

        // the flange is part of the joined side, whichever of its faces is hit
        BlockHitResult flange = new BlockHitResult(Vec3.atCenterOf(absolute).add(0.45, 0.3125, 0), Direction.UP, absolute, false);
        helper.assertTrue(CopperFilter.getClickedSide(absolute, flange) == Direction.EAST, "A click on the flange should count for its side");
        state.use(helper.getLevel(), player, InteractionHand.MAIN_HAND, flange);
        helper.assertTrue(player.containerMenu instanceof CopperFilterMenu, "A joined side should open the filter settings");

        CopperFilterMenu menu = (CopperFilterMenu) player.containerMenu;
        CopperFilterEntity.SideFilter east = filter(helper, pos).getSideFilter(Direction.EAST);
        menu.setCarried(new ItemStack(Items.DIAMOND, 5));
        menu.clicked(0, 0, ClickType.PICKUP, player);
        helper.assertTrue(east.getSamples().getItem(0).is(Items.DIAMOND) && east.getSamples().getItem(0).getCount() == 1, "The sample slot should remember the item");
        helper.assertTrue(menu.getCarried().getCount() == 5, "Setting a sample must not use up items");
        menu.clicked(0, 0, ClickType.PICKUP_ALL, player);
        helper.assertTrue(menu.getCarried().getCount() == 5, "Samples must not be collectable");
        helper.assertTrue(!east.isWhitelist() && !east.allows(Items.DIAMOND, null) && east.allows(Items.COBBLESTONE, null), "A new side holds back its samples");
        menu.clickMenuButton(player, CopperFilterMenu.BUTTON_TOGGLE_MODE);
        helper.assertTrue(east.isWhitelist() && east.allows(Items.DIAMOND, null) && !east.allows(Items.COBBLESTONE, null), "The switch should turn the list around");
        menu.setCarried(ItemStack.EMPTY);
        menu.clicked(0, 0, ClickType.PICKUP, player);
        helper.assertTrue(east.getSamples().getItem(0).isEmpty(), "An empty hand should clear the sample");
        helper.assertTrue(filter(helper, pos).getSideFilter(Direction.WEST).allows(Items.DIAMOND, null), "Other sides keep their own settings");
        player.closeContainer();
        helper.succeed();
    }
}
