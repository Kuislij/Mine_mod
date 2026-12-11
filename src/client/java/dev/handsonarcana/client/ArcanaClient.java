package dev.handsonarcana.client;

import com.pockyl.diegesis.api.client.DiegesisClient;
import com.pockyl.diegesis.api.client.LiquidLook;
import com.pockyl.diegesis.api.state.TankContents;
import dev.handsonarcana.dosing.DosingStation;
import dev.handsonarcana.herbs.HerbBoard;
import dev.handsonarcana.Arcana;
import net.fabricmc.api.ClientModInitializer;

public final class ArcanaClient implements ClientModInitializer {
    @Override public void onInitializeClient() {
        var waterColor = DiegesisClient.liquidColor(TankContents.of(DosingStation.WATER, 1));
        DiegesisClient.registerLiquid(DosingStation.MEASURED_WATER, new LiquidLook(waterColor, LiquidLook.WATER_SPRITE, false));
        DiegesisClient.registerLiquid(DosingStation.INFUSED, LiquidLook.of(0xfffaf0df));
        DiegesisClient.registerBehavior(DosingStation.ID, view -> new DosingBehavior());
        DiegesisClient.addBook(DosingStation.ID, view -> new InfusionBook());
        DiegesisClient.registerBehavior(HerbBoard.ID, view -> new HerbBoardBehavior());
        DiegesisClient.addBook(HerbBoard.ID, view -> new HerbBook());
        DiegesisClient.registerBehavior(Arcana.MORTAR, view -> new MortarBehavior());
        DiegesisClient.addBook(Arcana.MORTAR, view -> new MortarBook());
    }
}
