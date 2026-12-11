package dev.handsonarcana.client;

import com.mojang.renderpearl.api.textures.GpuTexture;
import com.pockyl.diegesis.api.client.StationView;
import com.pockyl.diegesis.api.client.book.BookPage;
import com.pockyl.diegesis.api.client.book.BookPageDrawer;
import com.pockyl.diegesis.api.client.book.BookSource;
import com.pockyl.diegesis.api.client.book.PageCanvas;
import dev.handsonarcana.herbs.HerbBoard;
import dev.handsonarcana.recipe.PlantCuttingRecipe;
import net.fabricmc.fabric.api.recipe.v1.sync.SynchronizedRecipes;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class HerbBook implements BookSource {
    private SynchronizedRecipes previous;
    private List<BookPage> pages = List.of();
    private final Map<Object, BookPageDrawer> drawings = new HashMap<>();

    @Override public List<BookPage> pages(StationView view) {
        var recipes = view.level().recipeAccess().getSynchronizedRecipes();
        if (previous != recipes) {
            drawings.clear();
            pages = recipes.getAllOfType(PlantCuttingRecipe.TYPE).stream().filter(entry -> entry.value().usableOnBoard()).map(entry -> {
                var recipe = entry.value();
                var key = entry.id().identifier();
                var example = recipe.plant().items().findFirst().map(ItemStack::new).orElse(ItemStack.EMPTY);
                var picture = recipe.illustration().map(RecipePicture::new);
                drawings.put(key, (canvas, page) -> illustrate(canvas, page, recipe.cut(), example, picture));
                return new BookPage(key, recipe.result().create(), List.of(recipe.plant()), List.of(new ItemStack(recipe.tool())),
                        Component.translatable("book.handsonarcana.stem_cut"), null, null);
            }).toList();
            previous = recipes;
        }
        return pages;
    }

    @Override public BookPageDrawer drawer(BookPage page) { return drawings.get(page.key()); }
    @Override public List<ItemStack> inStation(StationView view) { return List.of(view.state().getItem(HerbBoard.PLANT)); }
    @Override public String memory() { return "handsonarcana_herbs"; }

    private static void illustrate(PageCanvas canvas, BookPage page, PlantCuttingRecipe.Cut cut, ItemStack plant,
                                   Optional<RecipePicture> picture) {
        float mid = canvas.middle();
        var title = page.result().getHoverName();
        float titleLeft = canvas.left() + 2, titleWidth = canvas.width() - 13 - titleLeft;
        float titleScale = Math.min(0.87f, titleWidth / Math.max(1, canvas.measure(title, 1)));
        canvas.text(title, titleLeft + (titleWidth - canvas.measure(title, titleScale)) / 2, 4, titleScale);
        if (picture.isEmpty() || !picture.get().draw(canvas)) {
            drawCut(canvas, page.foot().getFirst(), cut, plant);
        }
        canvas.wrapped(page.note(), canvas.left() + 3, 62, canvas.width() - canvas.left() - 6, 0.63f, 3);
        canvas.item(plant, mid - 21, 81, 13);
        canvas.tooltip(mid - 21, 81, 13, 13, plant);
        canvas.centred(Component.literal("→"), 84, 0.82f);
        canvas.item(page.result(), mid + 8, 81, 13);
        canvas.tooltip(mid + 8, 81, 13, 13, page.result());
        if (page.result().getCount() > 1) {
            canvas.text(Component.literal("×" + page.result().getCount()), mid + 22, 84, 0.60f);
        }
    }

    private static void drawCut(PageCanvas canvas, ItemStack tool, PlantCuttingRecipe.Cut cut, ItemStack plant) {
        float mid = canvas.middle();
        float size = 36, plantX = mid - 5, plantY = 14;
        canvas.item(plant, plantX, plantY, size);
        // The blades point toward the cut at its height. Keep both item rectangles apart on the page.
        float scale = size / HerbBoard.SPECIMEN_SIZE;
        float contactY = plantY + size / 2 + (HerbBoard.SPECIMEN_Z - cut.z()) * scale;
        float toolSize = 22, gap = 4;
        float toolX = plantX - gap - toolSize, toolY = contactY - toolSize / 4;
        canvas.item(tool, toolX, toolY, toolSize);
        canvas.tooltip(toolX, toolY, toolSize, toolSize, tool);
    }

    private static final class RecipePicture {
        private final Identifier id;
        private GpuTexture lastTexture;
        private boolean available;

        private RecipePicture(Identifier id) { this.id = id; }

        private boolean draw(PageCanvas canvas) {
            var client = Minecraft.getInstance();
            var texture = client.getTextureManager().getTexture(id).getTexture();
            // Minecraft replaces the GPU texture when packs reload, including its missing-texture substitute.
            if (texture != lastTexture) {
                lastTexture = texture;
                available = client.getResourceManager().getResource(id).isPresent();
            }
            if (!available) return false;
            int width = texture.getWidth(0), height = texture.getHeight(0);
            float scale = Math.min((canvas.width() - canvas.left() - 8) / width, 42f / height);
            float drawnWidth = width * scale, drawnHeight = height * scale;
            canvas.image(id, width, height, 0, 0, width, height, canvas.middle() - drawnWidth / 2,
                    36 - drawnHeight / 2, drawnWidth, drawnHeight, 0xffffffff, 0);
            return true;
        }
    }
}
