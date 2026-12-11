package dev.handsonarcana.test;

import com.pockyl.diegesis.api.state.SlotRef;
import com.pockyl.diegesis.impl.action.StationAction;
import com.pockyl.diegesis.impl.network.Packets;
import com.pockyl.diegesis.impl.server.StationManager;
import dev.handsonarcana.herbs.HerbBoard;
import dev.handsonarcana.herbs.HerbBoardEntity;
import dev.handsonarcana.recipe.PlantCuttingRecipe;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.entity.BlockEntity;

public final class HerbBoardTests {
    private static final BlockPos AT = new BlockPos(1, 1, 1);

    @GameTest public void onlyOneContinuousCrossingCutsThePlant(GameTestHelper test) {
        var board = Board.open(test);
        var state = board.entity.stationState();
        var plant = new ItemStack(Items.PEONY);
        var level = test.getLevel();
        var recipe = level.recipeAccess().getRecipeFor(PlantCuttingRecipe.TYPE, new SingleRecipeInput(plant), level)
                .orElseThrow().value();
        var line = recipe.cut();
        board.player.inventoryMenu.setCarried(new ItemStack(Items.DIRT));
        board.click(HerbBoard.PLANT);
        test.assertTrue(state.getItem(HerbBoard.PLANT).isEmpty() && board.player.inventoryMenu.getCarried().is(Items.DIRT),
                "Unlisted plants and other items return to the cursor");
        board.player.inventoryMenu.setCarried(plant);
        board.click(HerbBoard.PLANT);
        var sequence = test.startSequence();
        sequence.thenExecute(() -> board.action("shears_grab", new CompoundTag()))
                .thenExecute(() -> board.move(line.left(), line.z() + 2))
                .thenExecuteAfter(1, () -> board.move(line.x(), line.z() + 2))
                .thenExecuteAfter(1, () -> board.move(line.right(), line.z() + 2))
                .thenExecuteAfter(1, () -> board.move(line.left() - 0.3f, line.z()))
                .thenExecuteAfter(1, () -> board.move(line.right() + 0.3f, line.z()))
                .thenExecuteAfter(1, () -> board.move(line.x(), line.z()))
                .thenExecute(() -> board.action("shears_release", new CompoundTag()))
                .thenExecuteAfter(1, () -> board.move(line.left(), line.z()))
                .thenExecute(() -> {
                    test.assertTrue(state.getItem(HerbBoard.PLANT).is(Items.PEONY) && state.getItem(HerbBoard.CUTTINGS).isEmpty(),
                            "Missing the stem, jumping across or releasing halfway must leave the plant intact");
                    board.action("shears_grab", new CompoundTag());
                    board.move(line.right(), line.z());
                })
                .thenExecuteAfter(1, () -> board.move(line.x(), line.z()))
                .thenExecuteAfter(1, () -> board.move(line.left(), line.z()))
                .thenExecute(() -> {
                    var expected = recipe.result().create();
                    test.assertTrue(state.getItem(HerbBoard.PLANT).isEmpty() && ItemStack.matches(state.getItem(HerbBoard.CUTTINGS), expected),
                            "One uninterrupted cut yields exactly the configured result");
                    var registry = level.registryAccess();
                    var saved = (HerbBoardEntity)BlockEntity.loadStatic(board.entity.getBlockPos(), board.entity.getBlockState(),
                            board.entity.saveWithFullMetadata(registry), registry);
                    test.assertTrue(saved != null && ItemStack.matches(saved.stationState().getItem(HerbBoard.CUTTINGS), expected),
                            "The cuttings survive a save");
                    board.player.inventoryMenu.setCarried(new ItemStack(Items.PEONY));
                    board.click(HerbBoard.PLANT);
                    test.assertTrue(board.player.inventoryMenu.getCarried().is(Items.PEONY) && state.getItem(HerbBoard.PLANT).isEmpty(),
                            "Collect the first result before loading the next plant");
                    board.manager.onLogout(board.player);
                    test.destroyBlock(AT);
                    test.assertItemEntityCountIs(Items.PINK_PETALS, AT, 2, 1);
                }).thenSucceed();
    }

