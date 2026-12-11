package dev.handsonarcana.client;

import com.pockyl.diegesis.api.client.StationBehavior;
import com.pockyl.diegesis.api.client.StationView;
import com.pockyl.diegesis.api.event.SceneEvent;
import com.pockyl.diegesis.api.scene.Visual;
import com.pockyl.diegesis.api.state.StationState;
import dev.handsonarcana.herbs.HerbBoard;
import dev.handsonarcana.recipe.PlantCuttingRecipe;
import net.fabricmc.fabric.api.recipe.v1.sync.SynchronizedRecipes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import org.joml.Vector3f;

public final class HerbBoardBehavior implements StationBehavior {
    private boolean holding;
    private SynchronizedRecipes recipes;

    @Override public void onOpen(StationView view) {
        view.showCaption(Component.translatable("hint.handsonarcana.herb_board"), 5);
        refresh(view);
    }

    @Override public void onSceneReady(StationView view) { refresh(view); }
    @Override public void onStateChanged(StationView view, StationState.Changes changes) { refresh(view); }
    @Override public void onClose(StationView view) { holding = false; }

    @Override public void onEvent(StationView view, SceneEvent event) {
        if (event instanceof SceneEvent.Grab grab && grab.node().equals("shears")) {
            holding = true;
            view.sendAction("shears_grab", new CompoundTag());
        } else if (event instanceof SceneEvent.Release release && release.node().equals("shears")) {
            holding = false;
            view.sendAction("shears_release", new CompoundTag());
        }
    }

    @Override public void tick(StationView view) {
        if (view.level().recipeAccess().getSynchronizedRecipes() != recipes) refresh(view);
        if (!holding || !view.isFocused()) return;
        // A missing projection breaks the stroke on the server as soon as the cursor leaves the board.
        var point = view.cursorOn(HerbBoard.SURFACE);
        var sample = new CompoundTag();
        if (point.isPresent()) {
            sample.putFloat("x", point.get().x);
            sample.putFloat("z", point.get().z);
        }
        view.sendAction("shears_move", sample);
    }

    private void refresh(StationView view) {
        boolean finished = !view.state().getItem(HerbBoard.CUTTINGS).isEmpty();
        view.node("plant").ifPresent(node -> { node.setVisible(!finished); node.setEnabled(!finished); });
        view.node("cuttings").ifPresent(node -> { node.setVisible(finished); node.setEnabled(finished); });
        var plant = view.state().getItem(HerbBoard.PLANT);
        recipes = view.level().recipeAccess().getSynchronizedRecipes();
        var input = new SingleRecipeInput(plant);
        var recipe = recipes.getAllOfType(PlantCuttingRecipe.TYPE).stream().map(RecipeHolder::value)
                .filter(r -> r.matches(input, view.level())).findFirst();
        view.node("specimen").ifPresent(node -> {
            node.setVisible(recipe.isPresent());
            if (recipe.isPresent()) {
                node.setVisual(Visual.ofItem(plant.getItem()).withAnchor(new Vector3f(8, 8, 8))
                        .withItemDisplay(ItemDisplayContext.NONE));
                node.moveTo(HerbBoard.SPECIMEN_X, 0.18f, HerbBoard.SPECIMEN_Z, 0);
                node.rotateTo(-90, 180, 0, 0);
                node.scaleTo(HerbBoard.SPECIMEN_SIZE / 16, 0);
            }
        });
        var cut = recipe.map(PlantCuttingRecipe::cut);
        for (String id : new String[]{"mark_left", "mark_right"}) {
            view.node(id).ifPresent(node -> {
                node.setVisible(cut.isPresent());
                cut.ifPresent(line -> node.moveTo(id.equals("mark_left") ? line.left() : line.right(), 0, line.z(), 0));
            });
        }
    }
}
