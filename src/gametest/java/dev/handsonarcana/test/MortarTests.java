package dev.handsonarcana.test;

import com.pockyl.diegesis.api.Diegesis;
import com.pockyl.diegesis.impl.server.StationManager;
import dev.handsonarcana.Arcana;
import dev.handsonarcana.core.GrindingMotion;
import dev.handsonarcana.mortar.MortarEntity;
import dev.handsonarcana.mortar.MortarLogic;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.entity.BlockEntity;

public class MortarTests {
    @GameTest public void boundedMotion(GameTestHelper test) {
        var motion = new GrindingMotion();
        test.assertTrue(motion.sample(20, 6, 9) == 0, "First contact");
        test.assertTrue(motion.sample(21, 6, 9) == 0, "Still hand");
        test.assertTrue(motion.sample(22, 10, 9) == 1.5f, "Maximum speed");
        test.assertTrue(motion.sample(22, 5, 9) == 0, "Duplicate tick");
        test.assertTrue(motion.sample(23, Float.NaN, 9) == 0, "Invalid coordinate");
        test.assertTrue(motion.sample(24, 7, 9) == 0, "Re-entry anchor");
        test.assertTrue(motion.sample(25, 16, 9) == 0, "Outside bowl");
        test.assertTrue(motion.sample(26, 7, 9) == 0, "Crossing the rim");
        test.assertTrue(motion.sample(40, 8, 9) == 0, "Stale anchor");
        motion.lift();
        test.assertTrue(motion.sample(41, 5, 9) == 0, "Released tool");
        test.succeed();
    }

    @GameTest public void recipeFromDatapack(GameTestHelper test) {
        var level = test.getLevel();
        var input = new SingleRecipeInput(new ItemStack(Items.BLAZE_ROD));
        var recipe = level.recipeAccess().getRecipeFor(Arcana.GRINDING, input, level).orElseThrow().value();
        var result = recipe.assemble(input);
        test.assertTrue(result.is(Items.BLAZE_POWDER) && result.getCount() == 2, "Brewing fuel yield");
        test.assertTrue(recipe.totalTravel() == 42, "Recipe path length");
        test.assertTrue(level.recipeAccess().getRecipeFor(Arcana.GRINDING,
                new SingleRecipeInput(new ItemStack(Items.DIRT)), level).isEmpty(), "Unsupported input");
        test.succeed();
    }

    @GameTest public void saveReloadAndDrop(GameTestHelper test) {
        BlockPos at = new BlockPos(1,1,1);
        test.setBlock(at, Arcana.BLOCK);
        var mortar = test.getBlockEntity(at, MortarEntity.class);
        mortar.stationState().setItem(MortarLogic.BOWL, new ItemStack(Items.POPPY));
        var batch = new CompoundTag();
        batch.putFloat("travel", 8);
        mortar.stationState().setData(batch);
        var lookup = test.getLevel().registryAccess();
        var restored = (MortarEntity) BlockEntity.loadStatic(mortar.getBlockPos(), mortar.getBlockState(),
                mortar.saveWithFullMetadata(lookup), lookup);
        test.assertTrue(restored != null && restored.stationState().getItem(MortarLogic.BOWL).is(Items.POPPY)
                && restored.stationState().data().getFloatOr("travel", 0) == 8, "Saved batch");
        var detached = (MortarEntity) BlockEntity.loadStatic(mortar.getBlockPos(), mortar.getBlockState(),
                restored.saveWithFullMetadata(lookup), lookup);
        test.assertTrue(detached != null && detached.stationState().getItem(MortarLogic.BOWL).is(Items.POPPY)
                && detached.stationState().data().getFloatOr("travel", 0) == 8, "Saved while detached");
        var legacy = mortar.saveWithFullMetadata(lookup);
        legacy.remove("bowl");
        legacy.remove("product");
        legacy.remove("batch");
        legacy.put("work", mortar.stationState().save(lookup));
        var migrated = (MortarEntity) BlockEntity.loadStatic(mortar.getBlockPos(), mortar.getBlockState(), legacy, lookup);
        test.assertTrue(migrated != null && migrated.stationState().getItem(MortarLogic.BOWL).is(Items.POPPY)
                && migrated.stationState().data().getFloatOr("travel", 0) == 8, "Legacy station state");
        test.destroyBlock(at);
        test.assertItemEntityCountIs(Items.POPPY, at, 2, 1);
        test.succeed();
    }

    @GameTest public void exclusiveSessionAndInterrupts(GameTestHelper test) {
        BlockPos at = new BlockPos(1,1,1);
        test.setBlock(at, Arcana.BLOCK);
        var level = test.getLevel();
        var pos = test.absolutePos(at);
        var first = test.makeMockServerPlayerInLevel();
        var second = test.makeMockServerPlayerInLevel();
        first.teleportTo(pos.getX() + .5, pos.getY(), pos.getZ() + 1.5);
        second.teleportTo(pos.getX() + .5, pos.getY(), pos.getZ() - .5);
        var manager = StationManager.get(level.getServer());
        // Diegesis exposes this test entry because mock players have no Fabric client handshake.
        try {
            test.assertTrue(manager.openWithoutChannelCheck(first, pos), "First worker");
            test.assertTrue(!manager.openWithoutChannelCheck(second, pos), "Exclusive station");
            var state = test.getBlockEntity(at, MortarEntity.class).stationState();
            state.setItem(MortarLogic.BOWL, new ItemStack(Items.SUGAR_CANE));
            manager.onLogout(first);
            test.assertTrue(Diegesis.activeStation(level, pos).isEmpty(), "Logout releases station");
            test.assertTrue(manager.openWithoutChannelCheck(second, pos), "Next worker");
            second.setHealth(0);
            manager.tick();
            test.assertTrue(Diegesis.activeStation(level, pos).isEmpty(), "Death releases station");
            test.assertTrue(state.getItem(MortarLogic.BOWL).getCount() == 1, "Interrupted batch stays");
            test.assertTrue(manager.openWithoutChannelCheck(first, pos), "Reopen");
            test.destroyBlock(at);
            manager.tick();
            test.assertTrue(Diegesis.activeStation(level, pos).isEmpty(), "Removed block ends session");
            test.assertItemEntityCountIs(Items.SUGAR_CANE, at, 2, 1);
        } finally {
            manager.onLogout(first);
            manager.onLogout(second);
        }
        test.succeed();
    }
}
