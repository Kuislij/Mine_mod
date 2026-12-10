package dev.handsonarcana.test;

import com.mojang.blaze3d.platform.InputConstants;
import com.pockyl.diegesis.api.client.DiegesisClient;
import com.pockyl.diegesis.api.client.StationView;
import dev.handsonarcana.dosing.DosingStation;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;

public final class DosingClientTest implements FabricClientGameTest {
    private static StationView view() { return DiegesisClient.focusedStation().orElseThrow(); }

    @Override public void runTest(ClientGameTestContext ctx) {
        try (var world = ctx.worldBuilder().create()) {
            var server = world.getServer();
            var keys = ctx.getInput();
            BlockPos pos = ctx.computeOnClient(mc -> mc.player.blockPosition().north(2).above());
            server.runCommand("setblock %d %d %d minecraft:spruce_planks".formatted(pos.getX(), pos.getY()-1, pos.getZ()));
            server.runCommand("setblock %d %d %d handsonarcana:dosing_table".formatted(pos.getX(), pos.getY(), pos.getZ()));
            server.runCommand("item replace entity @p hotbar.1 with minecraft:potion[minecraft:potion_contents={potion:'minecraft:water'}]");
            ctx.waitFor(mc -> mc.level.getBlockState(pos).is(DosingStation.BLOCK));
            world.getConnection().waitForChunksRender();
            open(ctx, pos);
            ctx.runOnClient(mc -> view().takeFromInventory(1));
            ctx.waitFor(mc -> mc.player.inventoryMenu.getCarried().is(Items.POTION));
            boolean plainWater = ctx.computeOnClient(mc -> net.minecraft.world.item.ItemStack.isSameItemSameComponents(
                    mc.player.inventoryMenu.getCarried(), PotionContents.createItemStack(Items.POTION, Potions.WATER)));
            if (!plainWater) throw new AssertionError("Fixture must start with an ordinary water bottle");
            SceneInput.point(ctx, 8, 2.1f, 3.5f);
            ctx.takeScreenshot("dosing-bottle-rest");
            keys.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            ctx.waitFor(mc -> view().state().getTank(DosingStation.PITCHER).amount() == 250
                    && view().state().getItem(DosingStation.DOCK).is(Items.GLASS_BOTTLE), 100);

            pour(ctx);
            ctx.waitFor(mc -> view().state().getTank(DosingStation.MEASURE).amount() > 25, 300);
            ctx.takeScreenshot("dosing-water-stream");
            keys.releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
            keys.setCursorPos(50, 50);
            ctx.waitTicks(24);
            int partial = ctx.computeOnClient(mc -> view().state().getTank(DosingStation.MEASURE).amount());
            if (partial <= 0 || partial >= 250) throw new AssertionError("Expected a partial measure, got " + partial);
            int remaining = ctx.computeOnClient(mc -> view().state().getTank(DosingStation.PITCHER).amount());
            if (remaining + partial != 250) throw new AssertionError("Water lost during pour");
            keys.pressKey(InputConstants.KEY_ESCAPE);
            ctx.waitFor(mc -> !DiegesisClient.isFocused(), 80);
            ctx.waitTicks(24);
            open(ctx, pos);
            ctx.waitFor(mc -> view().state().getTank(DosingStation.MEASURE).amount() == partial, 80);

            pour(ctx);
            ctx.waitFor(mc -> view().state().getItem(DosingStation.DOCK).is(Items.POTION), 400);
            keys.releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
            ctx.waitTicks(16);
            SceneInput.point(ctx, 8, 2.1f, 3.5f);
            keys.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            ctx.waitFor(mc -> mc.player.inventoryMenu.getCarried().is(Items.POTION), 80);
            keys.pressKey(InputConstants.KEY_ESCAPE);
            ctx.waitFor(mc -> !DiegesisClient.isFocused(), 80);
            world.getConnection().waitForServerboundPackets();
            boolean conserved = server.computeOnServer(s -> {
                var inv = world.getConnection().getServerPlayer().getInventory();
                int water = 0;
                for (int i = 0; i < inv.getContainerSize(); i++) {
                    var stack = inv.getItem(i);
                    if (stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.WATER)) {
                        water += stack.getCount();
                    }
                }
                var entity = (dev.handsonarcana.dosing.DosingEntity) world.getConnection().getServerLevel().getBlockEntity(pos);
                var state = entity.stationState();
                return water == 1 && inv.countItem(Items.GLASS_BOTTLE) == 0 && state.getItem(DosingStation.DOCK).isEmpty()
                        && state.getTank(DosingStation.MEASURE).isEmpty() && state.getTank(DosingStation.PITCHER).isEmpty();
            });
            if (!conserved) throw new AssertionError("Expected exactly the original bottle of water");
        }
    }

    private static void open(ClientGameTestContext ctx, BlockPos pos) {
        // The middle of this block is open air between the vessels. Aim at the wooden tray.
        var aim = ctx.computeOnClient(mc -> new net.minecraft.world.phys.Vec3(
                pos.getX() + .5, pos.getY() + .075, pos.getZ() + .62).subtract(mc.player.getEyePosition()));
        ctx.getInput().lookAt((float)Math.toDegrees(Math.atan2(-aim.x, aim.z)),
                (float)-Math.toDegrees(Math.atan2(aim.y, aim.horizontalDistance())));
        ctx.waitTicks(4);
        ctx.waitFor(mc -> mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit
                && hit.getBlockPos().equals(pos), 30);
        ctx.getInput().pressKey(options -> options.keyUse);
        ctx.waitFor(mc -> DiegesisClient.isFocused() && DiegesisClient.arrival() > 0.97f, 150);
    }

    private static void pour(ClientGameTestContext ctx) {
        SceneInput.point(ctx, 4.5f, 5, 9.5f);
        ctx.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        ctx.waitTicks(5);
        SceneInput.point(ctx, 12, 6, 10);
    }
}
