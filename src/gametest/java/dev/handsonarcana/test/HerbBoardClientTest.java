package dev.handsonarcana.test;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import com.pockyl.diegesis.api.client.DiegesisClient;
import com.pockyl.diegesis.api.client.StationView;
import com.pockyl.diegesis.api.client.book.Book;
import dev.handsonarcana.client.HerbBook;
import dev.handsonarcana.client.InfusionBook;
import dev.handsonarcana.dosing.DosingStation;
import dev.handsonarcana.herbs.HerbBoard;
import dev.handsonarcana.recipe.PlantCuttingRecipe;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import javax.imageio.ImageIO;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class HerbBoardClientTest implements FabricClientGameTest {
    @Override public void runTest(ClientGameTestContext ctx) {
        try (var world = ctx.worldBuilder().create()) {
            var server = world.getServer();
            var keys = ctx.getInput();
            BlockPos origin = ctx.computeOnClient(mc -> mc.player.blockPosition());
            BlockPos tray = origin.north(2).above(), board = tray.east(2), soil = origin.west(2).below();
            server.runCommand("fill %s %s minecraft:spruce_planks".formatted(coords(tray.below()), coords(board.below())));
            server.runCommand("setblock " + coords(tray) + " handsonarcana:dosing_table");
            server.runCommand("setblock " + coords(board) + " handsonarcana:herb_board");
            server.runCommand("setblock " + coords(soil) + " minecraft:grass_block");
            server.runCommand("gamemode survival @p");
            server.runCommand("item replace entity @p hotbar.1 with minecraft:peony");
            server.runCommand("item replace entity @p hotbar.2 with minecraft:lilac");
            ctx.waitFor(mc -> mc.level.getBlockState(board).is(HerbBoard.BLOCK) && mc.level.getBlockState(tray).is(DosingStation.BLOCK));
            world.getConnection().waitForChunksRender();
            var entry = recipe(world, Items.PEONY);
            var lilac = recipe(world, Items.LILAC);
            if (entry.id().equals(lilac.id()) || Math.abs(entry.value().cut().z() - lilac.value().cut().z()) <= 2)
                throw new AssertionError("The two plants must have distinct recipes and non-overlapping cutting bands");

            SceneInput.openTray(ctx, tray);
            verifyBookEntry(ctx, entry, Items.PEONY, 1);
            verifyBookEntry(ctx, lilac, Items.LILAC, 2);
            openBook(ctx);
            selectPage(ctx, entry.value().result().create());
            verifyIllustration(ctx, ctx.takeScreenshot("herbal-cut-book"), Items.PEONY);
            selectPage(ctx, lilac.value().result().create());
            verifyIllustration(ctx, ctx.takeScreenshot("herbal-lilac-book"), Items.LILAC);
            closeBook(ctx);
            leave(ctx);

            SceneInput.openTray(ctx, board);
            closeBook(ctx);
            ctx.runOnClient(mc -> view().takeFromInventory(1));
            ctx.waitFor(mc -> mc.player.inventoryMenu.getCarried().is(Items.PEONY));
            SceneInput.hover(ctx, "plant", 0);
            keys.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            ctx.waitFor(mc -> view().state().getItem(HerbBoard.PLANT).is(Items.PEONY)
                    && view().node("mark_left").orElseThrow().isVisible() && view().node("specimen").orElseThrow().isVisible()
                    && view().node("shears_item").orElseThrow().visual().orElseThrow().item().orElseThrow() == Items.SHEARS);
            var line = entry.value().cut();
            verifySpecimen(ctx, Items.PEONY, line);
            holdShears(ctx);
            SceneInput.point(ctx, line.left() - .3f, HerbBoard.SURFACE, line.z());
            SceneInput.point(ctx, line.x(), HerbBoard.SURFACE, line.z());
            keys.releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
            ctx.waitTicks(5);
            leave(ctx);
            SceneInput.openTray(ctx, board);
            ctx.waitFor(mc -> view().state().getItem(HerbBoard.PLANT).is(Items.PEONY) && view().state().getItem(HerbBoard.CUTTINGS).isEmpty());
            ctx.waitTicks(105);
            verifyShearsOrientation(ctx, ctx.takeScreenshot("herbal-board-ready"));
            holdShears(ctx);
            sweep(ctx, line, "herbal-cut-stem");
            keys.releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
            ctx.waitFor(mc -> ItemStack.matches(view().state().getItem(HerbBoard.CUTTINGS), entry.value().result().create()), 60);
            SceneInput.hover(ctx, "cuttings", 0);
            keys.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            ctx.waitFor(mc -> mc.player.inventoryMenu.getCarried().is(Items.PINK_PETALS));
            leave(ctx);
            world.getConnection().waitForServerboundPackets();
            boolean harvested = server.computeOnServer(s -> {
                var inv = world.getConnection().getServerPlayer().getInventory();
                var host = (dev.handsonarcana.herbs.HerbBoardEntity)world.getConnection().getServerLevel().getBlockEntity(board);
                return inv.countItem(Items.PEONY) == 0 && inv.countItem(Items.PINK_PETALS) == 1
                        && host.stationState().getItem(HerbBoard.PLANT).isEmpty() && host.stationState().getItem(HerbBoard.CUTTINGS).isEmpty();
            });
            if (!harvested) throw new AssertionError("One peony must give one usable pink petals item");

            int slot = ctx.computeOnClient(mc -> {
                for (int i = 0; i < 9; i++) if (mc.player.getInventory().getItem(i).is(Items.PINK_PETALS)) return i;
                throw new AssertionError("Petals missing from the hotbar");
            });
            keys.pressKey(options -> options.keyHotbarSlots[slot]);
            ctx.waitFor(mc -> mc.player.getMainHandItem().is(Items.PINK_PETALS));
            var aim = ctx.computeOnClient(mc -> Vec3.atBottomCenterOf(soil.above()).subtract(mc.player.getEyePosition()));
            keys.lookAt((float)Math.toDegrees(Math.atan2(-aim.x, aim.z)), (float)-Math.toDegrees(Math.atan2(aim.y, aim.horizontalDistance())));
            ctx.waitFor(mc -> mc.hitResult instanceof BlockHitResult hit && hit.getBlockPos().equals(soil) && hit.getDirection() == Direction.UP);
            keys.pressKey(options -> options.keyUse);
            ctx.waitFor(mc -> mc.level.getBlockState(soil.above()).is(Blocks.PINK_PETALS));
            world.getConnection().waitForServerboundPackets();
            if (!server.computeOnServer(s -> world.getConnection().getServerLevel().getBlockState(soil.above()).is(Blocks.PINK_PETALS)
                    && world.getConnection().getServerPlayer().getInventory().countItem(Items.PINK_PETALS) == 0))
                throw new AssertionError("Planting must consume the harvested petals in survival");
            ctx.waitTicks(10);
            ctx.takeScreenshot("herbal-petals-planted");
            cutLilac(ctx, world, board, line, lilac.value());
            verifyReloadedIllustration(ctx, world, board);
        }
    }

    static RecipeHolder<PlantCuttingRecipe> recipe(TestSingleplayerContext world, Item item) {
        return world.getServer().computeOnServer(s -> {
            var level = world.getConnection().getServerLevel();
            return level.recipeAccess().getRecipeFor(PlantCuttingRecipe.TYPE, new SingleRecipeInput(new ItemStack(item)), level).orElseThrow();
        });
    }

    private static void verifyBookEntry(ClientGameTestContext ctx, RecipeHolder<PlantCuttingRecipe> recipe, Item plant, int count) {
        var source = new InfusionBook();
        ctx.waitFor(mc -> source.pages(view()).stream().anyMatch(page -> page.key().equals(recipe.id().identifier())
                && source.drawer(page) != null && page.ingredients().getFirst().test(new ItemStack(plant))
                && page.foot().getFirst().is(Items.SHEARS) && page.result().is(Items.PINK_PETALS)
                && page.result().getCount() == count && ItemStack.matches(page.result(), recipe.value().result().create())));
    }

    private static void verifyReloadedIllustration(ClientGameTestContext ctx, TestSingleplayerContext world, BlockPos board) {
        // Override the same ID in this disposable world, as an author would when balancing a datapack.
        String recipePath = "data/handsonarcana_tests/recipe/cut_lilac.json";
        var pack = world.getWorldSave().getSaveDirectory().resolve("datapacks/illustrated_cut");
        try (var reader = new InputStreamReader(HerbBoardClientTest.class.getResourceAsStream("/" + recipePath), StandardCharsets.UTF_8)) {
            var json = JsonParser.parseReader(reader).getAsJsonObject();
            json.addProperty("illustration", "minecraft:textures/block/emerald_block.png");
            json.getAsJsonObject("result").addProperty("count", 3);
            Files.createDirectories(pack.resolve(recipePath).getParent());
            Files.writeString(pack.resolve(recipePath), json.toString());
            Files.writeString(pack.resolve("pack.mcmeta"),
                    "{\"pack\":{\"description\":\"Illustration test\",\"min_format\":121,\"max_format\":121}}");
        } catch (IOException e) {
            throw new AssertionError("Could not write the test world's recipe override", e);
        }
        world.getServer().runCommand("reload");
        SceneInput.openTray(ctx, board);
        openBook(ctx);
        // The new count distinguishes the reloaded page from the old two-petal page in the book's cache.
        var source = new HerbBook();
        ctx.waitFor(mc -> source.pages(view()).stream().anyMatch(page -> page.ingredients().getFirst().test(new ItemStack(Items.LILAC))
                && page.result().getCount() == 3), 300);
        selectPage(ctx, new ItemStack(Items.PINK_PETALS, 3));
        try {
            var frame = ImageIO.read(ctx.takeScreenshot("herbal-book-custom-illustration").toFile());
            var middle = rightPageRegion(ctx, frame, 27, 24, 48, 46);
            var bounds = middle.getBounds();
            int sampled = 0, green = 0;
            for (int y = bounds.y; y < bounds.y + bounds.height; y++) {
                for (int x = bounds.x; x < bounds.x + bounds.width; x++) {
                    if (!middle.contains(x + .5, y + .5)) continue;
                    int rgb = frame.getRGB(x, y), r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
                    sampled++;
                    if (g > r * 1.35 && g > b * 1.20) green++;
                }
            }
            if (sampled < 12 || green < sampled * .75)
                throw new AssertionError("The reloaded page must show the emerald test picture: " + green + "/" + sampled);
        } catch (IOException e) {
            throw new AssertionError("Could not inspect the custom recipe illustration", e);
        }
        closeBook(ctx);
    }

    private static void verifySpecimen(ClientGameTestContext ctx, Item plant, PlantCuttingRecipe.Cut cut) {
        ctx.waitFor(mc -> {
            var specimen = view().node("specimen").orElseThrow();
            var left = view().node("mark_left").orElseThrow();
            var right = view().node("mark_right").orElseThrow();
            return specimen.isVisible() && specimen.visual().orElseThrow().item().orElseThrow() == plant
                    && left.isVisible() && right.isVisible()
                    && Math.abs(left.scenePosition().x - cut.left()) < .01f && Math.abs(left.scenePosition().z - cut.z()) < .01f
                    && Math.abs(right.scenePosition().x - cut.right()) < .01f && Math.abs(right.scenePosition().z - cut.z()) < .01f;
        });
    }

    static void sweep(ClientGameTestContext ctx, PlantCuttingRecipe.Cut line, String screenshot) {
        for (int step = 0; step <= 8; step++) {
            float x = line.right() + .4f - (line.span() + .8f) * step / 8;
            SceneInput.point(ctx, x, HerbBoard.SURFACE, line.z());
            ctx.waitTick();
            if (step == 4 && screenshot != null) ctx.takeScreenshot(screenshot);
        }
    }

    private static void cutLilac(ClientGameTestContext ctx, TestSingleplayerContext world, BlockPos board,
                                 PlantCuttingRecipe.Cut wrongLine, PlantCuttingRecipe recipe) {
        var keys = ctx.getInput();
        SceneInput.openTray(ctx, board);
        ctx.runOnClient(mc -> view().takeFromInventory(2));
        ctx.waitFor(mc -> mc.player.inventoryMenu.getCarried().is(Items.LILAC));
        SceneInput.hover(ctx, "plant", 0);
        keys.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        ctx.waitFor(mc -> view().state().getItem(HerbBoard.PLANT).is(Items.LILAC));
        verifySpecimen(ctx, Items.LILAC, recipe.cut());
        holdShears(ctx);
        sweep(ctx, wrongLine, null);
        keys.releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        ctx.waitTicks(18);
        world.getConnection().waitForServerboundPackets();
        if (!world.getServer().computeOnServer(s -> {
            var host = (dev.handsonarcana.herbs.HerbBoardEntity)world.getConnection().getServerLevel().getBlockEntity(board);
            return host.stationState().getItem(HerbBoard.PLANT).is(Items.LILAC) && host.stationState().getItem(HerbBoard.CUTTINGS).isEmpty();
        })) throw new AssertionError("Cutting along the peony line must leave the lilac intact");
        holdShears(ctx);
        sweep(ctx, recipe.cut(), "herbal-lilac-cut");
        keys.releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        ctx.waitFor(mc -> ItemStack.matches(view().state().getItem(HerbBoard.CUTTINGS), recipe.result().create()));
        SceneInput.hover(ctx, "cuttings", 0);
        keys.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        ctx.waitFor(mc -> ItemStack.matches(mc.player.inventoryMenu.getCarried(), new ItemStack(Items.PINK_PETALS, 2)));
        leave(ctx);
        world.getConnection().waitForServerboundPackets();
        if (!world.getServer().computeOnServer(s -> {
            var inv = world.getConnection().getServerPlayer().getInventory();
            var host = (dev.handsonarcana.herbs.HerbBoardEntity)world.getConnection().getServerLevel().getBlockEntity(board);
            return inv.countItem(Items.PINK_PETALS) == 2 && inv.countItem(Items.LILAC) == 0
                    && host.stationState().getItem(HerbBoard.CUTTINGS).isEmpty() && host.stationState().getItem(HerbBoard.PLANT).isEmpty();
        })) throw new AssertionError("Harvesting the test-only lilac must deliver two real petals and empty the board");
    }

    // On the vanilla inventory sprite the silver blades lie above and to the right of the red handles.
    private static void verifyShearsOrientation(ClientGameTestContext ctx, Path screenshot) {
        var bounds = ctx.computeOnClient(mc -> {
            var item = view().node("shears_item").orElseThrow();
            var limits = new float[]{1, 1, 0, 0};
            for (float dx : new float[]{-8, 8}) for (float dy : new float[]{-8, 8}) {
                var p = item.toScene(dx, dy, 0);
                var xy = DiegesisClient.toScreen(view().toWorld(p.x, p.y, p.z)).orElseThrow();
                float x = xy.x / mc.getWindow().getGuiScaledWidth(), y = xy.y / mc.getWindow().getGuiScaledHeight();
                limits[0] = Math.min(limits[0], x);
                limits[1] = Math.min(limits[1], y);
                limits[2] = Math.max(limits[2], x);
                limits[3] = Math.max(limits[3], y);
            }
            return limits;
        });
        try {
            var frame = ImageIO.read(screenshot.toFile());
            int steel = 0, red = 0;
            double steelX = 0, steelY = 0, redX = 0, redY = 0;
            for (int y = (int)(bounds[1] * frame.getHeight()); y < bounds[3] * frame.getHeight(); y++) {
                for (int x = (int)(bounds[0] * frame.getWidth()); x < bounds[2] * frame.getWidth(); x++) {
                    int rgb = frame.getRGB(x, y), r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
                    if (r > 76 && Math.abs(r - g) < 12 && b >= r - 4 && b < r * 1.35) {
                        steel++; steelX += x; steelY += y;
                    } else if (r > 55 && r > 1.65 * g && r > 1.55 * b) {
                        red++; redX += x; redY += y;
                    }
                }
            }
            if (steel < 20 || red < 20 || steelX / steel <= redX / red || steelY / steel >= redY / red)
                throw new AssertionError("The shears on the board do not match the inventory orientation");
        } catch (IOException e) {
            throw new AssertionError("Could not inspect the shears on the board", e);
        }
    }

    private static String coords(BlockPos pos) { return "%d %d %d".formatted(pos.getX(), pos.getY(), pos.getZ()); }
    private static StationView view() { return DiegesisClient.focusedStation().orElseThrow(); }
    private static void leave(ClientGameTestContext ctx) {
        ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
        ctx.waitFor(mc -> !DiegesisClient.isFocused(), 80);
        ctx.waitTicks(24);
    }
    static void holdShears(ClientGameTestContext ctx) {
        SceneInput.hover(ctx, "shears", .45f);
        ctx.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        ctx.waitFor(mc -> view().node("shears").orElseThrow().isHeld(), 40);
    }

    static void openBook(ClientGameTestContext ctx) {
        ctx.waitTicks(25);
        if (ctx.computeOnClient(mc -> view().node("book_open").orElseThrow().scenePosition().y < 6)) {
            SceneInput.hover(ctx, "book_open", 0);
            ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        }
        ctx.waitFor(mc -> view().node("book_open").orElseThrow().scenePosition().y > 7);
        ctx.waitTicks(25);
    }

    static void closeBook(ClientGameTestContext ctx) {
        // Each station remembers its own book between launches. Close it before aiming at the board.
        ctx.waitTicks(25);
        if (ctx.computeOnClient(mc -> view().node("book_open").orElseThrow().scenePosition().y > 6)) {
            pointAtPage(ctx, false, 65, 6);
            ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        }
        ctx.waitFor(mc -> view().node("book_open").orElseThrow().scenePosition().y < 4, 80);
    }

    static void selectPage(ClientGameTestContext ctx, ItemStack expected) {
        // The three columns of the physical book's index, in Diegesis 26.3 page units.
        for (int cell = 0; cell < 12; cell++) {
            pointAtPage(ctx, true, 15.5f + 18 * (cell % 3), 13.5f + 18 * (cell / 3));
            ctx.waitTicks(3);
            if (ctx.computeOnClient(mc -> ItemStack.matches(Book.hoveredStack(), expected))) {
                ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
                ctx.getInput().setCursorPos(35, 40);
                ctx.waitTicks(65);
                return;
            }
        }
        ctx.takeScreenshot("herbal-index-miss");
        throw new AssertionError("Could not select the requested recipe in the physical index: " + expected);
    }

    private static void pointAtPage(ClientGameTestContext ctx, boolean left, float u, float v) {
        float along = (left ? 72 - u : u) * .06f;
        var target = ctx.computeOnClient(mc -> view().node("book_open").orElseThrow()
                .toScene((left ? 1 : -1) * along * .994f, .78f + along * .108f, (48 - v) * .06f));
        SceneInput.point(ctx, target.x, target.y, target.z);
    }

    private static void verifyIllustration(ClientGameTestContext ctx, Path screenshot, Item plant) {
        try {
            var frame = ImageIO.read(screenshot.toFile());
            // Project just the right page's illustrated panel. The index and the recipe footer also contain pink items.
            var panel = rightPageRegion(ctx, frame, 32, 13, 70, 52);
            var bounds = panel.getBounds().intersection(new java.awt.Rectangle(frame.getWidth(), frame.getHeight()));
            int peonyPixels = 0, lilacPixels = 0;
            for (int y = bounds.y; y < bounds.y + bounds.height; y++) {
                for (int x = bounds.x; x < bounds.x + bounds.width; x++) {
                    if (!panel.contains(x + .5, y + .5)) continue;
                    int rgb = frame.getRGB(x, y), r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
                    // The peony has pale blue-pink petals. Most lilac petals are darker and have equal red and blue.
                    if (r > 125 && g > 65 && b > r * 1.035 && r > g * 1.10) peonyPixels++;
                    if (r > 120 && g > 55 && Math.abs(r - b) < 9 && r > g * 1.5) lilacPixels++;
                }
            }
            int wanted = plant == Items.PEONY ? peonyPixels : lilacPixels;
            int other = plant == Items.PEONY ? lilacPixels : peonyPixels;
            if (wanted < Math.max(12, bounds.width * bounds.height / 50) || wanted <= other)
                throw new AssertionError("The open illustration must show " + plant + ", found peony/lilac pixels " + peonyPixels + "/" + lilacPixels);

            // Sample the central two units of the four-unit paper gap, clear of the icons' antialiased edges.
            var gap = rightPageRegion(ctx, frame, 30.5f, 32, 32.5f, 47);
            var strip = gap.getBounds().intersection(new java.awt.Rectangle(frame.getWidth(), frame.getHeight()));
            int sampled = 0, paper = 0;
            for (int y = strip.y; y < strip.y + strip.height; y++) {
                for (int x = strip.x; x < strip.x + strip.width; x++) {
                    if (!gap.contains(x + .5, y + .5)) continue;
                    sampled++;
                    int rgb = frame.getRGB(x, y), r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
                    if (r >= 165 && g >= 150 && b >= 115 && r >= g && g >= b + 5) paper++;
                }
            }
            if (sampled < 8 || paper < sampled * .85)
                throw new AssertionError("Expected visible paper between the shears and peony: " + paper + "/" + sampled);
        } catch (IOException e) {
            throw new AssertionError("Could not inspect the captured page", e);
        }
    }

    static java.awt.Polygon rightPageRegion(ClientGameTestContext ctx, java.awt.image.BufferedImage frame,
                                                     float left, float top, float right, float bottom) {
        return ctx.computeOnClient(mc -> {
            var polygon = new java.awt.Polygon();
            var book = view().node("book_open").orElseThrow();
            var window = mc.getWindow();
            for (float[] corner : new float[][]{{left, top}, {right, top}, {right, bottom}, {left, bottom}}) {
                float along = corner[0] * .06f;
                var scene = book.toScene(-along * .994f, .78f + along * .108f, (48 - corner[1]) * .06f);
                var screen = DiegesisClient.toScreen(view().toWorld(scene.x, scene.y, scene.z)).orElseThrow();
                polygon.addPoint(Math.round(screen.x * frame.getWidth() / window.getGuiScaledWidth()),
                        Math.round(screen.y * frame.getHeight() / window.getGuiScaledHeight()));
            }
            return polygon;
        });
    }
}
