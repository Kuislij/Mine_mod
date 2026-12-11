package dev.handsonarcana.test;

import com.mojang.blaze3d.platform.InputConstants;
import com.pockyl.diegesis.api.client.DiegesisClient;
import com.pockyl.diegesis.api.client.StationView;
import dev.handsonarcana.Arcana;
import dev.handsonarcana.dosing.DosingEntity;
import dev.handsonarcana.dosing.DosingStation;
import dev.handsonarcana.herbs.HerbBoard;
import dev.handsonarcana.herbs.HerbBoardEntity;
import dev.handsonarcana.mortar.MortarEntity;
import dev.handsonarcana.mortar.MortarLogic;
import dev.handsonarcana.recipe.InfusionRecipe;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.SingleRecipeInput;

import java.util.ArrayList;
import java.util.List;

import static dev.handsonarcana.dosing.DosingStation.*;

/** One survival inventory from the flower on the cutting board to the empty drinking bottle. */
public final class TwilightClientTest implements FabricClientGameTest {
    @Override public void runTest(ClientGameTestContext ctx) {
        try (var world = ctx.worldBuilder().create()) {
            var server = world.getServer();
            BlockPos mortar = ctx.computeOnClient(mc -> mc.player.blockPosition().north(2).above());
            BlockPos board = mortar.west(2);
            BlockPos tray = mortar.east(2);
            server.runCommand("fill " + coords(board.below()) + " " + coords(tray.below()) + " minecraft:spruce_planks");
            server.runCommand("setblock " + coords(board) + " handsonarcana:herb_board");
            server.runCommand("setblock " + coords(mortar) + " handsonarcana:alchemical_mortar");
            server.runCommand("setblock " + coords(tray) + " handsonarcana:dosing_table");
            server.runCommand("gamemode survival @p");
            server.runCommand("item replace entity @p hotbar.1 with minecraft:peony");
            server.runCommand("item replace entity @p hotbar.2 with minecraft:potion[minecraft:potion_contents={potion:'minecraft:water'}]");
            ctx.waitFor(mc -> mc.level.getBlockState(board).is(HerbBoard.BLOCK)
                    && mc.level.getBlockState(mortar).is(Arcana.BLOCK) && mc.level.getBlockState(tray).is(DosingStation.BLOCK));
            world.getConnection().waitForChunksRender();
            var water = PotionContents.createItemStack(Items.POTION, Potions.WATER);
            requireInventory(world, new ItemStack(Items.PEONY), water);
            ctx.getInput().pressKey(options -> options.keyHotbarSlots[8]);

            var cut = HerbBoardClientTest.recipe(world, Items.PEONY).value();
            var petals = cut.result().create();
            if (!ItemStack.matches(petals, new ItemStack(Items.PINK_PETALS))) throw new AssertionError("One peony must yield one petal item");
            SceneInput.openTray(ctx, board);
            HerbBoardClientTest.closeBook(ctx);
            SceneInput.putFromHotbar(ctx, Items.PEONY, "plant");
            ctx.waitFor(mc -> view().state().getItem(HerbBoard.PLANT).is(Items.PEONY));
            HerbBoardClientTest.holdShears(ctx);
            HerbBoardClientTest.sweep(ctx, cut.cut(), "twilight-peony-cut");
            ctx.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
            ctx.waitFor(mc -> ItemStack.matches(view().state().getItem(HerbBoard.CUTTINGS), petals));
            SceneInput.hover(ctx, "cuttings", 0);
            ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            ctx.waitFor(mc -> ItemStack.matches(mc.player.inventoryMenu.getCarried(), petals));
            InfusionClientTest.leave(ctx);
            requireInventory(world, petals, water);

            var powder = server.computeOnServer(s -> {
                var level = world.getConnection().getServerLevel();
                var inventory = world.getConnection().getServerPlayer().getInventory();
                var actualPetals = inventory.getItem(inventory.findSlotMatchingItem(petals));
                var recipe = level.recipeAccess().getRecipeFor(Arcana.GRINDING, new SingleRecipeInput(actualPetals), level).orElseThrow();
                if (!recipe.id().identifier().equals(Arcana.id("grind_pink_petals"))) throw new AssertionError("Wrong grinding recipe");
                return recipe.value().result().create();
            });
            if (!powder.is(Items.DYE.pink()) || powder.getCount() != 1) throw new AssertionError("Expected one pink powder");
            MortarClientTest.grindOne(ctx, mortar, Items.PINK_PETALS, Items.DYE.pink());
            ctx.waitTicks(24);
            requireInventory(world, powder, water);
            var recipe = server.computeOnServer(s -> {
                var player = world.getConnection().getServerPlayer();
                var level = world.getConnection().getServerLevel();
                int slot = player.getInventory().findSlotMatchingItem(powder);
                var actualPowder = player.getInventory().getItem(slot);
                var infusion = level.recipeAccess().getRecipeFor(InfusionRecipe.TYPE,
                        new SingleRecipeInput(actualPowder), level).orElseThrow();
                if (!infusion.id().identifier().equals(Arcana.id("twilight_infusion")) || infusion.value().waterMb() != 250
                        || infusion.value().reagent().test(new ItemStack(Items.DYE.pink()))) {
                    throw new AssertionError("Only ground peony powder may make this 250 mB infusion");
                }
                return infusion.value();
            });
            ItemStack expected = recipe.result().create();
            SceneInput.openTray(ctx, tray);
            PreparationBookTest.read(ctx, expected);
            SceneInput.putFromHotbar(ctx, powder.getItem(), "reagent");
            ctx.waitFor(mc -> ItemStack.matches(view().state().getItem(REAGENT), powder) && mc.player.inventoryMenu.getCarried().isEmpty());
            InfusionClientTest.measureAndSteep(ctx, tray, recipe, powder, "twilight-infusion-steeping");
            ctx.takeScreenshot("twilight-infusion-bottled");
            ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            ctx.waitFor(mc -> ItemStack.matches(mc.player.inventoryMenu.getCarried(), expected));
            InfusionClientTest.leave(ctx);
            requireInventory(world, expected);
            requireEmptyStations(world, board, mortar, tray);
            InfusionClientTest.drinkOne(ctx, world, expected, MobEffects.NIGHT_VISION, 1200);
            requireInventory(world, new ItemStack(Items.GLASS_BOTTLE));
            ctx.takeScreenshot("twilight-infusion-drunk");
        }
    }

