package dev.handsonarcana.test;

import com.pockyl.diegesis.api.client.DiegesisClient;
import com.pockyl.diegesis.api.client.StationView;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

final class SceneInput {
    // Invert the public scene projection for the current camera and aspect ratio.
    static void point(ClientGameTestContext ctx, float x, float y, float z) {
        double[] xy = ctx.computeOnClient(mc -> {
            StationView view = DiegesisClient.focusedStation().orElseThrow();
            float u = .5f, v = .5f;
            for (int i = 0; i < 6; i++) {
                var p = view.screenOn(u, v, y).orElseThrow();
                var a = view.screenOn(u + .001f, v, y).orElseThrow().sub(p);
                var b = view.screenOn(u, v + .001f, y).orElseThrow().sub(p);
                float dx = x - p.x, dz = z - p.z, det = a.x*b.z - b.x*a.z;
                u += .001f * (dx*b.z - dz*b.x) / det;
                v += .001f * (dz*a.x - dx*a.z) / det;
            }
            return new double[]{u*mc.getWindow().getScreenWidth(), v*mc.getWindow().getScreenHeight()};
        });
        ctx.getInput().setCursorPos(xy[0], xy[1]);
        ctx.waitTick();
    }
}
