package dev.handsonarcana.client;

import com.pockyl.diegesis.api.client.DiegesisClient;
import dev.handsonarcana.Arcana;
import net.fabricmc.api.ClientModInitializer;

public final class ArcanaClient implements ClientModInitializer {
    @Override public void onInitializeClient() {
        DiegesisClient.registerBehavior(dev.handsonarcana.dosing.DosingStation.ID, view -> new DosingBehavior());
        DiegesisClient.registerBehavior(Arcana.MORTAR, view -> new MortarBehavior());
        DiegesisClient.addBook(Arcana.MORTAR, view -> new MortarBook());
    }
}
