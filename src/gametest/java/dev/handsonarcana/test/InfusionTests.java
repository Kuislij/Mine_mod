package dev.handsonarcana.test;

import com.pockyl.diegesis.api.state.SlotRef;
import com.pockyl.diegesis.api.state.TankContents;
import com.pockyl.diegesis.impl.action.StationAction;
import com.pockyl.diegesis.impl.network.Packets;
import com.pockyl.diegesis.impl.server.StationManager;
import dev.handsonarcana.Arcana;
import dev.handsonarcana.dosing.DosingEntity;
import dev.handsonarcana.recipe.InfusionRecipe;
import dev.handsonarcana.recipe.PlantCuttingRecipe;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.entity.BlockEntity;

import static dev.handsonarcana.dosing.DosingStation.*;

public final class InfusionTests {
    private static final BlockPos AT = new BlockPos(1, 1, 1);

    @GameTest public void twilightRequiresGroundPetalsAndMeasuredWater(GameTestHelper test) {
        var tray = Tray.open(test);
        var state = tray.entity.stationState();
        var level = test.getLevel();
        try {
            var peony = new SingleRecipeInput(new ItemStack(Items.PEONY));
            var cut = level.recipeAccess().getRecipeFor(PlantCuttingRecipe.TYPE, peony, level).orElseThrow().value();
            var petals = new SingleRecipeInput(cut.assemble(peony));
            var grind = level.recipeAccess().getRecipeFor(Arcana.GRINDING, petals, level).orElseThrow().value();
            var powder = grind.assemble(petals);
            var infusion = level.recipeAccess().getRecipeFor(InfusionRecipe.TYPE, new SingleRecipeInput(powder), level).orElseThrow();
            test.assertTrue(infusion.id().identifier().equals(Arcana.id("twilight_infusion"))
                    && powder.is(Items.DYE.pink()) && powder.getCount() == 1, "The mortar supplies one twilight reagent");

            var dye = new ItemStack(Items.DYE.pink());
            tray.player.inventoryMenu.setCarried(dye);
            tray.click(REAGENT);
            test.assertTrue(state.getItem(REAGENT).isEmpty() && ItemStack.matches(tray.player.inventoryMenu.getCarried(), dye),
                    "Ordinary pink dye cannot substitute for the powder");
            tray.player.inventoryMenu.setCarried(powder);
            tray.click(REAGENT);
            state.setTank(PITCHER, TankContents.of(WATER, 1));
            state.setTank(CUP, TankContents.of(MEASURED_WATER, 248));
            state.setTank(MEASURE, TankContents.of(MEASURED_WATER, 1));
            tray.pour(MEASURE, CUP, 1);
            tray.pour(PITCHER, CUP, 1);
            test.assertTrue(state.getTank(CUP).amountOf(MEASURED_WATER) == 249 && state.getTank(PITCHER).amount() == 1
                    && infusion.value().reagent().test(state.getItem(REAGENT)) && !state.data().contains(DosingEntity.READY_AT),
                    "At 249 mB the powder is intact, and the pitcher cannot supply the last mB directly");
            tray.pour(PITCHER, MEASURE, 1);
            tray.pour(MEASURE, CUP, 1);
            long deadline = level.getGameTime() + infusion.value().steepTicks();
            tray.pour(MEASURE, CUP, 1);
            test.assertTrue(state.getTank(CUP).amountOf(INFUSED) == 250 && state.getItem(REAGENT).isEmpty()
                    && state.getTank(PITCHER).isEmpty() && state.getTank(MEASURE).isEmpty()
                    && state.data().getLongOr(DosingEntity.READY_AT, 0) == deadline,
                    "One measured dose starts one batch, even when the last pour is repeated");
        } finally {
            tray.manager.onLogout(tray.player);
        }
        test.succeed();
    }

