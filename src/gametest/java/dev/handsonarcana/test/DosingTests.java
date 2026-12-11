package dev.handsonarcana.test;

import com.pockyl.diegesis.api.state.TankContents;
import com.pockyl.diegesis.impl.action.StationAction;
import com.pockyl.diegesis.impl.network.Packets;
import com.pockyl.diegesis.impl.server.StationManager;
import dev.handsonarcana.dosing.DosingEntity;
import dev.handsonarcana.dosing.DosingStation;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.entity.BlockEntity;

public final class DosingTests {
    @GameTest public void bottleExchangeRespectsContentsAndCapacity(GameTestHelper test) {
        var at = new BlockPos(1, 1, 1);
        test.setBlock(at, DosingStation.BLOCK);
        var pos = test.absolutePos(at);
        var state = test.getBlockEntity(at, DosingEntity.class).stationState();
        var player = test.makeMockServerPlayerInLevel();
        player.teleportTo(pos.getX() + .5, pos.getY(), pos.getZ() + 1.5);
        var manager = StationManager.get(test.getLevel().getServer());
        var dock = new StationAction.Target.Station(DosingStation.DOCK);
        var click = new Packets.Action(pos, new StationAction.Click(dock, 0, StationAction.ClickKind.PICKUP));
        var water = PotionContents.createItemStack(Items.POTION, Potions.WATER);
        try {
            test.assertTrue(manager.openWithoutChannelCheck(player, pos), "Open measuring tray");
            state.setTank(DosingStation.PITCHER, TankContents.of(DosingStation.WATER, 375));
            player.inventoryMenu.setCarried(water.copy());
            manager.handle(player, click);
            test.assertTrue(state.getTank(DosingStation.PITCHER).amount() == 375 && state.getItem(DosingStation.DOCK).isEmpty()
                    && ItemStack.matches(water, player.inventoryMenu.getCarried()), "No room for a whole bottle");

            state.setTank(DosingStation.PITCHER, TankContents.EMPTY);
            var potion = PotionContents.createItemStack(Items.POTION, Potions.SWIFTNESS);
            player.inventoryMenu.setCarried(potion.copy());
            manager.handle(player, click);
            test.assertTrue(state.getTank(DosingStation.PITCHER).isEmpty() && state.getItem(DosingStation.DOCK).isEmpty()
                    && ItemStack.matches(potion, player.inventoryMenu.getCarried()), "Potion kept on cursor");

            state.setTank(DosingStation.MEASURE, TankContents.of(DosingStation.WATER, 250));
            player.inventoryMenu.setCarried(new ItemStack(Items.GLASS_BOTTLE, 2));
            manager.handle(player, click);
            manager.handle(player, click);
            test.assertTrue(state.getTank(DosingStation.MEASURE).isEmpty() && ItemStack.matches(water, state.getItem(DosingStation.DOCK))
                    && ItemStack.matches(new ItemStack(Items.GLASS_BOTTLE), player.inventoryMenu.getCarried()),
                    "One of two empties bottles the saved measure exactly once");
        } finally {
            manager.onLogout(player);
        }
        test.succeed();
    }

    @GameTest public void partialMeasureSurvivesSave(GameTestHelper test) {
        var pos = new BlockPos(1, 1, 1);
        test.setBlock(pos, DosingStation.BLOCK);
        var entity = test.getBlockEntity(pos, DosingEntity.class);
        var state = entity.stationState();
        state.setItem(DosingStation.DOCK, new ItemStack(Items.GLASS_BOTTLE));
        state.setTank(DosingStation.PITCHER, TankContents.of(DosingStation.WATER, 153));
        state.setTank(DosingStation.MEASURE, TankContents.of(DosingStation.WATER, 97));
        var lookup = test.getLevel().registryAccess();
        var oldSave = entity.saveWithFullMetadata(lookup);
        oldSave.remove("reagent");
        oldSave.remove(DosingStation.CUP);
        var copy = (DosingEntity) BlockEntity.loadStatic(entity.getBlockPos(), entity.getBlockState(),
                oldSave, lookup);
        test.assertTrue(copy != null && copy.stationState().getTank(DosingStation.PITCHER).amount() == 153
                && copy.stationState().getTank(DosingStation.MEASURE).amount() == 97
                && copy.stationState().getItem(DosingStation.DOCK).is(Items.GLASS_BOTTLE)
                && copy.stationState().getTank(DosingStation.CUP).isEmpty(), "Restored pre-infusion tray save");
        test.destroyBlock(pos);
        test.assertItemEntityCountIs(Items.GLASS_BOTTLE, pos, 2, 1);
        test.succeed();
    }
}
