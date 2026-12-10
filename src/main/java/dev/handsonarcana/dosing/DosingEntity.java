package dev.handsonarcana.dosing;

import com.pockyl.diegesis.api.state.StationHost;
import com.pockyl.diegesis.api.state.StationState;
import com.pockyl.diegesis.api.state.TankContents;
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

import static dev.handsonarcana.dosing.DosingStation.*;

public final class DosingEntity extends BlockEntity implements StationHost {
    private final StationState station = new StationState(SCHEMA);

    public DosingEntity(BlockPos pos, BlockState state) { super(ENTITY, pos, state); }

    @Override public StationState stationState() { return station; }

    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.store("bottle", ItemStack.OPTIONAL_CODEC, station.getItem(DOCK));
        out.putInt(PITCHER, station.getTank(PITCHER).amount());
        out.putInt(MEASURE, station.getTank(MEASURE).amount());
    }

    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        station.setItem(DOCK, in.read("bottle", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY));
        station.setTank(PITCHER, TankContents.of(WATER, Math.clamp(in.getIntOr(PITCHER, 0), 0, PITCHER_VOLUME)));
        station.setTank(MEASURE, TankContents.of(WATER, Math.clamp(in.getIntOr(MEASURE, 0), 0, BOTTLE_VOLUME)));
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider lookup) { return saveWithoutMetadata(lookup); }

    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !level.isClientSide()) {
            var bottle = station.getItem(DOCK);
            station.setItem(DOCK, ItemStack.EMPTY);
            Block.popResource(level, pos, bottle);
        }
        super.preRemoveSideEffects(pos, state);
    }
}
