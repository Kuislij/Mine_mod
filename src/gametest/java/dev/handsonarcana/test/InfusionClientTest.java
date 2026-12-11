package dev.handsonarcana.test;

import com.mojang.blaze3d.platform.InputConstants;
import com.pockyl.diegesis.api.client.DiegesisClient;
import com.pockyl.diegesis.api.client.StationView;
import dev.handsonarcana.Arcana;
import dev.handsonarcana.client.InfusionBook;
import dev.handsonarcana.dosing.DosingEntity;
import dev.handsonarcana.dosing.DosingStation;
import dev.handsonarcana.recipe.InfusionRecipe;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.SingleRecipeInput;

import static dev.handsonarcana.dosing.DosingStation.*;

/** One survival player, two neighbouring stations, one rod and one actual water bottle. */
public final class InfusionClientTest implements FabricClientGameTest {
    @Override public void runTest(ClientGameTestContext ctx) {
        try (var world = ctx.worldBuilder().create()) {
            var server = world.getServer();
            var keys = ctx.getInput();
            BlockPos mortar = ctx.computeOnClient(mc -> mc.player.blockPosition().north(2).above());
            BlockPos tray = mortar.east(2);
            server.runCommand("fill %d %d %d %d %d %d minecraft:spruce_planks".formatted(
                    mortar.getX(), mortar.getY()-1, mortar.getZ(), tray.getX(), tray.getY()-1, tray.getZ()));
            server.runCommand("setblock %d %d %d handsonarcana:alchemical_mortar".formatted(mortar.getX(), mortar.getY(), mortar.getZ()));
            server.runCommand("setblock %d %d %d handsonarcana:dosing_table".formatted(tray.getX(), tray.getY(), tray.getZ()));
            server.runCommand("gamemode survival @p");
            server.runCommand("item replace entity @p hotbar.1 with minecraft:blaze_rod");
            server.runCommand("item replace entity @p hotbar.2 with minecraft:potion[minecraft:potion_contents={potion:'minecraft:water'}]");
            ctx.waitFor(mc -> mc.level.getBlockState(mortar).is(Arcana.BLOCK) && mc.level.getBlockState(tray).is(DosingStation.BLOCK));
            world.getConnection().waitForChunksRender();
            MortarClientTest.grindOne(ctx, mortar, Items.BLAZE_ROD, Items.BLAZE_POWDER);
            ctx.waitFor(mc -> mc.player.getInventory().countItem(Items.BLAZE_POWDER) == 2);
            ctx.waitTicks(24);
            SceneInput.openTray(ctx, tray);

            var recipe = server.computeOnServer(s -> {
                var level = world.getConnection().getServerLevel();
                return level.recipeAccess().getRecipeFor(InfusionRecipe.TYPE,
                        new SingleRecipeInput(new ItemStack(Items.BLAZE_POWDER)), level).orElseThrow().value();
            });
            ItemStack expected = recipe.result().create();
            var book = new InfusionBook();
            ctx.waitFor(mc -> book.pages(view()).stream().anyMatch(page -> ItemStack.matches(page.result(), expected)
                    && page.ingredients().getFirst().test(new ItemStack(Items.BLAZE_POWDER))
                    && page.ingredients().get(1).test(new ItemStack(Items.GLASS_BOTTLE))
                    && page.note().getString().equals(Component.translatable("book.handsonarcana.infusion",
                            recipe.waterMb(), recipe.steepTicks() / 20.0).getString())));
            SceneInput.putFromHotbar(ctx, Items.BLAZE_POWDER, "reagent");
            ctx.waitFor(mc -> view().state().getItem(REAGENT).getCount() == 1
                    && mc.player.inventoryMenu.getCarried().getCount() == 1);
            ctx.runOnClient(mc -> view().putAwayCarried());
            ctx.waitFor(mc -> mc.player.inventoryMenu.getCarried().isEmpty());
            measureAndSteep(ctx, tray, recipe, new ItemStack(Items.BLAZE_POWDER), "ember-infusion-steeping");
            String nameKey = "item.minecraft.potion.effect.handsonarcana.ember_infusion";
            boolean named = ctx.computeOnClient(mc -> {
                var name = Component.translatable(nameKey).getString();
                return !name.equals(nameKey) && view().state().getItem(DOCK).getHoverName().getString().equals(name);
            });
            if (!named) throw new AssertionError("Bottled infusion must show its translated potion name");
            ctx.takeScreenshot("ember-infusion-bottled");
            keys.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            ctx.waitFor(mc -> ItemStack.matches(mc.player.inventoryMenu.getCarried(), expected));
            leave(ctx);
            world.getConnection().waitForServerboundPackets();
            verifyYield(world, tray, expected);

            drinkOne(ctx, world, expected, MobEffects.FIRE_RESISTANCE, 600);
        }
    }

