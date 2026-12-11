package dev.handsonarcana.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.handsonarcana.Arcana;
import dev.handsonarcana.dosing.DosingStation;
import net.fabricmc.fabric.api.recipe.v1.sync.RecipeSynchronization;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import java.util.Optional;

public record InfusionRecipe(Ingredient reagent, Ingredient bottle, int waterMb, int steepTicks, ItemStackTemplate result,
                            Optional<Preparation> preparation)
        implements Recipe<SingleRecipeInput> {
    public record Preparation(ResourceKey<Recipe<?>> cut, ResourceKey<Recipe<?>> grind) {
        private static final Codec<Preparation> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ResourceKey.codec(Registries.RECIPE).fieldOf("cut").forGetter(Preparation::cut),
                ResourceKey.codec(Registries.RECIPE).fieldOf("grind").forGetter(Preparation::grind)
        ).apply(instance, Preparation::new));
    }

    public InfusionRecipe(Ingredient reagent, Ingredient bottle, int waterMb, int steepTicks, ItemStackTemplate result) {
        this(reagent, bottle, waterMb, steepTicks, result, Optional.empty());
    }

    public static final RecipeType<InfusionRecipe> TYPE = new RecipeType<>() {
        @Override public String toString() { return "handsonarcana:infusion"; }
    };
    private static final MapCodec<InfusionRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Ingredient.CODEC.fieldOf("reagent").forGetter(InfusionRecipe::reagent),
            Ingredient.CODEC.fieldOf("bottle").forGetter(InfusionRecipe::bottle),
            Codec.intRange(1, DosingStation.BOTTLE_VOLUME).fieldOf("water_mb").forGetter(InfusionRecipe::waterMb),
            Codec.intRange(1, Integer.MAX_VALUE).fieldOf("steep_ticks").forGetter(InfusionRecipe::steepTicks),
            ItemStackTemplate.CODEC.validate(stack -> stack.count() == 1 ? DataResult.success(stack)
                    : DataResult.error(() -> "An infusion fills one bottle")).fieldOf("result").forGetter(InfusionRecipe::result),
            Preparation.CODEC.optionalFieldOf("preparation").forGetter(InfusionRecipe::preparation)
    ).apply(instance, InfusionRecipe::new));
    private static final RecipeSerializer<InfusionRecipe> SERIALIZER = new RecipeSerializer<>(
            CODEC, ByteBufCodecs.fromCodecWithRegistries(CODEC.codec()));

    public static void register() {
        var id = Arcana.id("infusion");
        Registry.register(BuiltInRegistries.RECIPE_TYPE, id, TYPE);
        Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, id, SERIALIZER);
        RecipeSynchronization.synchronizeRecipeSerializer(SERIALIZER);
    }

    @Override public boolean matches(SingleRecipeInput input, Level level) { return reagent.test(input.item()); }
    @Override public ItemStack assemble(SingleRecipeInput input) { return result.create(); }
    @Override public RecipeSerializer<InfusionRecipe> getSerializer() { return SERIALIZER; }
    @Override public RecipeType<InfusionRecipe> getType() { return TYPE; }
    @Override public PlacementInfo placementInfo() { return PlacementInfo.create(reagent); }
    @Override public RecipeBookCategory recipeBookCategory() { return RecipeBookCategories.CRAFTING_MISC; }
    @Override public boolean showNotification() { return false; }
    @Override public String group() { return ""; }
}
