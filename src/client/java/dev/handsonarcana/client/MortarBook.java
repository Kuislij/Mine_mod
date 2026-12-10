package dev.handsonarcana.client;

import com.pockyl.diegesis.api.client.StationView;
import com.pockyl.diegesis.api.client.book.BookPage;
import com.pockyl.diegesis.api.client.book.BookSource;
import dev.handsonarcana.Arcana;
import dev.handsonarcana.mortar.MortarLogic;
import net.fabricmc.fabric.api.recipe.v1.sync.SynchronizedRecipes;
import net.minecraft.world.item.ItemStack;
import java.util.List;

public final class MortarBook implements BookSource {
    private SynchronizedRecipes previous;
    private List<BookPage> pages = List.of();

    @Override public List<BookPage> pages(StationView view) {
        var recipes = view.level().recipeAccess().getSynchronizedRecipes();
        if (previous != recipes) {
            pages = recipes.getAllOfType(Arcana.GRINDING).stream()
                    .map(entry -> new BookPage(entry.id().identifier(), entry.value().result().create(),
                            List.of(entry.value().ingredient())))
                    .toList();
            previous = recipes;
        }
        return pages;
    }

    @Override public List<ItemStack> inStation(StationView view) {
        return List.of(view.state().getItem(MortarLogic.BOWL));
    }

    @Override public String memory() { return "handsonarcana_mortar"; }
}
