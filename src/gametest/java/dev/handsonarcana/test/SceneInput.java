package dev.handsonarcana.test;

import com.mojang.blaze3d.platform.InputConstants;
import com.pockyl.diegesis.api.client.DiegesisClient;
import com.pockyl.diegesis.api.client.StationView;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;

final class SceneInput {
    // Diegesis projects into GUI pixels. Fabric's mouse input uses window coordinates.
    static void point(ClientGameTestContext ctx, float x, float y, float z) {
        double[] xy = ctx.computeOnClient(mc -> {
            StationView view = DiegesisClient.focusedStation().orElseThrow();
            var screen = DiegesisClient.toScreen(view.toWorld(x, y, z)).orElseThrow();
            var window = mc.getWindow();
            return new double[]{screen.x * window.getScreenWidth() / window.getGuiScaledWidth(),
                    screen.y * window.getScreenHeight() / window.getGuiScaledHeight()};
        });
        ctx.getInput().setCursorPos(xy[0], xy[1]);
        ctx.waitTick();
    }

    static void hover(ClientGameTestContext ctx, String name, float height) {
        for (int i = 0; i < 25; i++) {
            var target = ctx.computeOnClient(mc -> DiegesisClient.focusedStation().orElseThrow()
                    .node(name).orElseThrow().toScene(0, height, 0));
            point(ctx, target.x, target.y, target.z);
            if (ctx.computeOnClient(mc -> DiegesisClient.focusedStation().orElseThrow()
                    .node(name).orElseThrow().isHovered())) return;
        }
        ctx.takeScreenshot("unable-to-point-at-" + name);
        throw new AssertionError("Cursor did not reach scene node " + name);
    }

    static void openTray(ClientGameTestContext ctx, BlockPos pos) {
        // The middle of this block is open air between the vessels. Aim at the wooden tray.
        var aim = ctx.computeOnClient(mc -> new net.minecraft.world.phys.Vec3(
                pos.getX() + .5, pos.getY() + .075, pos.getZ() + .62).subtract(mc.player.getEyePosition()));
        ctx.getInput().lookAt((float)Math.toDegrees(Math.atan2(-aim.x, aim.z)),
                (float)-Math.toDegrees(Math.atan2(aim.y, aim.horizontalDistance())));
        ctx.waitTicks(4);
        ctx.waitFor(mc -> mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit
                && hit.getBlockPos().equals(pos), 30);
        ctx.getInput().pressKey(options -> options.keyUse);
        ctx.waitFor(mc -> DiegesisClient.isFocused() && DiegesisClient.arrival() == 1
                && DiegesisClient.focusedStation().orElseThrow().pos().equals(pos), 150);
    }

    static int hotbarSlot(ClientGameTestContext ctx, Item item) {
        return ctx.computeOnClient(mc -> {
            for (int i = 0; i < 9; i++) if (mc.player.getInventory().getItem(i).is(item)) return i;
            throw new AssertionError("Missing hotbar item " + item);
        });
    }

    static void putFromHotbar(ClientGameTestContext ctx, Item item, String node) {
        int slot = hotbarSlot(ctx, item);
        ctx.runOnClient(mc -> DiegesisClient.focusedStation().orElseThrow().takeFromInventory(slot));
        ctx.waitFor(mc -> mc.player.inventoryMenu.getCarried().is(item));
        SceneInput.hover(ctx, node, 0);
        ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
    }

    static void startPour(ClientGameTestContext ctx, String source, float gripHeight, String target, float mouthHeight) {
        hover(ctx, source, gripHeight);
        ctx.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        ctx.waitFor(mc -> DiegesisClient.focusedStation().orElseThrow().node(source).orElseThrow().isHeld(), 40);
        var mouth = ctx.computeOnClient(mc -> DiegesisClient.focusedStation().orElseThrow()
                .node(target).orElseThrow().toScene(0, mouthHeight, 0));
        point(ctx, mouth.x, mouth.y, mouth.z);
    }
}
