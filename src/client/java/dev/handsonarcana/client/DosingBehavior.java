package dev.handsonarcana.client;

import com.pockyl.diegesis.api.client.StationBehavior;
import com.pockyl.diegesis.api.client.StationView;
import com.pockyl.diegesis.api.state.StationState;
import dev.handsonarcana.dosing.DosingStation;
import net.minecraft.network.chat.Component;

public final class DosingBehavior implements StationBehavior {
    @Override public void onOpen(StationView view) {
        view.showCaption(Component.translatable("hint.handsonarcana.dosing"), 5);
        labels(view);
    }

    @Override public void onSceneReady(StationView view) { labels(view); }

    @Override public void onStateChanged(StationView view, StationState.Changes changes) { labels(view); }

    private void labels(StationView view) {
        label(view, DosingStation.PITCHER, DosingStation.PITCHER_VOLUME);
        label(view, DosingStation.MEASURE, DosingStation.BOTTLE_VOLUME);
        view.node("bottle").ifPresent(node -> node.setTooltip(Component.translatable("hint.handsonarcana.bottle")));
    }

    private void label(StationView view, String tank, int capacity) {
        int amount = view.state().getTank(tank).amount();
        view.node(tank).ifPresent(node -> node.setTooltip(Component.translatable("hint.handsonarcana." + tank, amount, capacity)));
    }
}
