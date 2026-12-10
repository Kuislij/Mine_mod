package dev.handsonarcana.core;

/** Distances in scene pixels, time in server ticks. A fresh contact only anchors the tool. */
public final class GrindingMotion {
    public static final float BOWL_X = 7, BOWL_Z = 9, RADIUS = 3.8f;
    private float lastX, lastZ;
    private long lastTick;
    private boolean anchored;

    public void lift() { anchored = false; }

    public float sample(long tick, float x, float z) {
        float dx = x - BOWL_X, dz = z - BOWL_Z;
        if (!Float.isFinite(x) || !Float.isFinite(z) || dx * dx + dz * dz > RADIUS * RADIUS) {
            lift();
            return 0;
        }
        if (anchored && tick <= lastTick) return 0;
        long elapsed = tick - lastTick;
        float distance = anchored && elapsed <= 5
                ? (float) Math.min(Math.hypot(x - lastX, z - lastZ), elapsed * 1.5) : 0;
        lastTick = tick;
        lastX = x;
        lastZ = z;
        anchored = true;
        return distance;
    }
}
