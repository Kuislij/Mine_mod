package dev.handsonarcana.client;

import com.pockyl.diegesis.api.client.StationBehavior;
import com.pockyl.diegesis.api.client.StationView;
import com.pockyl.diegesis.api.state.StationState;
import dev.handsonarcana.dosing.DosingStation;
import dev.handsonarcana.dosing.DosingEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;

public final class DosingBehavior implements StationBehavior {
    private long nextLabelChange = Long.MAX_VALUE;
    @Override public void onOpen(StationView view) {
        var state = view.state();
        String hint = "hint.handsonarcana.dosing";
        if (state.getItem(DosingStation.DOCK).is(Items.POTION)) hint = "hint.handsonarcana.collect";
        else if (!state.getItem(DosingStation.REAGENT).isEmpty()) hint = "hint.handsonarcana.infuse";
        else if (state.data().contains(DosingEntity.READY_AT)) {
            hint = view.level().getGameTime() < state.data().getLongOr(DosingEntity.READY_AT, 0)
                    ? "hint.handsonarcana.steeping" : "hint.handsonarcana.ripe";
        }
        view.showCaption(Component.translatable(hint), 5);
        labels(view);
    }

    @Override public void onSceneReady(StationView view) { labels(view); }

    @Override public void onStateChanged(StationView view, StationState.Changes changes) { labels(view); }

    @Override public void tick(StationView view) {
        if (view.level().getGameTime() >= nextLabelChange) labels(view);
    }

    private void labels(StationView view) {
        label(view, DosingStation.PITCHER, DosingStation.PITCHER_VOLUME);
        label(view, DosingStation.MEASURE, DosingStation.BOTTLE_VOLUME);
        var data = view.state().data();
        boolean hasBatch = data.contains(DosingEntity.READY_AT);
        long deadline = data.getLongOr(DosingEntity.READY_AT, 0);
        boolean steeping = hasBatch && view.level().getGameTime() < deadline;
        nextLabelChange = steeping ? deadline : Long.MAX_VALUE;
        view.node(DosingStation.CUP).ifPresent(node -> {
            node.setLiquidColor(hasBatch ? 0xdf000000 | (data.getIntOr(DosingEntity.COLOR, 0) & 0xffffff) : 0);
            node.setAgitation(steeping ? 0.30f : 0);
            var hint = hasBatch
                    ? Component.translatable(steeping ? "hint.handsonarcana.steeping" : "hint.handsonarcana.ripe")
                    : Component.translatable("hint.handsonarcana.infusion_cup", view.state().getTank(DosingStation.CUP).amount());
            node.setTooltip(hint);
        });
        view.node("reagent").ifPresent(node -> {
            node.setEnabled(!hasBatch);
            node.setTooltip(Component.translatable("hint.handsonarcana.reagent"));
        });
        view.node("bottle").ifPresent(node -> node.setTooltip(Component.translatable("hint.handsonarcana.bottle")));
    }

    private void label(StationView view, String tank, int capacity) {
        int amount = view.state().getTank(tank).amount();
        view.node(tank).ifPresent(node -> node.setTooltip(Component.translatable("hint.handsonarcana." + tank, amount, capacity)));
    }
}
