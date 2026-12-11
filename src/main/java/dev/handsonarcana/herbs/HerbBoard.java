package dev.handsonarcana.herbs;

import com.pockyl.diegesis.api.Diegesis;
import com.pockyl.diegesis.api.state.SlotRef;
import com.pockyl.diegesis.api.state.SlotRules;
import com.pockyl.diegesis.api.state.StationSchema;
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
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class HerbBoard extends Block implements EntityBlock {
    public static final Identifier ID = Arcana.id("herb_board");
    public static final Item TOOL = Items.SHEARS;
    public static final SlotRef PLANT = SlotRef.of("plant"), CUTTINGS = SlotRef.of("cuttings");
    public static final float SURFACE = 2.2f;
    public static final float SPECIMEN_X = 6, SPECIMEN_Z = 8.25f, SPECIMEN_SIZE = 8;
    static final StationSchema SCHEMA = StationSchema.builder()
            .slots("plant", 1, SlotRules.DEFAULT.maxStack(1).kept())
            .slots("cuttings", 1, SlotRules.DEFAULT.kept().accepts(stack -> false)).build();
    private static final ResourceKey<Block> KEY = ResourceKey.create(Registries.BLOCK, ID);
    public static final HerbBoard BLOCK = new HerbBoard(BlockBehaviour.Properties.of().setId(KEY)
            .strength(1.5f).sound(SoundType.WOOD).noOcclusion());
    public static final BlockEntityType<HerbBoardEntity> ENTITY =
            FabricBlockEntityTypeBuilder.create(HerbBoardEntity::new, BLOCK).build();
    private static final VoxelShape SHAPE = box(0.25, 0, 0.75, 15.75, 2, 15.25);

    private HerbBoard(Properties properties) { super(properties); }

    public static void register() {
        Registry.register(BuiltInRegistries.BLOCK, KEY, BLOCK);
        var itemKey = ResourceKey.create(Registries.ITEM, ID);
        Registry.register(BuiltInRegistries.ITEM, itemKey, new BlockItem(BLOCK,
                new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));
        Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, ID, ENTITY);
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(entries -> entries.accept(BLOCK));
        Diegesis.station(ID).blocks(BLOCK).orientation(StationType.Orientation.FIXED).exclusive().leaveWhenHurt()
                .reach(5).schema(SCHEMA).logic(ctx -> new CuttingLogic()).register();
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new HerbBoardEntity(pos, state); }
}
