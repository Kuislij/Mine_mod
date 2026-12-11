package dev.handsonarcana.dosing;

import com.pockyl.diegesis.api.state.SlotRef;
import com.pockyl.diegesis.api.state.TankContents;
import com.pockyl.diegesis.api.station.StationContext;
import com.pockyl.diegesis.api.station.StationLogic;
import dev.handsonarcana.recipe.InfusionRecipe;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;

import java.util.Optional;

import static dev.handsonarcana.dosing.DosingStation.*;

final class DosingLogic implements StationLogic {
    private static ItemStack waterBottle() {
        return PotionContents.createItemStack(Items.POTION, Potions.WATER);
    }

    private static Optional<InfusionRecipe> recipe(StationContext ctx, ItemStack stack) {
        if (stack.isEmpty() || !(ctx.level() instanceof ServerLevel level)) return Optional.empty();
        return level.recipeAccess().getRecipeFor(InfusionRecipe.TYPE, new SingleRecipeInput(stack), level)
                .map(RecipeHolder::value);
    }

    @Override public boolean mayPlace(StationContext ctx, Player player, SlotRef slot, ItemStack stack) {
        var state = ctx.state();
        if (REAGENT.equals(slot)) {
            return state.getItem(REAGENT).isEmpty() && !tray(ctx).hasInfusion()
                    && recipe(ctx, stack).filter(r -> state.getTank(CUP).amount() <= r.waterMb()).isPresent();
        }
        if (!DOCK.equals(slot) || !state.getItem(DOCK).isEmpty()) return false;
        if (ItemStack.isSameItemSameComponents(stack, waterBottle())) {
            return state.getTank(PITCHER).amount() <= PITCHER_VOLUME - BOTTLE_VOLUME;
        }
        if (ItemStack.isSameItemSameComponents(stack, new ItemStack(Items.GLASS_BOTTLE))) return true;
        if (tray(ctx).hasInfusion()) return tray(ctx).acceptsInfusionBottle(stack);
        return recipe(ctx, state.getItem(REAGENT)).filter(r -> r.bottle().test(stack)).isPresent();
    }

    @Override public void onSlotChanged(StationContext ctx, SlotRef slot) {
        var state = ctx.state();
        if (DOCK.equals(slot) && ItemStack.isSameItemSameComponents(state.getItem(DOCK), waterBottle())) {
            int amount = state.getTank(PITCHER).amount();
            if (amount + BOTTLE_VOLUME <= PITCHER_VOLUME) {
                state.setTank(PITCHER, TankContents.of(WATER, amount + BOTTLE_VOLUME));
                state.setItem(DOCK, new ItemStack(Items.GLASS_BOTTLE));
            }
        }
        updateBatch(ctx);
    }

    @Override public boolean mayPour(StationContext ctx, Player player, String from, String to, TankContents liquid) {
        if (PITCHER.equals(from) && MEASURE.equals(to)) return liquid.amountOf(WATER) == liquid.amount();
        if (tray(ctx).hasInfusion() || liquid.amountOf(MEASURED_WATER) != liquid.amount()) return false;
        var state = ctx.state();
        if (CUP.equals(from) && MEASURE.equals(to)) return true;
        return MEASURE.equals(from) && CUP.equals(to) && (state.getItem(REAGENT).isEmpty()
                || recipe(ctx, state.getItem(REAGENT)).filter(r -> state.getTank(CUP).amount() < r.waterMb()).isPresent());
    }

    @Override public void onPoured(StationContext ctx, Player player, String from, String to, TankContents poured) {
        var state = ctx.state();
        if (MEASURE.equals(to)) {
            state.setTank(MEASURE, TankContents.of(MEASURED_WATER, state.getTank(MEASURE).amount()));
        } else if (CUP.equals(to)) {
            // A final pour packet can cross a datapack recipe's graduation. Leave the excess in the measure.
            recipe(ctx, state.getItem(REAGENT)).ifPresent(r -> {
                int excess = state.getTank(CUP).amount() - r.waterMb();
                if (excess > 0) {
                    state.setTank(CUP, TankContents.of(MEASURED_WATER, r.waterMb()));
                    state.setTank(MEASURE, TankContents.of(MEASURED_WATER, state.getTank(MEASURE).amount() + excess));
                }
            });
        }
        updateBatch(ctx);
    }

    private static DosingEntity tray(StationContext ctx) { return (DosingEntity)ctx.blockEntity(); }

    @Override public void onOpen(StationContext ctx, Player player) {
        tray(ctx).resumeInfusion((ServerLevel)ctx.level());
    }

    private void updateBatch(StationContext ctx) {
        var state = ctx.state();
        var entity = tray(ctx);
        var level = (ServerLevel)ctx.level();
        if (entity.hasInfusion()) {
            entity.bottleRipeInfusion(level);
        } else if (!state.getItem(REAGENT).isEmpty()) {
            recipe(ctx, state.getItem(REAGENT)).filter(r -> state.getTank(CUP).amount() == r.waterMb())
                    .ifPresent(r -> entity.startInfusion(level, r));
        } else if (state.getTank(MEASURE).amount() == BOTTLE_VOLUME && state.getItem(DOCK).is(Items.GLASS_BOTTLE)) {
            state.setTank(MEASURE, TankContents.EMPTY);
            state.setItem(DOCK, waterBottle());
        }
        entity.setChanged();
    }
}
