package dev.handsonarcana;

import com.pockyl.diegesis.api.Diegesis;
import com.pockyl.diegesis.api.state.SlotRules;
import com.pockyl.diegesis.api.state.StationSchema;
import com.pockyl.diegesis.api.station.StationType;
import dev.handsonarcana.mortar.*;
import dev.handsonarcana.recipe.MortarRecipe;
import dev.handsonarcana.recipe.InfusionRecipe;
import dev.handsonarcana.recipe.PlantCuttingRecipe;
import dev.handsonarcana.herbs.HerbBoard;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleBuilder;
import net.minecraft.world.level.gamerules.GameRule;
import net.fabricmc.fabric.api.recipe.v1.sync.RecipeSynchronization;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;

public final class Arcana implements ModInitializer {
    public static final Identifier MORTAR = id("alchemical_mortar");
    public static final GameRule<Integer> GRINDING_SENSITIVITY = GameRuleBuilder.forInteger(100)
            .range(25, 200).buildAndRegister(id("grinding_sensitivity"));
    public static final ResourceKey<Block> BLOCK_KEY = ResourceKey.create(Registries.BLOCK, MORTAR);
    public static final MortarBlock BLOCK = new MortarBlock(BlockBehaviour.Properties.of()
            .setId(BLOCK_KEY).strength(2).sound(SoundType.DEEPSLATE).noOcclusion());
    public static final BlockEntityType<MortarEntity> ENTITY =
            FabricBlockEntityTypeBuilder.create(MortarEntity::new, BLOCK).build();
    public static final StationSchema SCHEMA = StationSchema.builder()
            .slots("bowl", 1, SlotRules.DEFAULT.maxStack(1).kept())
            .slots("product", 1, SlotRules.DEFAULT.kept().accepts(stack -> false)).build();
    public static final RecipeType<MortarRecipe> GRINDING = new RecipeType<>() {
        @Override public String toString() { return "handsonarcana:grinding"; }
    };
    public static final RecipeSerializer<MortarRecipe> SERIALIZER = new RecipeSerializer<>(
            MortarRecipe.CODEC, ByteBufCodecs.fromCodecWithRegistries(MortarRecipe.CODEC.codec()));

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("handsonarcana", path);
    }

    @Override public void onInitialize() {
        InfusionRecipe.register();
        PlantCuttingRecipe.register();
        HerbBoard.register();
        dev.handsonarcana.dosing.DosingStation.register();
        Registry.register(BuiltInRegistries.BLOCK, BLOCK_KEY, BLOCK);
        var itemKey = ResourceKey.create(Registries.ITEM, MORTAR);
        Registry.register(BuiltInRegistries.ITEM, itemKey, new BlockItem(BLOCK,
                new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));
        Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, MORTAR, ENTITY);
        Registry.register(BuiltInRegistries.RECIPE_TYPE, id("grinding"), GRINDING);
        Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, id("grinding"), SERIALIZER);
        RecipeSynchronization.synchronizeRecipeSerializer(SERIALIZER);
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS)
                .register(entries -> entries.accept(BLOCK));

        Diegesis.station(MORTAR).blocks(BLOCK).orientation(StationType.Orientation.FIXED)
                .exclusive().leaveWhenHurt().reach(5).schema(SCHEMA)
                .logic(station -> new MortarLogic()).register();
    }
}
