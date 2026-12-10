package dev.handsonarcana.test;

import com.mojang.blaze3d.platform.InputConstants;
import com.pockyl.diegesis.api.client.DiegesisClient;
import com.pockyl.diegesis.api.client.StationView;
import dev.handsonarcana.Arcana;
import dev.handsonarcana.client.MortarBook;
import dev.handsonarcana.mortar.MortarLogic;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;

/** A real click into the station, deposit, drag over its bowl, collect, and leave the camera. */
public class MortarClientTest implements FabricClientGameTest {
    @Override public void runTest(ClientGameTestContext ctx) {
        try (var world = ctx.worldBuilder().create()) {
            var server = world.getServer();
            var keys = ctx.getInput();
            boolean brewing = FabricLoader.getInstance().isModLoaded("handson_vanilla");
            var input = brewing ? Items.SUGAR_CANE : Items.POPPY;
            var result = brewing ? Items.SUGAR : Items.DYE.red();
            BlockPos pos = ctx.computeOnClient(mc -> mc.player.blockPosition().north(2));
            // Stand the mortar on a worktop in our disposable flat world.
            server.runCommand("setblock %d %d %d minecraft:spruce_planks".formatted(pos.getX(),pos.getY(),pos.getZ()));
            pos = pos.above();
            final BlockPos station = pos;
            server.runCommand("gamerule handsonarcana:grinding_sensitivity 130");
            if (server.computeOnServer(s -> world.getConnection().getServerLevel().getGameRules()
                    .get(Arcana.GRINDING_SENSITIVITY)) != 130) throw new AssertionError("Sensitivity command");
            server.runCommand("gamerule handsonarcana:grinding_sensitivity 100");
            server.runCommand("setblock %d %d %d handsonarcana:alchemical_mortar".formatted(pos.getX(),pos.getY(),pos.getZ()));
            server.runCommand("item replace entity @p hotbar.1 with minecraft:" + (brewing ? "sugar_cane" : "poppy"));
            ctx.waitFor(mc -> mc.level.getBlockState(station).is(Arcana.BLOCK));
            world.getConnection().waitForChunksRender();
            keys.lookAt(station);
            ctx.waitTicks(3);
            keys.pressKey(options -> options.keyUse);
            ctx.waitFor(mc -> DiegesisClient.isFocused() && DiegesisClient.arrival() > 0.97f, 160);
            var book = new MortarBook();
            ctx.waitFor(mc -> book.pages(view()).stream().anyMatch(page -> page.result().is(result)
                    && page.ingredients().getFirst().test(new ItemStack(input))), 60);
            ctx.runOnClient(mc -> view().takeFromInventory(1));
            ctx.waitFor(mc -> mc.player.inventoryMenu.getCarried().is(input), 60);
            point(ctx, 7, 5.9f, 9);
            ctx.takeScreenshot("mortar-placing");
            keys.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            ctx.waitFor(mc -> view().state().getItem(MortarLogic.BOWL).is(input), 60);
            ctx.getInput().setCursorPos(50, 50);
            ctx.waitTicks(125);
            ctx.takeScreenshot("mortar-loaded");
            point(ctx, 13.9f, 5.1f, 7);
            keys.holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
            for (int i = 0; i < 80; i++) {
                double angle = i * 0.48;
                point(ctx, 7 + (float)Math.cos(angle)*2.6f, 6, 9 + (float)Math.sin(angle)*2.6f);
                if (i == 9) ctx.takeScreenshot("mortar-grinding");
                if (ctx.computeOnClient(mc -> view().state().getItem(MortarLogic.PRODUCT).is(result))) break;
            }
            keys.releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
            ctx.waitFor(mc -> view().state().getItem(MortarLogic.PRODUCT).is(result), 40);
            ctx.waitTicks(16);
            point(ctx, 7, 6, 9);
            ctx.takeScreenshot("mortar-finished");
            keys.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            ctx.waitFor(mc -> mc.player.inventoryMenu.getCarried().is(result), 60);
            keys.pressKey(InputConstants.KEY_ESCAPE);
            ctx.waitFor(mc -> !DiegesisClient.isFocused(), 80);
            world.getConnection().waitForServerboundPackets();
            boolean paid = server.computeOnServer(s -> {
                var inv = world.getConnection().getServerPlayer().getInventory();
                return inv.countItem(result) == 1 && inv.countItem(input) == 0;
            });
            if (!paid) throw new AssertionError("Expected one product and no remaining ingredient");
            if (brewing) brewSugar(ctx, world, station);
        }
    }

    private static void brewSugar(ClientGameTestContext ctx, TestSingleplayerContext world, BlockPos pos) {
        var server = world.getServer();
        server.runOnServer(s -> {
            var level = world.getConnection().getServerLevel();
            level.setBlockAndUpdate(pos, Blocks.BREWING_STAND.defaultBlockState());
            var stand = (BrewingStandBlockEntity) level.getBlockEntity(pos);
            stand.setItem(0, PotionContents.createItemStack(Items.POTION, Potions.AWKWARD));
            stand.setItem(4, new ItemStack(Items.BLAZE_POWDER));
            stand.setChanged();
        });
        ctx.waitFor(mc -> mc.level.getBlockState(pos).is(Blocks.BREWING_STAND));
        ctx.waitTicks(25);
        ctx.getInput().lookAt(pos);
        ctx.waitTicks(3);
        ctx.getInput().pressKey(options -> options.keyUse);
        ctx.waitFor(mc -> DiegesisClient.focusedStation().map(station -> station.menu() != null
                && station.type().id().getPath().equals("brewing_stand")).orElse(false), 80);
        ctx.runOnClient(mc -> {
            var inventory = mc.player.getInventory();
            for (int i = 0; i < 36; i++) {
                if (inventory.getItem(i).is(Items.SUGAR)) {
                    view().menu().quickMoveFromInventory(i);
                    return;
                }
            }
            throw new AssertionError("Mortar sugar missing");
        });
        ctx.waitFor(mc -> view().menu().handle().getSlot(3).getItem().is(Items.SUGAR), 80);
        ctx.takeScreenshot("brewing-mortar-sugar");
        ctx.waitFor(mc -> view().menu().handle().getSlot(0).getItem()
                .getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.SWIFTNESS), 500);
        ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
    }

    private static StationView view() { return DiegesisClient.focusedStation().orElseThrow(); }

    // Invert the public scene projection for the current camera and aspect ratio.
    private static void point(ClientGameTestContext ctx, float x, float y, float z) {
        double[] xy = ctx.computeOnClient(mc -> {
            StationView view = view();
            float u = .5f, v = .5f;
            for (int i = 0; i < 6; i++) {
                var p = view.screenOn(u, v, y).orElseThrow();
                var a = view.screenOn(u + .001f, v, y).orElseThrow().sub(p);
                var b = view.screenOn(u, v + .001f, y).orElseThrow().sub(p);
                float dx = x - p.x, dz = z - p.z, det = a.x*b.z - b.x*a.z;
                u += .001f * (dx*b.z - dz*b.x) / det;
                v += .001f * (dz*a.x - dx*a.z) / det;
            }
            return new double[]{u*mc.getWindow().getScreenWidth(), v*mc.getWindow().getScreenHeight()};
        });
        ctx.getInput().setCursorPos(xy[0], xy[1]);
        ctx.waitTick();
    }
}
