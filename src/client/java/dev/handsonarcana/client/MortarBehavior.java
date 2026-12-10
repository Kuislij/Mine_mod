package dev.handsonarcana.client;

import com.pockyl.diegesis.api.client.StationBehavior;
import com.pockyl.diegesis.api.client.StationView;
import com.pockyl.diegesis.api.event.SceneEvent;
import com.pockyl.diegesis.api.state.StationState;
import dev.handsonarcana.mortar.MortarLogic;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

public final class MortarBehavior implements StationBehavior {
    private boolean carrying;

    @Override public void onSceneReady(StationView view) {
        view.node("pestle").ifPresent(node -> node.setTooltip(Component.translatable("hint.handsonarcana.pestle")));
        refresh(view);
    }

    @Override public void onOpen(StationView view) {
        view.showCaption(Component.translatable("hint.handsonarcana.start"), 6);
        refresh(view);
    }

    @Override public void onClose(StationView view) { carrying = false; }

    @Override public void onEvent(StationView view, SceneEvent event) {
        if (event instanceof SceneEvent.Grab grab && grab.node().equals("pestle")) {
            carrying = true;
            view.sendAction("grab", new CompoundTag());
        } else if (event instanceof SceneEvent.Release release && release.node().equals("pestle")) {
            carrying = false;
            view.sendAction("release", new CompoundTag());
        }
    }

    @Override public void tick(StationView view) {
        if (!carrying || !view.isFocused()) return;
        view.cursorOn(6).ifPresent(point -> {
            CompoundTag sample = new CompoundTag();
            sample.putFloat("x", point.x);
            sample.putFloat("z", point.z);
            view.sendAction("move", sample);
        });
    }

    @Override public void onStateChanged(StationView view, StationState.Changes changes) { refresh(view); }

    private void refresh(StationView view) {
        var state = view.state();
        var data = state.data();
        float fraction = data.getFloatOr("fraction", 0);
        boolean done = !state.getItem(MortarLogic.PRODUCT).isEmpty();
        view.node("bowl").ifPresent(node -> {
            node.setVisible(!done);
            node.setEnabled(!done);
            node.scaleTo(1 - 0.62f * fraction, 0.1f);
        });
        view.node("product").ifPresent(node -> {
            node.setVisible(done);
            node.setEnabled(done);
        });
        view.node("grains").ifPresent(node -> {
            node.setVisible(fraction > 0);
            node.setTint(0xff000000 | data.getIntOr("color", 0xaaa18c));
            node.scaleTo(0.35f + 0.65f * fraction, 0.1f);
        });
    }
}