    @GameTest(maxTicks = 180) public void savedInfusionWaitsForOneEmptyBottle(GameTestHelper test) {
        var tray = Tray.open(test);
        var state = tray.entity.stationState();
        var level = test.getLevel();
        var recipe = level.recipeAccess().getRecipeFor(InfusionRecipe.TYPE,
                new SingleRecipeInput(new ItemStack(Items.BLAZE_POWDER)), level).orElseThrow().value();
        var expected = recipe.result().create();
        test.assertTrue(recipe.waterMb() == 250 && recipe.steepTicks() == 120, "Bundled ember recipe");
        try {
            state.setTank(PITCHER, TankContents.of(WATER, 1));
            state.setTank(CUP, TankContents.of(MEASURED_WATER, 249));
            tray.player.inventoryMenu.setCarried(new ItemStack(Items.BLAZE_POWDER));
            tray.click(REAGENT);
            tray.pour(PITCHER, CUP, 1);
            test.assertTrue(state.getTank(CUP).amount() == 249 && state.getTank(PITCHER).amount() == 1
                    && state.getItem(REAGENT).is(Items.BLAZE_POWDER) && !state.data().contains(DosingEntity.READY_AT),
                    "One missing millibucket cannot be supplied directly by the pitcher");
            tray.click(REAGENT);
            test.assertTrue(tray.player.inventoryMenu.getCarried().is(Items.BLAZE_POWDER)
                    && state.getTank(CUP).amount() == 249, "Powder can be recovered before steeping");
            tray.click(REAGENT);
            state.setTank(MEASURE, TankContents.of(MEASURED_WATER, 1));
            tray.pour(MEASURE, CUP, 1);
            test.assertTrue(state.getItem(REAGENT).isEmpty() && state.getTank(CUP).amountOf(INFUSED) == 250
                    && state.data().getLongOr(DosingEntity.READY_AT, 0) == level.getGameTime() + recipe.steepTicks(),
                    "Exactly one dose starts the timer");
            tray.pour(CUP, MEASURE, 40);
            test.assertTrue(state.getTank(MEASURE).isEmpty(), "An infusion cannot be recovered as water");
        } finally {
            tray.manager.onLogout(tray.player);
        }

        var pos = test.absolutePos(AT);
        var lookup = level.registryAccess();
        var restored = (DosingEntity)BlockEntity.loadStatic(pos, tray.entity.getBlockState(),
                tray.entity.saveWithFullMetadata(lookup), lookup);
        test.assertTrue(restored != null && restored.stationState().data().equals(state.data()), "Saved recipe and deadline");
        level.setBlockEntity(restored);
        test.runAfterDelay(recipe.steepTicks() + 2, () -> {
            test.assertTrue(level.getBlockEntity(pos) == restored && restored.stationState().getTank(CUP).amountOf(INFUSED) == 250
                    && restored.stationState().getItem(DOCK).isEmpty(), "The ripe batch waits without manufacturing glass");
            test.assertTrue(tray.manager.openWithoutChannelCheck(tray.player, pos), "Reopen restored tray");
            try {
                tray.player.inventoryMenu.setCarried(new ItemStack(Items.GLASS_BOTTLE));
                tray.click(DOCK);
                tray.click(DOCK);
                tray.click(DOCK);
                test.assertTrue(ItemStack.matches(expected, tray.player.inventoryMenu.getCarried())
                        && restored.stationState().getTank(CUP).isEmpty() && restored.stationState().getItem(DOCK).isEmpty()
                        && !restored.stationState().data().contains(DosingEntity.READY_AT), "Exactly one saved result");
            } finally {
                tray.manager.onLogout(tray.player);
            }
            test.succeed();
        });
    }

    @GameTest public void customDoseReturnsExcessAndBreakingSpillsTheBatch(GameTestHelper test) {
        var tray = Tray.open(test);
        var state = tray.entity.stationState();
        try {
            state.setTank(MEASURE, TankContents.of(MEASURED_WATER, 30));
            state.setTank(CUP, TankContents.of(MEASURED_WATER, 58));
            tray.player.inventoryMenu.setCarried(new ItemStack(Items.FLINT));
            tray.click(REAGENT);
            tray.pour(MEASURE, CUP, 10);
            tray.player.inventoryMenu.setCarried(new ItemStack(Items.BOWL));
            tray.click(DOCK);
            test.assertTrue(state.getTank(MEASURE).amount() == 28 && state.getTank(CUP).amountOf(INFUSED) == 60
                    && state.getItem(REAGENT).isEmpty() && state.getItem(DOCK).is(Items.BOWL)
                    && tray.player.inventoryMenu.getCarried().isEmpty(), "The batch uses the configured dose and container");
            test.destroyBlock(AT);
            test.assertItemEntityCountIs(Items.POTION, AT, 2, 0);
            test.assertItemEntityCountIs(Items.FLINT, AT, 2, 0);
            test.assertItemEntityCountIs(Items.BOWL, AT, 2, 1);
        } finally {
            tray.manager.onLogout(tray.player);
        }
        test.succeed();
    }

    private record Tray(DosingEntity entity, ServerPlayer player, StationManager manager) {
        static Tray open(GameTestHelper test) {
            test.setBlock(AT, BLOCK);
            var pos = test.absolutePos(AT);
            var player = test.makeMockServerPlayerInLevel();
            player.teleportTo(pos.getX() + .5, pos.getY(), pos.getZ() + 1.5);
            var manager = StationManager.get(test.getLevel().getServer());
            test.assertTrue(manager.openWithoutChannelCheck(player, pos), "Open measuring tray");
            return new Tray(test.getBlockEntity(AT, DosingEntity.class), player, manager);
        }
        void click(SlotRef slot) {
            var click = new StationAction.Click(new StationAction.Target.Station(slot), 0, StationAction.ClickKind.PICKUP);
            manager.handle(player, new Packets.Action(entity.getBlockPos(), click));
        }
        void pour(String from, String to, int amount) {
            manager.handle(player, new Packets.Action(entity.getBlockPos(), new StationAction.Pour(from, to, amount)));
        }
    }
}
