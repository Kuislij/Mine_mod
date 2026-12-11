package dev.handsonarcana.herbs;

import com.pockyl.diegesis.api.state.StationHost;
import com.pockyl.diegesis.api.state.StationState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import java.util.List;

public final class HerbBoardEntity extends BlockEntity implements StationHost {
    private final StationState station = new StationState(HerbBoard.SCHEMA);

    public HerbBoardEntity(BlockPos pos, BlockState state) { super(HerbBoard.ENTITY, pos, state); }
    @Override public StationState stationState() { return station; }

    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.store("plant", ItemStack.OPTIONAL_CODEC, station.getItem(HerbBoard.PLANT));
        out.store("cuttings", ItemStack.OPTIONAL_CODEC, station.getItem(HerbBoard.CUTTINGS));
    }

    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        station.setItem(HerbBoard.PLANT, in.read("plant", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY));
        station.setItem(HerbBoard.CUTTINGS, in.read("cuttings", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY));
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider lookup) { return saveWithoutMetadata(lookup); }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !level.isClientSide()) {
            for (var slot : List.of(HerbBoard.PLANT, HerbBoard.CUTTINGS)) {
                var stack = station.getItem(slot);
                station.setItem(slot, ItemStack.EMPTY);
                Block.popResource(level, pos, stack);
            }
        }
        super.preRemoveSideEffects(pos, state);
    }
}
