package dev.handsonarcana.client;

import com.pockyl.diegesis.api.client.book.BookPage;
import com.pockyl.diegesis.api.client.book.BookPageDrawer;
import com.pockyl.diegesis.api.client.book.PageCanvas;
import dev.handsonarcana.Arcana;
import dev.handsonarcana.dosing.DosingStation;
import dev.handsonarcana.recipe.InfusionRecipe;
import dev.handsonarcana.recipe.PlantCuttingRecipe;
import net.fabricmc.fabric.api.recipe.v1.sync.SynchronizedRecipes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import java.util.Optional;

record PreparationPage(ItemStack plant, ItemStack shears, ItemStack petals, ItemStack powder, ItemStack bottle,
                       Component measurement, Component steeping) implements BookPageDrawer {
    private static final ItemStack MORTAR = new ItemStack(Arcana.BLOCK);
    private static final ItemStack TRAY = new ItemStack(DosingStation.BLOCK);
    private static final ItemStack WATER = PotionContents.createItemStack(Items.POTION, Potions.WATER);
    private static final Component PLUS = Component.literal("+"), ARROW = Component.literal("→");

    static Optional<PreparationPage> resolve(SynchronizedRecipes recipes, InfusionRecipe infusion,
                                             InfusionRecipe.Preparation links) {
        var cut = recipes.get(PlantCuttingRecipe.TYPE, links.cut());
        var grind = recipes.get(Arcana.GRINDING, links.grind());
        if (cut == null || grind == null || !cut.value().usableOnBoard()) return Optional.empty();
        var petals = cut.value().result().create();
        var powder = grind.value().result().create();
        if (!grind.value().ingredient().test(petals) || !infusion.reagent().test(powder)) return Optional.empty();
        var plant = cut.value().plant().items().findFirst();
        var bottle = infusion.bottle().items().findFirst();
        if (plant.isEmpty() || bottle.isEmpty()) return Optional.empty();
        int ticks = infusion.steepTicks();
        String seconds = ticks % 20 == 0 ? Integer.toString(ticks / 20) : Double.toString(ticks / 20.0);
        return Optional.of(new PreparationPage(new ItemStack(plant.get()), new ItemStack(cut.value().tool()),
                petals, powder, new ItemStack(bottle.get()),
                Component.translatable("book.handsonarcana.measure_step", infusion.waterMb()),
                Component.translatable("book.handsonarcana.steep_step", seconds)));
    }

    @Override public void draw(PageCanvas canvas, BookPage page) {
        var title = page.result().getHoverName();
        float left = canvas.left() + 2, width = canvas.width() - 13 - left;
        float scale = Math.min(0.87f, width / Math.max(1, canvas.measure(title, 1)));
        canvas.text(title, left + (width - canvas.measure(title, scale)) / 2, 3, scale);

        canvas.centred(Component.translatable("book.handsonarcana.cut_step"), 13, .72f);
        row(canvas, 20, plant, shears, petals, PLUS, ARROW, true);
        canvas.centred(Component.translatable("book.handsonarcana.grind_step"), 34, .72f);
        row(canvas, 41, petals, MORTAR, powder, PLUS, ARROW, true);
        canvas.centred(measurement, 55, .72f);
        row(canvas, 62, WATER, TRAY, powder, ARROW, PLUS, false);
        canvas.centred(steeping, 76, .72f);
        item(canvas, bottle, 20, 83);
        canvas.centred(ARROW, 86, .8f);
        item(canvas, page.result(), 47, 83);
    }

    private static void row(PageCanvas canvas, int y, ItemStack first, ItemStack middle, ItemStack last,
                            Component firstSign, Component secondSign, boolean showYield) {
        item(canvas, first, 9, y);
        canvas.text(firstSign, 25, y + 3, .8f);
        item(canvas, middle, 33, y);
        canvas.text(secondSign, 48, y + 3, .8f);
        item(canvas, last, 55, y);
        if (showYield && last.getCount() > 1)
            canvas.text(Component.literal("×" + last.getCount()), 61, y + 8, .55f);
    }

    private static void item(PageCanvas canvas, ItemStack stack, int x, int y) {
        canvas.item(stack, x, y, 13);
        canvas.tooltip(x, y, 13, 13, stack);
    }
}