    private static void requireInventory(TestSingleplayerContext world, ItemStack... expected) {
        world.getConnection().waitForServerboundPackets();
        world.getServer().runOnServer(s -> {
            var player = world.getConnection().getServerPlayer();
            var inv = player.getInventory();
            var missing = new ArrayList<>(List.of(expected));
            for (int i = 0; i < inv.getContainerSize(); i++) {
                var stack = inv.getItem(i);
                if (stack.isEmpty()) continue;
                var match = missing.stream().filter(item -> ItemStack.matches(item, stack)).findFirst();
                if (match.isEmpty()) throw new AssertionError("Unexpected inventory stack: " + stack);
                missing.remove(match.get());
            }
            if (!missing.isEmpty() || !player.inventoryMenu.getCarried().isEmpty()) throw new AssertionError("Missing or carried stacks: " + missing);
        });
    }

    private static void requireEmptyStations(TestSingleplayerContext world, BlockPos board, BlockPos mortar, BlockPos tray) {
        world.getServer().runOnServer(s -> {
            var level = world.getConnection().getServerLevel();
            var herb = ((HerbBoardEntity)level.getBlockEntity(board)).stationState();
            var grind = ((MortarEntity)level.getBlockEntity(mortar)).stationState();
            var dose = ((DosingEntity)level.getBlockEntity(tray)).stationState();
            if (!herb.getItem(HerbBoard.PLANT).isEmpty() || !herb.getItem(HerbBoard.CUTTINGS).isEmpty()
                    || !grind.getItem(MortarLogic.BOWL).isEmpty() || !grind.getItem(MortarLogic.PRODUCT).isEmpty()
                    || !dose.getTank(PITCHER).isEmpty() || !dose.getTank(MEASURE).isEmpty() || !dose.getTank(CUP).isEmpty()
                    || !dose.getItem(REAGENT).isEmpty() || !dose.getItem(DOCK).isEmpty() || dose.data().contains(DosingEntity.READY_AT)) {
                throw new AssertionError("Harvesting, grinding and bottling must leave no extra items, liquid or pending brew");
            }
        });
    }

    private static StationView view() { return DiegesisClient.focusedStation().orElseThrow(); }
    private static String coords(BlockPos pos) { return "%d %d %d".formatted(pos.getX(), pos.getY(), pos.getZ()); }
}
