package dev.handsonarcana.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.handsonarcana.Arcana;
import dev.handsonarcana.herbs.HerbBoard;
import net.fabricmc.fabric.api.recipe.v1.sync.RecipeSynchronization;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import java.util.Optional;

public record PlantCuttingRecipe(Ingredient plant, Item tool, Cut cut, ItemStackTemplate result,
                                 Optional<Identifier> illustration)
        implements Recipe<SingleRecipeInput> {
    public PlantCuttingRecipe(Ingredient plant, Item tool, Cut cut, ItemStackTemplate result) {
        this(plant, tool, cut, result, Optional.empty());
    }

    /** A horizontal cut on the plant, in scene pixels on the surface of the board. */
    public record Cut(float x, float z, float span) {
        private static final Codec<Cut> CODEC = RecordCodecBuilder.<Cut>create(instance -> instance.group(
                Codec.floatRange(0, 16).fieldOf("x").forGetter(Cut::x),
                Codec.floatRange(1, 15).fieldOf("z").forGetter(Cut::z),
                Codec.floatRange(2, 10).fieldOf("span").forGetter(Cut::span)
        ).apply(instance, Cut::new)).validate(cut -> cut.left() >= 0 && cut.right() <= 16
                ? DataResult.success(cut) : DataResult.error(() -> "Cut marks must lie on the herb board"));
        public float left() { return x - span / 2; }
        public float right() { return x + span / 2; }
    }

    public static final RecipeType<PlantCuttingRecipe> TYPE = new RecipeType<>() {
        @Override public String toString() { return "handsonarcana:plant_cutting"; }
    };
    private static final MapCodec<PlantCuttingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Ingredient.CODEC.fieldOf("plant").forGetter(PlantCuttingRecipe::plant),
            BuiltInRegistries.ITEM.byNameCodec().fieldOf("tool").forGetter(PlantCuttingRecipe::tool),
            Cut.CODEC.fieldOf("cut").forGetter(PlantCuttingRecipe::cut),
            ItemStackTemplate.CODEC.fieldOf("result").forGetter(PlantCuttingRecipe::result),
            Identifier.CODEC.optionalFieldOf("illustration").forGetter(PlantCuttingRecipe::illustration)
    ).apply(instance, PlantCuttingRecipe::new));
    private static final RecipeSerializer<PlantCuttingRecipe> SERIALIZER = new RecipeSerializer<>(
            CODEC, ByteBufCodecs.fromCodecWithRegistries(CODEC.codec()));

    public static void register() {
        var id = Arcana.id("plant_cutting");
        Registry.register(BuiltInRegistries.RECIPE_TYPE, id, TYPE);
        Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, id, SERIALIZER);
        RecipeSynchronization.synchronizeRecipeSerializer(SERIALIZER);
    }

    public boolean usableOnBoard() { return tool == HerbBoard.TOOL; }
    @Override public boolean matches(SingleRecipeInput input, Level level) { return usableOnBoard() && plant.test(input.item()); }
    @Override public ItemStack assemble(SingleRecipeInput input) { return result.create(); }
    @Override public RecipeSerializer<PlantCuttingRecipe> getSerializer() { return SERIALIZER; }
    @Override public RecipeType<PlantCuttingRecipe> getType() { return TYPE; }
    @Override public PlacementInfo placementInfo() { return PlacementInfo.create(plant); }
    @Override public RecipeBookCategory recipeBookCategory() { return RecipeBookCategories.CRAFTING_MISC; }
    @Override public boolean showNotification() { return false; }
    @Override public String group() { return ""; }
}
