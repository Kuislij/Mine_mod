package dev.handsonarcana.mortar;

import com.pockyl.diegesis.api.state.StationHost;
import com.pockyl.diegesis.api.state.StationState;
import com.pockyl.diegesis.api.state.SlotRef;
import dev.handsonarcana.Arcana;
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

public final class MortarEntity extends BlockEntity implements StationHost {
    private final StationState station = new StationState(Arcana.SCHEMA);

    public MortarEntity(BlockPos pos, BlockState state) { super(Arcana.ENTITY, pos, state); }

    @Override public StationState stationState() { return station; }

    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.store("bowl", ItemStack.OPTIONAL_CODEC, station.getItem(MortarLogic.BOWL));
        out.store("product", ItemStack.OPTIONAL_CODEC, station.getItem(MortarLogic.PRODUCT));
        out.store("batch", CompoundTag.CODEC, station.data());
    }

    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        var legacy = in.read("work", CompoundTag.CODEC);
        if (legacy.isPresent()) {
            station.load(legacy.get(), in.lookup());
            return;
        }
        station.setItem(MortarLogic.BOWL, in.read("bowl", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY));
        station.setItem(MortarLogic.PRODUCT, in.read("product", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY));
        station.setData(in.read("batch", CompoundTag.CODEC).orElseGet(CompoundTag::new));
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !level.isClientSide()) {
            drop(pos, MortarLogic.BOWL);
            drop(pos, MortarLogic.PRODUCT);
        }
        super.preRemoveSideEffects(pos, state);
    }

    private void drop(BlockPos pos, SlotRef ref) {
        ItemStack stack = station.getItem(ref);
        station.setItem(ref, ItemStack.EMPTY);
        Block.popResource(level, pos, stack);
    }
}
