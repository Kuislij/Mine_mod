package dev.handsonarcana.dosing;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.pockyl.diegesis.api.state.StationHost;
import com.pockyl.diegesis.api.state.StationState;
import com.pockyl.diegesis.api.state.TankContents;
import dev.handsonarcana.recipe.InfusionRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import static dev.handsonarcana.dosing.DosingStation.*;

public final class DosingEntity extends BlockEntity implements StationHost {
    public static final String READY_AT = "ready_at";
    public static final String COLOR = "infusion_color";
    private final StationState station = new StationState(SCHEMA);
    // Keep an in-progress recipe stable if the world's datapacks change before bottling.
    private record Batch(ItemStack result, Ingredient bottle) {
        private static final Codec<Batch> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ItemStack.CODEC.fieldOf("result").forGetter(Batch::result),
                Ingredient.CODEC.fieldOf("bottle").forGetter(Batch::bottle)
        ).apply(instance, Batch::new));
    }
    private Batch batch;

    public DosingEntity(BlockPos pos, BlockState state) { super(ENTITY, pos, state); }

    @Override public StationState stationState() { return station; }

    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.store("bottle", ItemStack.OPTIONAL_CODEC, station.getItem(DOCK));
        out.store("reagent", ItemStack.OPTIONAL_CODEC, station.getItem(REAGENT));
        out.putInt(PITCHER, station.getTank(PITCHER).amount());
        out.putInt(MEASURE, station.getTank(MEASURE).amount());
        out.putInt(CUP, station.getTank(CUP).amount());
        if (hasInfusion()) {
            out.store("infusion", Batch.CODEC, batch);
            out.putLong(READY_AT, station.data().getLongOr(READY_AT, 0));
        }
    }

    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        station.setItem(DOCK, in.read("bottle", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY));
        station.setItem(REAGENT, in.read("reagent", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY));
        station.setTank(PITCHER, TankContents.of(WATER, Math.clamp(in.getIntOr(PITCHER, 0), 0, PITCHER_VOLUME)));
        station.setTank(MEASURE, TankContents.of(MEASURED_WATER, Math.clamp(in.getIntOr(MEASURE, 0), 0, BOTTLE_VOLUME)));
        int cupAmount = Math.clamp(in.getIntOr(CUP, 0), 0, BOTTLE_VOLUME);
        var savedBatch = cupAmount > 0 ? in.read("infusion", Batch.CODEC).orElse(null) : null;
        setBatch(savedBatch, in.getLongOr(READY_AT, 0));
        station.setTank(CUP, TankContents.of(hasInfusion() ? INFUSED : MEASURED_WATER, cupAmount));
    }

    boolean hasInfusion() { return batch != null; }

    boolean acceptsInfusionBottle(ItemStack stack) { return hasInfusion() && batch.bottle().test(stack); }

    private void setBatch(Batch next, long readyAt) {
        batch = next;
        var data = new CompoundTag();
        if (hasInfusion()) {
            data.putLong(READY_AT, readyAt);
            data.putInt(COLOR, batch.result().getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).getColor());
        }
        station.setData(data);
    }

    void startInfusion(ServerLevel level, InfusionRecipe recipe) {
        var result = recipe.assemble(new SingleRecipeInput(station.getItem(REAGENT)));
        station.setItem(REAGENT, ItemStack.EMPTY);
        station.setTank(CUP, TankContents.of(INFUSED, recipe.waterMb()));
        setBatch(new Batch(result, recipe.bottle()), level.getGameTime() + recipe.steepTicks());
        level.scheduleTick(worldPosition, getBlockState().getBlock(), recipe.steepTicks());
        setChanged();
    }

    void bottleRipeInfusion(ServerLevel level) {
        if (!acceptsInfusionBottle(station.getItem(DOCK)) || level.getGameTime() < station.data().getLongOr(READY_AT, 0)) return;
        station.setItem(DOCK, batch.result());
        station.setTank(CUP, TankContents.EMPTY);
        setBatch(null, 0);
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    void resumeInfusion(ServerLevel level) {
        if (!hasInfusion()) return;
        long remaining = station.data().getLongOr(READY_AT, 0) - level.getGameTime();
        if (remaining > 0) {
            level.scheduleTick(worldPosition, getBlockState().getBlock(), (int)Math.min(remaining, Integer.MAX_VALUE));
            return;
        }
        bottleRipeInfusion(level);
    }

    void onSteepingDeadline(ServerLevel level) {
        if (!hasInfusion()) return;
        boolean ripe = level.getGameTime() >= station.data().getLongOr(READY_AT, 0);
        resumeInfusion(level);
        if (!ripe) return;
        level.playSound(null, worldPosition, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.45f, 1.15f);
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
            var reagent = station.getItem(REAGENT);
            station.setItem(REAGENT, ItemStack.EMPTY);
            Block.popResource(level, pos, reagent);
        }
        super.preRemoveSideEffects(pos, state);
    }
}
