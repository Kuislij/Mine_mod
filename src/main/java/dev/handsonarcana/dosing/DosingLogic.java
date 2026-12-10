package dev.handsonarcana.dosing;

import com.pockyl.diegesis.api.state.SlotRef;
import com.pockyl.diegesis.api.state.StationState;
import com.pockyl.diegesis.api.state.TankContents;
import com.pockyl.diegesis.api.station.StationContext;
import com.pockyl.diegesis.api.station.StationLogic;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;

import static dev.handsonarcana.dosing.DosingStation.*;

final class DosingLogic implements StationLogic {
    private static ItemStack waterBottle() {
        return PotionContents.createItemStack(Items.POTION, Potions.WATER);
    }

    @Override public boolean mayPlace(StationContext ctx, Player player, SlotRef slot, ItemStack stack) {
        var state = ctx.state();
        if (!DOCK.equals(slot) || !state.getItem(DOCK).isEmpty()) return false;
        if (ItemStack.isSameItemSameComponents(stack, waterBottle())) {
            return state.getTank(PITCHER).amount() <= PITCHER_VOLUME - BOTTLE_VOLUME;
        }
        return ItemStack.isSameItemSameComponents(stack, new ItemStack(Items.GLASS_BOTTLE));
    }

    @Override public void onSlotChanged(StationContext ctx, SlotRef slot) {
        if (!DOCK.equals(slot)) return;
        var state = ctx.state();
        if (ItemStack.isSameItemSameComponents(state.getItem(DOCK), waterBottle())) {
            int amount = state.getTank(PITCHER).amount();
            if (amount + BOTTLE_VOLUME <= PITCHER_VOLUME) {
                state.setTank(PITCHER, TankContents.of(WATER, amount + BOTTLE_VOLUME));
                state.setItem(DOCK, new ItemStack(Items.GLASS_BOTTLE));
            }
        }
        bottleIfFull(state);
        ctx.blockEntity().setChanged();
    }

    @Override public boolean mayPour(StationContext ctx, Player player, String from, String to, TankContents liquid) {
        return PITCHER.equals(from) && MEASURE.equals(to) && liquid.amountOf(WATER) == liquid.amount();
    }

    @Override public void onPoured(StationContext ctx, Player player, String from, String to, TankContents poured) {
        bottleIfFull(ctx.state());
        ctx.blockEntity().setChanged();
    }

    private static void bottleIfFull(StationState state) {
        if (state.getTank(MEASURE).amount() != BOTTLE_VOLUME || !state.getItem(DOCK).is(Items.GLASS_BOTTLE)) return;
        state.setTank(MEASURE, TankContents.EMPTY);
        state.setItem(DOCK, waterBottle());
    }
}