    static void measureAndSteep(ClientGameTestContext ctx, BlockPos tray, InfusionRecipe recipe,
                                ItemStack reagent, String screenshot) {
        ItemStack expected = recipe.result().create();
        SceneInput.putFromHotbar(ctx, Items.POTION, "bottle");
        ctx.waitFor(mc -> amount(PITCHER) == 250 && view().state().getItem(DOCK).is(Items.GLASS_BOTTLE));

        SceneInput.startPour(ctx, PITCHER, 3.4f, CUP, 3.3f);
        ctx.waitTicks(24);
        release(ctx);
        if (!ctx.computeOnClient(mc -> amount(PITCHER) == 250 && amount(CUP) == 0 && amount(MEASURE) == 0)) {
            throw new AssertionError("Raw water must stay in the pitcher when aimed at the cup");
        }
        SceneInput.startPour(ctx, PITCHER, 3.4f, MEASURE, 4.4f);
        ctx.waitFor(mc -> view().state().getTank(MEASURE).amountOf(MEASURED_WATER) == 250 && amount(PITCHER) == 0, 400);
        release(ctx);
        SceneInput.startPour(ctx, MEASURE, 2.4f, CUP, 3.3f);
        ctx.waitFor(mc -> amount(CUP) >= 30, 200);
        release(ctx);
        int partial = ctx.computeOnClient(mc -> amount(CUP));
        if (!ctx.computeOnClient(mc -> partial < recipe.waterMb() && amount(MEASURE) + partial == 250
                && ItemStack.matches(view().state().getItem(REAGENT), reagent)
                && !view().state().data().contains(DosingEntity.READY_AT))) throw new AssertionError("Underdosed cup started");
        leave(ctx);
        SceneInput.openTray(ctx, tray);
        ctx.waitFor(mc -> amount(CUP) == partial && amount(MEASURE) == 250 - partial);
        SceneInput.startPour(ctx, MEASURE, 2.4f, CUP, 3.3f);
        ctx.waitFor(mc -> view().state().data().contains(DosingEntity.READY_AT), 400);
        release(ctx);
        ctx.waitFor(mc -> view().state().getItem(REAGENT).isEmpty() && view().state().getItem(DOCK).is(Items.GLASS_BOTTLE));
        ctx.takeScreenshot(screenshot);
        leave(ctx);
        // The brew must finish on the server after the player leaves the station.
        ctx.waitFor(mc -> mc.level.getBlockEntity(tray) instanceof DosingEntity entity
                && ItemStack.matches(entity.stationState().getItem(DOCK), expected), recipe.steepTicks() + 100);
        SceneInput.openTray(ctx, tray);
        SceneInput.hover(ctx, "bottle", 0);
    }

    static void drinkOne(ClientGameTestContext ctx, TestSingleplayerContext world, ItemStack expected,
                         Holder<MobEffect> requiredEffect, int durationTicks) {
        var contents = expected.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
        if (contents.customEffects().stream().noneMatch(effect -> effect.getEffect().equals(requiredEffect)
                && effect.getDuration() == durationTicks)) throw new AssertionError("Wrong bottled effect or duration");
        if (world.getServer().computeOnServer(s -> world.getConnection().getServerPlayer().hasEffect(requiredEffect))) {
            throw new AssertionError("The player already has the effect before drinking");
        }
        var keys = ctx.getInput();
        int slot = SceneInput.hotbarSlot(ctx, Items.POTION);
        keys.pressKey(options -> options.keyHotbarSlots[slot]);
        ctx.waitFor(mc -> ItemStack.matches(mc.player.getMainHandItem(), expected));
        keys.lookAt(0, -70);
        keys.holdKey(options -> options.keyUse);
        ctx.waitFor(mc -> mc.player.hasEffect(requiredEffect), 100);
        keys.releaseKey(options -> options.keyUse);
        world.getConnection().waitForServerboundPackets();
        boolean drank = world.getServer().computeOnServer(s -> {
            var player = world.getConnection().getServerPlayer();
            var effect = player.getEffect(requiredEffect);
            return effect != null && effect.getDuration() > durationTicks - 50 && effect.getDuration() <= durationTicks
                    && player.getInventory().countItem(Items.POTION) == 0 && player.getInventory().countItem(Items.GLASS_BOTTLE) == 1;
        });
        if (!drank) throw new AssertionError("Drinking must consume one infusion, return one bottle and grant the configured effect");
    }

    private static void verifyYield(TestSingleplayerContext world, BlockPos tray, ItemStack expected) {
        boolean correct = world.getServer().computeOnServer(s -> {
            var inv = world.getConnection().getServerPlayer().getInventory();
            var entity = (DosingEntity)world.getConnection().getServerLevel().getBlockEntity(tray);
            var state = entity.stationState();
            return inv.countItem(expected.getItem()) == 1 && inv.countItem(Items.GLASS_BOTTLE) == 0
                    && inv.countItem(Items.BLAZE_ROD) == 0 && inv.countItem(Items.BLAZE_POWDER) == 1
                    && state.getTank(PITCHER).isEmpty() && state.getTank(MEASURE).isEmpty() && state.getTank(CUP).isEmpty()
                    && state.getItem(DOCK).isEmpty() && state.getItem(REAGENT).isEmpty() && !state.data().contains(DosingEntity.READY_AT);
        });
        if (!correct) throw new AssertionError("Expected one infusion, one spare powder and an empty tray");
    }

    private static StationView view() { return DiegesisClient.focusedStation().orElseThrow(); }
    private static int amount(String tank) { return view().state().getTank(tank).amount(); }

    private static void release(ClientGameTestContext ctx) {
        ctx.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        ctx.getInput().setCursorPos(50, 50);
        ctx.waitTicks(18);
    }

    static void leave(ClientGameTestContext ctx) {
        ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
        ctx.waitFor(mc -> !DiegesisClient.isFocused(), 80);
        ctx.waitTicks(21);
    }
}
