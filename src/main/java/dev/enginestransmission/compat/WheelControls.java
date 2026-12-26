package dev.enginestransmission.compat;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import org.jetbrains.annotations.Nullable;

public final class WheelControls {
    private static final int KEEP = 5;
    private final Long2ObjectOpenHashMap<WheelControls.Order> orders = new Long2ObjectOpenHashMap();

    public void set(long desk, boolean steers, double yaw, long changed, float brake, long now) {
        this.orders.put(desk, new WheelControls.Order(steers, yaw, changed, brake, now));
    }

    @Nullable
    public Double yaw(long now) {
        WheelControls.Order best = null;

        for (WheelControls.Order o : this.fresh(now)) {
            if (o.steers && (best == null || o.changed > best.changed)) {
                best = o;
            }
        }

        return best == null ? null : best.yaw;
    }

    public int brake(long now, int signal) {
        for (WheelControls.Order o : this.fresh(now)) {
            signal = Math.max(signal, Math.round(o.brake * 15.0F));
        }

        return signal;
    }

    private Iterable<WheelControls.Order> fresh(long now) {
        if (!this.orders.isEmpty()) {
            this.orders.values().removeIf(o -> Math.abs(now - o.time) > 5L);
        }

        return this.orders.values();
    }

    private record Order(boolean steers, double yaw, long changed, float brake, long time) {
    }
}