    @GameTest public void anUnfinishedCutCanBeTakenBackAfterClosing(GameTestHelper test) {
        var board = Board.open(test);
        board.player.inventoryMenu.setCarried(new ItemStack(Items.PEONY));
        board.click(HerbBoard.PLANT);
        board.action("shears_grab", new CompoundTag());
        board.move(5.4f, 7.5f);
        board.manager.onLogout(board.player);
        test.assertTrue(board.manager.openWithoutChannelCheck(board.player, board.entity.getBlockPos()), "Reopen board");
        board.move(7.5f, 7.5f);
        test.startSequence().thenExecuteAfter(1, () -> {
            board.move(9.6f, 7.5f);
            board.click(HerbBoard.PLANT);
            test.assertTrue(board.player.inventoryMenu.getCarried().is(Items.PEONY)
                    && board.entity.stationState().getItem(HerbBoard.CUTTINGS).isEmpty(), "A new session cannot finish an old stroke");
            board.manager.onLogout(board.player);
        }).thenSucceed();
    }

    @GameTest public void aDataPackDefinesTheCutAndYieldForLilac(GameTestHelper test) {
        var board = Board.open(test);
        var state = board.entity.stationState();
        var level = test.getLevel();
        var lilac = new ItemStack(Items.LILAC);
        var recipe = level.recipeAccess().getRecipeFor(PlantCuttingRecipe.TYPE, new SingleRecipeInput(lilac), level).orElseThrow();
        var peony = level.recipeAccess().getRecipeFor(PlantCuttingRecipe.TYPE,
                new SingleRecipeInput(new ItemStack(Items.PEONY)), level).orElseThrow().value().cut();
        var line = recipe.value().cut();
        test.assertTrue(recipe.id().identifier().getNamespace().equals("handsonarcana_tests")
                && recipe.value().tool() == Items.SHEARS && Math.abs(line.z() - peony.z()) > 2,
                "The lilac comes from the test datapack and defines its own cutting band");
        board.player.inventoryMenu.setCarried(lilac);
        board.click(HerbBoard.PLANT);
        test.startSequence().thenExecute(() -> board.action("shears_grab", new CompoundTag()))
                .thenExecute(() -> board.move(peony.left(), peony.z()))
                .thenExecuteAfter(1, () -> board.move(peony.x(), peony.z()))
                .thenExecuteAfter(1, () -> board.move(peony.right(), peony.z()))
                .thenExecute(() -> test.assertTrue(state.getItem(HerbBoard.PLANT).is(Items.LILAC) && state.getItem(HerbBoard.CUTTINGS).isEmpty(),
                        "A full pass along the peony line cannot cut lilac"))
                .thenExecuteAfter(1, () -> board.move(line.left(), line.z()))
                .thenExecuteAfter(1, () -> board.move(line.x(), line.z()))
                .thenExecuteAfter(1, () -> board.move(line.right(), line.z()))
                .thenExecute(() -> {
                    board.click(HerbBoard.CUTTINGS);
                    test.assertTrue(ItemStack.matches(board.player.inventoryMenu.getCarried(), new ItemStack(Items.PINK_PETALS, 2))
                            && state.getItem(HerbBoard.PLANT).isEmpty() && state.getItem(HerbBoard.CUTTINGS).isEmpty(),
                            "Only the lilac line yields its two configured petals");
                    board.manager.onLogout(board.player);
                }).thenSucceed();
    }

    private record Board(HerbBoardEntity entity, ServerPlayer player, StationManager manager) {
        static Board open(GameTestHelper test) {
            test.setBlock(AT, HerbBoard.BLOCK);
            var pos = test.absolutePos(AT);
            var player = test.makeMockServerPlayerInLevel();
            player.teleportTo(pos.getX() + .5, pos.getY(), pos.getZ() + 1.5);
            var manager = StationManager.get(test.getLevel().getServer());
            test.assertTrue(manager.openWithoutChannelCheck(player, pos), "Open herb board");
            return new Board(test.getBlockEntity(AT, HerbBoardEntity.class), player, manager);
        }
        void click(SlotRef slot) {
            var click = new StationAction.Click(new StationAction.Target.Station(slot), 0, StationAction.ClickKind.PICKUP);
            manager.handle(player, new Packets.Action(entity.getBlockPos(), click));
        }
        void action(String name, CompoundTag data) {
            manager.handle(player, new Packets.Action(entity.getBlockPos(), new StationAction.Custom(name, data)));
        }
        void move(float x, float z) {
            var sample = new CompoundTag();
            sample.putFloat("x", x);
            sample.putFloat("z", z);
            action("shears_move", sample);
        }
    }
}
