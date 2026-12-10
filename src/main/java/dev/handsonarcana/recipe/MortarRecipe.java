package dev.handsonarcana.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.handsonarcana.Arcana;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;

import java.util.List;

public record MortarRecipe(Ingredient ingredient, List<Grind> steps, ItemStackTemplate result, int color)
        implements Recipe<SingleRecipeInput> {
    public record Grind(int travel) {
        static final Codec<Grind> CODEC = Codec.intRange(4, 256).fieldOf("grind").xmap(Grind::new, Grind::travel).codec();
    }

    public static final MapCodec<MortarRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Ingredient.CODEC.fieldOf("ingredient").forGetter(MortarRecipe::ingredient),
            Grind.CODEC.listOf(1, 16).fieldOf("steps").forGetter(MortarRecipe::steps),
            ItemStackTemplate.CODEC.fieldOf("result").forGetter(MortarRecipe::result),
            Codec.intRange(0, 0xffffff).optionalFieldOf("powder_rgb", 0xc6aa88).forGetter(MortarRecipe::color)
    ).apply(instance, MortarRecipe::new));

    public int totalTravel() { return steps.stream().mapToInt(Grind::travel).sum(); }
    @Override public boolean matches(SingleRecipeInput input, Level level) { return ingredient.test(input.item()); }
    @Override public ItemStack assemble(SingleRecipeInput input) { return result.create(); }
    @Override public RecipeSerializer<MortarRecipe> getSerializer() { return Arcana.SERIALIZER; }
    @Override public RecipeType<MortarRecipe> getType() { return Arcana.GRINDING; }
    @Override public PlacementInfo placementInfo() { return PlacementInfo.create(ingredient); }
    @Override public RecipeBookCategory recipeBookCategory() { return RecipeBookCategories.CRAFTING_MISC; }
    @Override public boolean showNotification() { return false; }
    @Override public String group() { return ""; }
}
