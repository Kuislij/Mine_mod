package dev.handsonarcana.client;

import com.pockyl.diegesis.api.client.StationView;
import com.pockyl.diegesis.api.client.book.BookPage;
import com.pockyl.diegesis.api.client.book.BookPageDrawer;
import com.pockyl.diegesis.api.client.book.BookSource;
import dev.handsonarcana.dosing.DosingStation;
import dev.handsonarcana.recipe.InfusionRecipe;
import net.fabricmc.fabric.api.recipe.v1.sync.SynchronizedRecipes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

public final class InfusionBook implements BookSource {
    private SynchronizedRecipes previous;
    private List<BookPage> pages = List.of();
    private final HerbBook herbs = new HerbBook();
    private final Map<Object, PreparationPage> preparations = new HashMap<>();

    @Override public List<BookPage> pages(StationView view) {
        var recipes = view.level().recipeAccess().getSynchronizedRecipes();
        if (previous != recipes) {
            preparations.clear();
            var infusions = recipes.getAllOfType(InfusionRecipe.TYPE).stream().map(entry -> {
                var recipe = entry.value();
                var key = entry.id().identifier();
                recipe.preparation().flatMap(links -> PreparationPage.resolve(recipes, recipe, links))
                        .ifPresent(preparation -> preparations.put(key, preparation));
                return new BookPage(key, recipe.result().create(),
                        List.of(recipe.reagent(), recipe.bottle()), List.of(),
                        Component.translatable("book.handsonarcana.infusion", recipe.waterMb(),
                                recipe.steepTicks() / 20.0), null, null);
            });
            pages = Stream.concat(infusions, herbs.pages(view).stream()).toList();
            previous = recipes;
        }
        return pages;
    }

    @Override public List<ItemStack> inStation(StationView view) {
        return List.of(view.state().getItem(DosingStation.REAGENT), view.state().getItem(DosingStation.DOCK));
    }

    @Override public String memory() { return "handsonarcana_infusions"; }
    @Override public BookPageDrawer drawer(BookPage page) {
        var preparation = preparations.get(page.key());
        return preparation == null ? herbs.drawer(page) : preparation;
    }
}
