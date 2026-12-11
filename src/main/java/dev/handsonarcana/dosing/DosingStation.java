package dev.handsonarcana.dosing;

import com.pockyl.diegesis.api.Diegesis;
import com.pockyl.diegesis.api.state.SlotRef;
import com.pockyl.diegesis.api.state.SlotRules;
import com.pockyl.diegesis.api.state.StationSchema;
import com.pockyl.diegesis.api.state.TankSpec;
import com.pockyl.diegesis.api.station.StationType;
import dev.handsonarcana.Arcana;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import java.util.function.Predicate;

public final class DosingStation extends Block implements EntityBlock {
    public static final Identifier ID = Arcana.id("dosing_table");
    public static final Identifier WATER = Identifier.withDefaultNamespace("water");
    public static final Identifier MEASURED_WATER = Arcana.id("measured_water");
    public static final Identifier INFUSED = Arcana.id("steeped_liquid");
    public static final String PITCHER = "pitcher", MEASURE = "measure", CUP = "infusion_cup";
    public static final SlotRef DOCK = SlotRef.of("bottle");
    public static final SlotRef REAGENT = SlotRef.of("reagent");
    public static final int BOTTLE_VOLUME = 250, PITCHER_VOLUME = 500;
    public static final StationSchema SCHEMA = StationSchema.builder()
            .slots("bottle", 1, SlotRules.DEFAULT.maxStack(1).kept())
            .slots("reagent", 1, SlotRules.DEFAULT.maxStack(1).kept())
            .tank(PITCHER, tank(PITCHER_VOLUME, liquid -> false))
            .tank(MEASURE, tank(BOTTLE_VOLUME, liquid -> WATER.equals(liquid) || MEASURED_WATER.equals(liquid)))
            .tank(CUP, tank(BOTTLE_VOLUME, MEASURED_WATER::equals)).build();
    private static final ResourceKey<Block> KEY = ResourceKey.create(Registries.BLOCK, ID);
    public static final DosingStation BLOCK = new DosingStation(BlockBehaviour.Properties.of()
            .setId(KEY).strength(1.5f).sound(SoundType.WOOD).noOcclusion());
    public static final BlockEntityType<DosingEntity> ENTITY =
            FabricBlockEntityTypeBuilder.create(DosingEntity::new, BLOCK).build();
    private static final VoxelShape SHAPE = Shapes.or(box(0, 0, 0, 16, 2, 16),
            box(2, 2, 7, 7, 10, 12), box(9, 2, 7, 15, 8, 13), box(1, 2, 1, 5.5, 5.6, 6));

    private DosingStation(Properties properties) { super(properties); }

    private static TankSpec tank(int volume, Predicate<Identifier> inlet) {
        return TankSpec.of(volume).accepts(inlet).pourRate(100).kept();
    }

    public static void register() {
        Registry.register(BuiltInRegistries.BLOCK, KEY, BLOCK);
        var itemKey = ResourceKey.create(Registries.ITEM, ID);
        Registry.register(BuiltInRegistries.ITEM, itemKey, new BlockItem(BLOCK,
                new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));
        Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, ID, ENTITY);
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS)
                .register(entries -> entries.accept(BLOCK));
        Diegesis.station(ID).blocks(BLOCK).orientation(StationType.Orientation.FIXED)
                .exclusive().leaveWhenHurt().reach(5).schema(SCHEMA).logic(ctx -> new DosingLogic()).register();
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DosingEntity(pos, state);
    }

    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof DosingEntity tray) tray.onSteepingDeadline(level);
    }
}
