package dev.handsonarcana.test;

import com.pockyl.diegesis.api.state.TankContents;
import dev.handsonarcana.dosing.DosingEntity;
import dev.handsonarcana.dosing.DosingStation;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;

public final class DosingTests {
    @GameTest public void partialMeasureSurvivesSave(GameTestHelper test) {
        var pos = new BlockPos(1, 1, 1);
        test.setBlock(pos, DosingStation.BLOCK);
        var entity = test.getBlockEntity(pos, DosingEntity.class);
        var state = entity.stationState();
        state.setItem(DosingStation.DOCK, new ItemStack(Items.GLASS_BOTTLE));
        state.setTank(DosingStation.PITCHER, TankContents.of(DosingStation.WATER, 153));
        state.setTank(DosingStation.MEASURE, TankContents.of(DosingStation.WATER, 97));
        var lookup = test.getLevel().registryAccess();
        var copy = (DosingEntity) BlockEntity.loadStatic(entity.getBlockPos(), entity.getBlockState(),
                entity.saveWithFullMetadata(lookup), lookup);
        test.assertTrue(copy != null && copy.stationState().getTank(DosingStation.PITCHER).amount() == 153
                && copy.stationState().getTank(DosingStation.MEASURE).amount() == 97
                && copy.stationState().getItem(DosingStation.DOCK).is(Items.GLASS_BOTTLE), "Restored partial dose");
        test.destroyBlock(pos);
        test.assertItemEntityCountIs(Items.GLASS_BOTTLE, pos, 2, 1);
        test.succeed();
    }
}
