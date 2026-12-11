package dev.handsonarcana.test;

import com.pockyl.diegesis.api.client.DiegesisClient;
import dev.handsonarcana.Arcana;
import dev.handsonarcana.client.InfusionBook;
import dev.handsonarcana.recipe.InfusionRecipe;
import dev.handsonarcana.recipe.PlantCuttingRecipe;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import javax.imageio.ImageIO;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.function.IntPredicate;

final class PreparationBookTest {
    static void read(ClientGameTestContext ctx, ItemStack expectedInfusion) {
        ctx.runOnClient(mc -> {
            var view = DiegesisClient.focusedStation().orElseThrow();
            var recipes = view.level().recipeAccess().getSynchronizedRecipes();
            var entry = recipes.getAllOfType(InfusionRecipe.TYPE).stream()
                    .filter(r -> ItemStack.matches(r.value().result().create(), expectedInfusion)).findFirst().orElseThrow();
            var links = entry.value().preparation().orElseThrow();
            var cut = recipes.get(PlantCuttingRecipe.TYPE, links.cut());
            var grind = recipes.get(Arcana.GRINDING, links.grind());
            if (cut == null || grind == null || !cut.value().plant().test(new ItemStack(Items.PEONY))
                    || !grind.value().ingredient().test(cut.value().result().create()))
                throw new AssertionError("The tray book must link the peony cut to the petal grind");
            var source = new InfusionBook();
            var page = source.pages(view).stream().filter(p -> p.key().equals(entry.id().identifier())).findFirst().orElseThrow();
            var reagent = page.ingredients().getFirst();
            if (source.drawer(page) == null || !reagent.test(grind.value().result().create()) || reagent.test(new ItemStack(Items.DYE.pink())))
                throw new AssertionError("The preparation page must use the powder with its recipe components");
        });

        HerbBoardClientTest.openBook(ctx);
        HerbBoardClientTest.selectPage(ctx, expectedInfusion);
        try {
            var frame = ImageIO.read(ctx.takeScreenshot("peony-infusion-recipe").toFile());
            // Only the first cell of the cut and last cell of the grind. The index and ingredient list also show reagents.
            checkIcon(ctx, frame, 9, 20, color -> {
                int r = color >> 16 & 255, g = color >> 8 & 255, b = color & 255;
                return r > 110 && b > r * 1.035 && r > g * 1.10;
            }, "peony");
            checkIcon(ctx, frame, 55, 41, color -> {
                int r = color >> 16 & 255, g = color >> 8 & 255, b = color & 255;
                return r > 115 && r >= b && b > g * 1.12 && r > g * 1.25;
            }, "peony powder");
        } catch (IOException e) {
            throw new AssertionError("Could not read the open infusion page", e);
        }
        HerbBoardClientTest.closeBook(ctx);
    }

    private static void checkIcon(ClientGameTestContext ctx, BufferedImage image, int x, int y, IntPredicate color,
                                  String name) {
        var cell = HerbBoardClientTest.rightPageRegion(ctx, image, x, y, x + 13, y + 13);
        var bounds = cell.getBounds().intersection(new Rectangle(image.getWidth(), image.getHeight()));
        int pixels = 0;
        for (int v = bounds.y; v < bounds.y + bounds.height; v++)
            for (int u = bounds.x; u < bounds.x + bounds.width; u++)
                if (cell.contains(u + .5, v + .5) && color.test(image.getRGB(u, v))) pixels++;
        if (pixels < 6) throw new AssertionError("Missing " + name + " in the open recipe cell: " + pixels + " pixels");
    }
}
